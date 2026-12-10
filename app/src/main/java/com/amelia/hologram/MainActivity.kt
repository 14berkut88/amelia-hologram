package com.amelia.hologram

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.provider.Settings
import android.net.Uri
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.view.Gravity

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(32, 32, 32, 32)
        }

        val title = TextView(this).apply {
            text = "AMELIA HOLOGRAM\n\nЛаборатория открыта"
            textSize = 24f
            gravity = Gravity.CENTER
        }

        val start = Button(this).apply {
            text = "Оживить Амельку"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                    startActivity(intent)
                } else {
                    startForegroundService(
                        Intent(this@MainActivity, FloatingService::class.java)
                    )
                }
            }
        }

        val stop = Button(this).apply {
            text = "Свернуть Амельку"
            setOnClickListener {
                stopService(Intent(this@MainActivity, FloatingService::class.java))
            }
        }

        layout.addView(title)
        layout.addView(start)
        layout.addView(stop)
        setContentView(layout)
    }
}
