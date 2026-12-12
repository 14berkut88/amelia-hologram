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
import android.view.View
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.RectF
import android.graphics.LinearGradient
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.animation.ValueAnimator
import android.view.animation.LinearInterpolator
import kotlin.math.sin
import kotlin.math.PI
import kotlin.random.Random
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject
import android.os.Handler
import android.os.Looper

class MainActivity : Activity() {

    private lateinit var updateStatus: TextView

    private fun checkUpdates() {
        updateStatus.text = "✦ Проверяю обновления..."

        Thread {
            try {
                val url = URL(
                    "https://raw.githubusercontent.com/14berkut88/amelia-hologram-updates/main/version.json"
                )
                val connection = url.openConnection() as HttpURLConnection
                connection.connectTimeout = 8000
                connection.readTimeout = 8000
                connection.requestMethod = "GET"

                val data = connection.inputStream.bufferedReader().use {
                    it.readText()
                }
                connection.disconnect()

                val remote = JSONObject(data)
                val latest = remote.getString("version")
                val current = packageManager
                    .getPackageInfo(packageName, 0).versionName ?: "0.0.0"

                fun parts(v: String) = v.split(".").map {
                    it.toIntOrNull() ?: 0
                }

                val remoteParts = parts(latest)
                val currentParts = parts(current)
                var comparison = 0

                for (i in 0 until maxOf(remoteParts.size, currentParts.size)) {
                    val diff = remoteParts.getOrElse(i) { 0 }
                        .compareTo(currentParts.getOrElse(i) { 0 })
                    if (diff != 0) {
                        comparison = diff
                        break
                    }
                }

                val newer = comparison > 0

                Handler(Looper.getMainLooper()).post {
                    updateStatus.text = if (newer) {
                        "✦ Доступна новая версия: $latest\\nНажми здесь, чтобы открыть загрузку."
                    } else {
                        "✦ Амелька обновлена. Версия $current"
                    }

                    updateStatus.setOnClickListener {
                        if (newer) {
                            startActivity(
                                Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse(remote.getString("releaseUrl"))
                                )
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                val reason = "${e.javaClass.simpleName}: ${e.message ?: "нет описания"}"
                Handler(Looper.getMainLooper()).post {
                    updateStatus.text = "Ошибка проверки:\\n$reason\\nНажми для повтора."
                    updateStatus.setOnClickListener { checkUpdates() }
                }
            }
        }.start()
    }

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

        layout.setBackgroundColor(Color.rgb(12, 9, 28))

        val scene = AmeliaSceneView(this)

        val animate = Button(this).apply {
            text = "✦ ОЖИВИТЬ АМЕЛЬКУ ✦"
            isAllCaps = false
            textSize = 16f
            setTextColor(Color.WHITE)
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(
                    Color.rgb(115, 35, 190),
                    Color.rgb(35, 90, 210),
                    Color.rgb(145, 45, 190)
                )
            ).apply {
                cornerRadius = 48f
                setStroke(2, Color.rgb(190, 130, 255))
            }

            setOnClickListener {
                if (scene.isAnimating) {
                    scene.stopAnimation()
                    text = "✦ ОЖИВИТЬ АМЕЛЬКУ ✦"
                } else {
                    scene.startAnimation()
                    text = "❄ УСЫПИТЬ АМЕЛЬКУ ❄"
                }
            }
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

        updateStatus = TextView(this).apply {
            text = "✦ Проверка обновлений..."
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(205, 170, 255))
            setPadding(12, 16, 12, 16)
        }

        layout.addView(title)
        layout.addView(updateStatus)

        layout.addView(
            scene,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        layout.addView(
            animate,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                64
            )
        )

        layout.addView(start)
        layout.addView(stop)
        setContentView(layout)
        checkUpdates()
    }
}


private class AmeliaSceneView(context: android.content.Context) : View(context) {

