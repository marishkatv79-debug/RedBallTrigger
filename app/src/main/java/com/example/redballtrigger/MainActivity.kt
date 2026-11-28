package com.example.redballtrigger

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(32, 32, 32, 32)
        }

        val info = TextView(this).apply {
            text = "Red Ball Trigger\n\n1. Включи службу специальных возможностей.\n2. Запусти Red Ball 4.\n3. Дважды нажми плавающую кнопку RB.\n\nПриложение выполнит 20 коротких нажатий по области прыжка."
            textSize = 18f
        }

        val settingsButton = Button(this).apply {
            text = "Открыть настройки специальных возможностей"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }

        layout.addView(info)
        layout.addView(settingsButton)
        setContentView(layout)
    }
}
