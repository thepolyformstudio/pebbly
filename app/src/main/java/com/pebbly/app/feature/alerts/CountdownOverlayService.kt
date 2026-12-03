package com.pebbly.app.feature.alerts

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.CountDownTimer
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.pebbly.app.PebblyApplication
import com.pebbly.app.R

class CountdownOverlayService : Service() {

    private var windowManager: WindowManager? = null
    private var overlayView: View? = null
    private var timer: CountDownTimer? = null

    companion object {
        const val EXTRA_IS_PRO = "extra_is_pro"
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val taskId = intent?.getLongExtra(AlertReceiver.EXTRA_TASK_ID, -1L) ?: -1L
        val taskTitle = intent?.getStringExtra(AlertReceiver.EXTRA_TASK_TITLE) ?: "Upcoming Task"
        val isProMode = intent?.getBooleanExtra(EXTRA_IS_PRO, false) ?: false

        val notification = NotificationCompat.Builder(this, PebblyApplication.CHANNEL_OVERLAY)
            .setSmallIcon(R.drawable.ic_pebbly_paw)
            .setContentTitle("1-Min Task Countdown")
            .setContentText(taskTitle)
            .setOngoing(true)
            .build()
        startForeground(4401, notification)

        if (!Settings.canDrawOverlays(this)) {
            AlertReceiver.postTaskAlertNotification(this, taskId, taskTitle, 1, isProMode = isProMode)
            stopSelf()
            return START_NOT_STICKY
        }

        showOverlayBubble(taskId, taskTitle, isProMode)
        return START_NOT_STICKY
    }

    private fun showOverlayBubble(taskId: Long, taskTitle: String, isProMode: Boolean) {
        removeOverlay()
        windowManager = getSystemService(WindowManager::class.java)

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 26, 36, 26)
            background = GradientDrawable().apply {
                setColor(Color.parseColor(if (isProMode) "#1A1D25" else "#FAF6F0"))
                cornerRadius = 48f
                setStroke(3, Color.parseColor(if (isProMode) "#3B82F6" else "#F4A259"))
            }
            elevation = 16f
        }

        val headerText = TextView(this).apply {
            text = if (isProMode) "⏱️ $taskTitle" else "🐾 $taskTitle"
            setTextColor(Color.parseColor(if (isProMode) "#ECEFF4" else "#2D2622"))
            textSize = 13f
        }
        val countdownText = TextView(this).apply {
            text = "00:59"
            setTextColor(Color.parseColor(if (isProMode) "#60A5FA" else "#F4A259"))
            textSize = 20f
        }

        val actionsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 12, 0, 0)
        }
        val doneBtn = Button(this).apply {
            text = "Done"
            setOnClickListener {
                sendBroadcast(Intent(this@CountdownOverlayService, AlertReceiver::class.java).apply {
                    action = AlertReceiver.ACTION_COMPLETE_TASK
                    putExtra(AlertReceiver.EXTRA_TASK_ID, taskId)
                    putExtra(AlertReceiver.EXTRA_TASK_TITLE, taskTitle)
                })
                stopSelf()
            }
        }
        val deferBtn = Button(this).apply {
            text = "Defer"
            setOnClickListener { stopSelf() }
        }
        actionsRow.addView(doneBtn)
        actionsRow.addView(deferBtn)

        container.addView(headerText)
        container.addView(countdownText)
        container.addView(actionsRow)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 48
            y = 220
        }

        var initialX = 0
        var initialY = 0
        var touchX = 0f
        var touchY = 0f
        container.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = initialX + (event.rawX - touchX).toInt()
                    params.y = initialY + (event.rawY - touchY).toInt()
                    windowManager?.updateViewLayout(container, params)
                    true
                }
                else -> false
            }
        }

        overlayView = container
        windowManager?.addView(container, params)

        timer = object : CountDownTimer(59_000L, 1_000L) {
            override fun onTick(millisUntilFinished: Long) {
                val secs = (millisUntilFinished / 1000L).toInt().coerceAtLeast(0)
                countdownText.text = String.format("00:%02d", secs)
            }

            override fun onFinish() {
                countdownText.text = "00:00"
                stopSelf()
            }
        }.start()
    }

    private fun removeOverlay() {
        timer?.cancel()
        timer = null
        overlayView?.let { view ->
            runCatching { windowManager?.removeView(view) }
        }
        overlayView = null
    }

    override fun onDestroy() {
        removeOverlay()
        super.onDestroy()
    }
}
