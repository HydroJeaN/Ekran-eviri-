package com.negans.ekranceviri

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(60, 80, 60, 60)
        }

        val title = TextView(this).apply {
            text = "Otomatik Ekran Çevirici"
            textSize = 22f
            setPadding(0, 0, 0, 40)
        }

        val info = TextView(this).apply {
            text = "1. Önce 'Üzerinde Gösterme' iznini verin.\n2. Ardından 'Erişilebilirlik Servisi'ni aktif edin.\n3. İlk çeviride seçilen dilin paketi otomatik iner."
            textSize = 15f
            setPadding(0, 0, 0, 50)
        }

        val btnOverlay = Button(this).apply {
            text = "1. Üzerinde Gösterme İzni Ver"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                    startActivity(intent)
                } else {
                    Toast.makeText(this@MainActivity, "İzin zaten verilmiş!", Toast.LENGTH_SHORT).show()
                }
            }
        }

        val btnAccessibility = Button(this).apply {
            text = "2. Erişilebilirlik Servisini Aç"
            setOnClickListener {
                val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                startActivity(intent)
                Toast.makeText(this@MainActivity, "İndirilen Uygulamalar -> Ekran Çeviri'yi açın", Toast.LENGTH_LONG).show()
            }
        }

        val btnTestDownload = Button(this).apply {
            text = "İngilizce -> Türkçe Dil Paketini Hazırla"
            setOnClickListener {
                val options = TranslatorOptions.Builder()
                    .setSourceLanguage(TranslateLanguage.ENGLISH)
                    .setTargetLanguage(TranslateLanguage.TURKISH)
                    .build()
                val translator = Translation.getClient(options)
                val conditions = DownloadConditions.Builder().build()
                Toast.makeText(this@MainActivity, "Dil paketi kontrol ediliyor...", Toast.LENGTH_SHORT).show()
                translator.downloadModelIfNeeded(conditions)
                    .addOnSuccessListener {
                        Toast.makeText(this@MainActivity, "Türkçe çeviri motoru hazır!", Toast.LENGTH_SHORT).show()
                    }
                    .addOnFailureListener {
                        Toast.makeText(this@MainActivity, "Hata: İnternet bağlantısını kontrol edin.", Toast.LENGTH_SHORT).show()
                    }
            }
        }

        layout.addView(title)
        layout.addView(info)
        layout.addView(btnOverlay)
        layout.addView(btnAccessibility)
        layout.addView(btnTestDownload)

        setContentView(layout)
    }
}
