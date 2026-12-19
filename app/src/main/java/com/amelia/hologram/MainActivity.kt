package com.amelia.hologram

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.animation.LinearInterpolator
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.animation.ValueAnimator
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

class MainActivity : Activity() {
    private lateinit var updateStatus: TextView
    private var updateDownloadUrl: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(24, 24, 24, 24)
            setBackgroundColor(Color.rgb(12, 9, 28))
        }

        val title = TextView(this).apply {
            text = "AMELIA HOLOGRAM\n\nЛаборатория открыта"
            textSize = 23f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
        }

        updateStatus = TextView(this).apply {
            text = "✦ Проверяю обновления…"
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(205, 170, 255))
            setPadding(12, 14, 12, 14)
            setOnClickListener {
                updateDownloadUrl?.let { url ->
                    runCatching { UpdateChecker.openDownload(this@MainActivity, url) }
                        .onFailure { updateStatus.text = "Не удалось открыть загрузку: ${it.message}" }
                } ?: checkUpdates()
            }
        }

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
            text = "Показать Амельку поверх приложений"
            isAllCaps = false
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    val permissionIntent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                    startActivity(permissionIntent)
                } else {
                    runCatching {
                        startForegroundService(
                            Intent(this@MainActivity, FloatingService::class.java)
                        )
                    }.onFailure {
                        updateStatus.text = "Не удалось запустить Амельку: ${it.message}"
                    }
                }
            }
        }

        val stop = Button(this).apply {
            text = "Свернуть Амельку"
            isAllCaps = false
            setOnClickListener {
                stopService(Intent(this@MainActivity, FloatingService::class.java))
            }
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

    private fun checkUpdates() {
        updateDownloadUrl = null
        updateStatus.text = "✦ Проверяю обновления…"
        updateStatus.isClickable = false

        UpdateChecker.check(this) { result ->
            updateStatus.text = when {
                result.updateAvailable -> "✦ ${result.message}\nНажми здесь, чтобы открыть загрузку."
                result.latestVersion != null -> "✦ ${result.message}"
                else -> "✦ ${result.message}\nНажми здесь, чтобы повторить проверку."
            }
            updateDownloadUrl = if (result.updateAvailable) result.downloadUrl else null
            updateStatus.isClickable = true
        }
    }

    override fun onDestroy() {
        super.onDestroy()
    }
}

private class AmeliaSceneView(context: android.content.Context) : View(context) {
    private data class Flake(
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
    private val avatarPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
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

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        flakes.clear()
        if (w <= 0 || h <= 0) return
        repeat(75) {
            flakes += Flake(
                x = Random.nextFloat() * w,
                y = Random.nextFloat() * h,
                speed = 0.5f + Random.nextFloat() * 1.8f,
                radius = 1.2f + Random.nextFloat() * 2.5f,
                drift = 5f + Random.nextFloat() * 18f,
                phase = Random.nextFloat() * 6.28f
            )
        }
    }

    fun startAnimation() {
        if (isAnimating) return
        isAnimating = true
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 5_000L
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
        if (w <= 0f || h <= 0f) return
        val cx = w / 2f
        val cy = h / 2f

        canvas.drawRect(0f, 0f, w, h, backgroundPaint)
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

        if (isAnimating) {
            paint.color = Color.WHITE
            for (flake in flakes) {
                val y = (flake.y + progress * h * flake.speed * 2f) % h
                val x = flake.x + sin(progress * 2f * PI + flake.phase).toFloat() * flake.drift
                paint.alpha = 180
                canvas.drawCircle(x, y, flake.radius, paint)
            }
        }

        val bob = if (isAnimating) sin(progress * 2f * PI).toFloat() * h * 0.018f else 0f
        val tilt = if (isAnimating) sin(progress * 2f * PI).toFloat() * 2.5f else 0f
        val size = minOf(w * 0.82f, h * 0.82f)
        val rect = RectF(
            cx - size / 2f,
            cy - size / 2f + bob,
            cx + size / 2f,
            cy + size / 2f + bob
        )

        canvas.save()
        canvas.rotate(tilt, cx, cy + bob)
        avatar?.let { canvas.drawBitmap(it, null, rect, avatarPaint) }
        canvas.restore()

        paint.shader = null
        paint.alpha = 255
        paint.color = Color.rgb(210, 185, 255)
        paint.textSize = 15f * resources.displayMetrics.density
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = android.graphics.Typeface.DEFAULT_BOLD
        canvas.drawText(
            if (isAnimating) "АМЕЛЬКА ПРОСНУЛАСЬ ✦" else "АМЕЛЬКА ОЖИДАЕТ",
            cx,
            h - 18f,
            paint
        )
    }

    override fun onDetachedFromWindow() {
        stopAnimation()
        super.onDetachedFromWindow()
    }
}
