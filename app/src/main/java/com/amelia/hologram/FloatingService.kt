package com.amelia.hologram

import android.app.*
import android.content.*
import android.graphics.PixelFormat
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.*
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.Toast
import android.content.pm.ServiceInfo
import kotlin.math.abs

class FloatingService : Service() {

    private lateinit var windowManager: WindowManager
    private var avatar: View? = null
    private lateinit var params: WindowManager.LayoutParams

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        val channelId = "amelia_hologram"

        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                channelId,
                "Amelia Hologram",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }

        val notification = Notification.Builder(this, channelId)
            .setContentTitle("Amelia Hologram")
            .setContentText("Амелька рядом ❤️")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .build()

        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(
                1,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(1, notification)
        }

        if (avatar == null) createAvatar()

        return START_STICKY
    }

    private fun createAvatar() {
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        val border = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.rgb(65, 25, 100))
            setStroke(3, Color.rgb(80, 255, 190))
        }

        val container = FrameLayout(this).apply {
            background = border
            elevation = 12f
        }

        val image = ImageView(this).apply {
            setImageResource(R.drawable.amelia_avatar)
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.TRANSPARENT)
            }
            clipToOutline = true
        }

        val size = (72 * resources.displayMetrics.density).toInt()
        val inset = (4 * resources.displayMetrics.density).toInt()

        container.addView(
            image,
            FrameLayout.LayoutParams(
                size - inset * 2,
                size - inset * 2,
                Gravity.CENTER
            )
        )

        params = WindowManager.LayoutParams(
            size,
            size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 40
            y = 180
        }

        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false

        container.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()

                    if (abs(dx) > 5 || abs(dy) > 5) moved = true

                    params.x = startX + dx
                    params.y = startY + dy
                    windowManager.updateViewLayout(v, params)
                    true
                }

                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        Toast.makeText(
                            this,
                            "Привет, Лёш! ❤️",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    true
                }

                else -> true
            }
        }

        windowManager.addView(container, params)
        avatar = container
    }

    override fun onDestroy() {
        avatar?.let {
            if (it.isAttachedToWindow) {
                windowManager.removeView(it)
            }
        }
        avatar = null
        super.onDestroy()
    }
}