    data class Flake(
        val x: Float,
        val y: Float,
        val speed: Float,
        val radius: Float,
        val drift: Float,
        val phase: Float
    )

    var isAnimating = false
        private set

    private var progress = 0f
    private var animator: ValueAnimator? = null

    private val flakes = mutableListOf<Flake>()

    private val avatar: Bitmap? = BitmapFactory.decodeResource(
        resources,
        R.drawable.amelia_avatar
    )

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val avatarPaint = Paint(
        Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG
    )

    private val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        backgroundPaint.shader = LinearGradient(
            0f, 0f, 0f, 1200f,
            intArrayOf(
                Color.rgb(12, 8, 35),
                Color.rgb(35, 17, 70),
                Color.rgb(8, 22, 48)
            ),
            null,
            Shader.TileMode.CLAMP
        )
    }

    override fun onSizeChanged(
        w: Int, h: Int, oldw: Int, oldh: Int
    ) {
        super.onSizeChanged(w, h, oldw, oldh)

        flakes.clear()

        repeat(75) {
            flakes.add(
                Flake(
                    Random.nextFloat() * w,
                    Random.nextFloat() * h,
                    0.5f + Random.nextFloat() * 1.8f,
                    1.2f + Random.nextFloat() * 2.5f,
                    5f + Random.nextFloat() * 18f,
                    Random.nextFloat() * 6.28f
                )
            )
        }
    }

    fun startAnimation() {
        if (isAnimating) return

        isAnimating = true

        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 5000L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()

            addUpdateListener {
                progress = it.animatedValue as Float
                invalidate()
            }

            start()
        }
    }

    fun stopAnimation() {
        isAnimating = false
        animator?.cancel()
        animator = null
        progress = 0f
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val w = width.toFloat()
        val h = height.toFloat()
        val cx = w / 2f
        val cy = h / 2f

        canvas.drawRect(0f, 0f, w, h, backgroundPaint)

        // Неоновое свечение
        paint.shader = RadialGradient(
            cx, cy, w * 0.48f,
            intArrayOf(
                Color.argb(100, 145, 65, 255),
                Color.argb(35, 55, 100, 255),
                Color.TRANSPARENT
            ),
            null,
            Shader.TileMode.CLAMP
        )

        canvas.drawCircle(cx, cy, w * 0.48f, paint)
        paint.shader = null

        // Снег
        if (isAnimating && h > 0f) {
            paint.color = Color.WHITE

            for (flake in flakes) {
                val y = (
                    flake.y + progress * h * flake.speed * 2f
                ) % h

                val x = flake.x +
                    sin(progress * 2f * PI + flake.phase).toFloat() *
                    flake.drift

                paint.alpha = 180

                canvas.drawCircle(
                    x, y, flake.radius, paint
                )
            }
        }

        // Плавное движение Амельки
        val bob = if (isAnimating) {
            sin(progress * 2f * PI).toFloat() * h * 0.018f
        } else 0f

        val tilt = if (isAnimating) {
            sin(progress * 2f * PI).toFloat() * 2.5f
        } else 0f

        val size = minOf(w * 0.82f, h * 0.82f)

        val rect = RectF(
            cx - size / 2f,
            cy - size / 2f + bob,
            cx + size / 2f,
            cy + size / 2f + bob
        )

        canvas.save()
        canvas.rotate(tilt, cx, cy + bob)

        avatar?.let {
            canvas.drawBitmap(it, null, rect, avatarPaint)
        }

        canvas.restore()

        // Подпись
        paint.shader = null
        paint.color = Color.rgb(210, 185, 255)
        paint.textSize = 15f * resources.displayMetrics.density
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = android.graphics.Typeface.DEFAULT_BOLD

        canvas.drawText(
            if (isAnimating) "АМЕЛЬКА ПРОСНУЛАСЬ ✦"
            else "АМЕЛЬКА ОЖИДАЕТ",
            cx,
            h - 18f,
            paint
        )
    }
}
