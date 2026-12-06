package com.negans.ekranceviri

import android.accessibilityservice.AccessibilityService
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.FrameLayout
import android.widget.TextView
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions

class ScreenTranslateService : AccessibilityService() {

    private lateinit var windowManager: WindowManager
    private var overlayContainer: FrameLayout? = null
    private var toggleButton: TextView? = null
    private var isAutoTranslateEnabled = true

    private val handler = Handler(Looper.getMainLooper())
    private var scanRunnable: Runnable? = null

    private val languageIdentifier = LanguageIdentification.getClient()
    private val translators = mutableMapOf<String, Translator>()
    private val translationCache = mutableMapOf<String, String>()

    override fun onServiceConnected() {
        super.onServiceConnected()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        if (Settings.canDrawOverlays(this)) {
            setupOverlay()
        }
    }

    private fun setupOverlay() {
        overlayContainer = FrameLayout(this)

        val containerParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        windowManager.addView(overlayContainer, containerParams)

        toggleButton = TextView(this).apply {
            text = "Çeviri: AÇIK"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#CC1B5E20"))
            setPadding(28, 16, 28, 16)
            textSize = 13f
            setOnClickListener {
                isAutoTranslateEnabled = !isAutoTranslateEnabled
                if (isAutoTranslateEnabled) {
                    text = "Çeviri: AÇIK"
                    setBackgroundColor(Color.parseColor("#CC1B5E20"))
                    scheduleScreenScan()
                } else {
                    text = "Çeviri: KAPALI"
                    setBackgroundColor(Color.parseColor("#CCB71C1C"))
                    overlayContainer?.removeAllViews()
                }
            }
        }

        val btnParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = 24
            y = 140
        }
        windowManager.addView(toggleButton, btnParams)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!isAutoTranslateEnabled) return
        if (event?.packageName == packageName) return
        scheduleScreenScan()
    }

    private fun scheduleScreenScan() {
        scanRunnable?.let { handler.removeCallbacks(it) }
        scanRunnable = Runnable { scanAndTranslateScreen() }
        handler.postDelayed(scanRunnable!!, 450)
    }

    private fun scanAndTranslateScreen() {
        val rootNode = rootInActiveWindow ?: return
        val textNodes = mutableListOf<Pair<String, Rect>>()
        collectTextNodes(rootNode, textNodes)

        overlayContainer?.removeAllViews()

        for ((originalText, bounds) in textNodes) {
            if (originalText.length < 2 || bounds.width() < 20 || bounds.height() < 15) continue

            val cached = translationCache[originalText]
            if (cached != null) {
                if (cached != originalText) {
                    drawTranslationBadge(cached, bounds)
                }
                continue
            }

            languageIdentifier.identifyLanguage(originalText)
                .addOnSuccessListener { langCode ->
                    if (langCode == "und" || langCode == "tr") {
                        translationCache[originalText] = originalText
                        return@addOnSuccessListener
                    }
                    val mlKitLang = TranslateLanguage.fromLanguageTag(langCode) ?: return@addOnSuccessListener
                    translateText(originalText, mlKitLang, bounds)
                }
        }
    }

    private fun collectTextNodes(node: AccessibilityNodeInfo?, list: MutableList<Pair<String, Rect>>) {
        if (node == null) return
        val text = node.text?.toString()?.trim()
        if (!text.isNullOrEmpty()) {
            val rect = Rect()
            node.getBoundsInScreen(rect)
            list.add(Pair(text, rect))
        }
        for (i in 0 until node.childCount) {
            collectTextNodes(node.getChild(i), list)
        }
    }

    private fun translateText(text: String, sourceLang: String, bounds: Rect) {
        val translator = translators.getOrPut(sourceLang) {
            val options = TranslatorOptions.Builder()
                .setSourceLanguage(sourceLang)
                .setTargetLanguage(TranslateLanguage.TURKISH)
                .build()
            Translation.getClient(options)
        }

        val conditions = DownloadConditions.Builder().build()
        translator.downloadModelIfNeeded(conditions)
            .addOnSuccessListener {
                translator.translate(text)
                    .addOnSuccessListener { translated ->
                        translationCache[text] = translated
                        drawTranslationBadge(translated, bounds)
                    }
            }
    }

    private fun drawTranslationBadge(translatedText: String, bounds: Rect) {
        val container = overlayContainer ?: return
        val label = TextView(this).apply {
            text = translatedText
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#E6121212"))
            textSize = 12f
            setPadding(10, 4, 10, 4)
        }

        val params = FrameLayout.LayoutParams(
            bounds.width().coerceAtLeast(120),
            FrameLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            leftMargin = bounds.left
            topMargin = bounds.top
        }
        container.addView(label, params)
    }

    override fun onInterrupt() {
        overlayContainer?.removeAllViews()
    }

    override fun onDestroy() {
        super.onDestroy()
        overlayContainer?.let { windowManager.removeView(it) }
        toggleButton?.let { windowManager.removeView(it) }
        translators.values.forEach { it.close() }
    }
}
