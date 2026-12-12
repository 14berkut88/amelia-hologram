package com.amelia.hologram

import android.app.*
import android.content.*
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.*
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.*
import kotlin.math.abs
import kotlin.math.min

class FloatingService : Service() {

    private lateinit var windowManager: WindowManager
    private var avatar: View? = null
    private var chatPanel: View? = null
    private lateinit var params: WindowManager.LayoutParams

    private val avatarSize get() = dp(72)

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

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
            setStroke(dp(3), Color.rgb(80, 255, 190))
        }

        val container = FrameLayout(this).apply {
            background = border
            elevation = dp(8).toFloat()
        }

        val image = ImageView(this).apply {
            setImageResource(R.drawable.amelia_avatar)
            scaleType = ImageView.ScaleType.CENTER_CROP
            clipToOutline = true
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.TRANSPARENT)
            }
        }

        val inset = dp(4)
        container.addView(
            image,
            FrameLayout.LayoutParams(
                avatarSize - inset * 2,
                avatarSize - inset * 2,
                Gravity.CENTER
            )
        )

        params = WindowManager.LayoutParams(
            avatarSize,
            avatarSize,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(40)
            y = dp(180)
        }

        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false

        container.setOnTouchListener { view, event ->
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

                    if (abs(dx) > dp(5) || abs(dy) > dp(5)) {
                        moved = true
                    }

                    params.x = startX + dx
                    params.y = startY + dy
                    windowManager.updateViewLayout(view, params)
                    true
                }

                MotionEvent.ACTION_UP -> {
                    if (!moved) toggleChatPanel()
                    true
                }

                else -> true
            }
        }

        windowManager.addView(container, params)
        avatar = container
    }

    private fun toggleChatPanel() {
        if (chatPanel != null) {
            closeChatPanel()
        } else {
            createChatPanel()
        }
    }

    private fun createChatPanel() {
        val screenWidth = resources.displayMetrics.widthPixels
        val screenHeight = resources.displayMetrics.heightPixels
        val panelWidth = min(dp(310), screenWidth - dp(24))
        val panelHeight = min(dp(410), screenHeight - dp(80))

        val panelBackground = GradientDrawable().apply {
            setColor(Color.rgb(27, 20, 38))
            cornerRadius = dp(20).toFloat()
            setStroke(dp(2), Color.rgb(150, 65, 190))
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = panelBackground
            setPadding(dp(12), dp(10), dp(12), dp(12))
            isFocusableInTouchMode = true
        }

        // Заголовок
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val title = TextView(this).apply {
            text = "✦ АМЕЛИЯ"
            textSize = 19f
            setTextColor(Color.rgb(100, 255, 200))
            setTypeface(null, android.graphics.Typeface.BOLD)
        }

        val close = TextView(this).apply {
            text = "✕"
            textSize = 22f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setPadding(dp(12), dp(4), dp(4), dp(4))
            setOnClickListener { closeChatPanel() }
        }

        header.addView(
            title,
            LinearLayout.LayoutParams(0, dp(42), 1f)
        )
        header.addView(close)
        root.addView(header)

        val subtitle = TextView(this).apply {
            text = "Всегда рядом ♥"
            textSize = 12f
            setTextColor(Color.rgb(190, 145, 220))
        }
        root.addView(subtitle)

        // Область истории
        val messages = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(2), dp(10), dp(2), dp(10))
        }

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            addView(
                messages,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT
                )
            )
        }

        root.addView(
            scroll,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        fun addMessage(author: String, message: String, fromUser: Boolean) {
            val bubble = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(11), dp(8), dp(11), dp(8))
                background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(
                        if (fromUser) Color.rgb(76, 35, 125)
                        else Color.rgb(48, 39, 67)
                    )
                }
            }

            val name = TextView(this).apply {
                text = author
                textSize = 11f
                setTextColor(
                    if (fromUser) Color.rgb(150, 220, 255)
                    else Color.rgb(100, 255, 200)
                )
            }

            val body = TextView(this).apply {
                text = message
                textSize = 14f
                setTextColor(Color.WHITE)
            }

            bubble.addView(name)
            bubble.addView(body)

            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = if (fromUser) Gravity.END else Gravity.START
                setPadding(0, dp(4), 0, dp(4))
                addView(
                    bubble,
                    LinearLayout.LayoutParams(
                        (panelWidth * 0.84f).toInt(),
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                )
            }

            messages.addView(row)
            scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
        }

        addMessage(
            "Амелия",
            "Привет! Я здесь. Ну что, будем общаться? ❤️",
            false
        )

        // Поле ввода и отправка
        val inputRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val input = EditText(this).apply {
            hint = "Написать сообщение..."
            textSize = 14f
            setSingleLine(true)
            imeOptions = EditorInfo.IME_ACTION_SEND
            setTextColor(Color.WHITE)
            setHintTextColor(Color.rgb(155, 140, 170))
            setPadding(dp(10), dp(8), dp(10), dp(8))
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.rgb(43, 32, 58))
                setStroke(dp(1), Color.rgb(125, 65, 175))
            }
        }

        val send = Button(this).apply {
            text = "➤"
            textSize = 19f
            setTextColor(Color.WHITE)
            setPadding(dp(4), 0, dp(4), 0)
            backgroundTintList =
                android.content.res.ColorStateList.valueOf(
                    Color.rgb(105, 35, 180)
                )
        }

        fun sendMessage() {
            val message = input.text.toString().trim()
            if (message.isEmpty()) return

            addMessage("Ты", message, true)
            input.text.clear()

            addMessage(
                "Амелия",
                "Сообщение получила! Пока я работаю без ИИ-модели. " +
                    "Но скоро подключим мои мозги. ❤️",
                false
            )
        }

        send.setOnClickListener { sendMessage() }

        input.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                sendMessage()
                true
            } else {
                false
            }
        }

        inputRow.addView(
            input,
            LinearLayout.LayoutParams(0, dp(48), 1f)
        )
        inputRow.addView(
            send,
            LinearLayout.LayoutParams(dp(54), dp(48))
        )

        root.addView(inputRow)

        val panelParams = WindowManager.LayoutParams(
            panelWidth,
            panelHeight,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE

            val rightX = params.x + avatarSize + dp(8)
            x = if (rightX + panelWidth < screenWidth) {
                rightX
            } else {
                (params.x - panelWidth - dp(8)).coerceAtLeast(dp(8))
            }

            y = params.y.coerceAtMost(
                (screenHeight - panelHeight - dp(16)).coerceAtLeast(dp(8))
            )
        }

        windowManager.addView(root, panelParams)
        chatPanel = root
    }

    private fun closeChatPanel() {
        chatPanel?.let {
            val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
            imm.hideSoftInputFromWindow(it.windowToken, 0)

            if (it.isAttachedToWindow) {
                windowManager.removeView(it)
            }
        }
        chatPanel = null
    }

    override fun onDestroy() {
        closeChatPanel()

        avatar?.let {
            if (it.isAttachedToWindow) {
                windowManager.removeView(it)
            }
        }

        avatar = null
        super.onDestroy()
    }
}
