package com.pebbly.app.feature.focusshield

import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.pebbly.app.MainActivity
import com.pebbly.app.PebblyApplication
import com.pebbly.app.R
import com.pebbly.app.core.database.PebbleLedgerEntity
import com.pebbly.app.feature.widget.PebblyGlanceWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.Locale

class FocusShieldService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val evaluator = FocusShieldEvaluator()

    private var monitorJob: Job? = null
    private var windowManager: WindowManager? = null
    private var shieldView: View? = null
    private var lastForegroundPkg: String? = null
    private var previousInterruptionFilter: Int? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_SHIELD -> {
                serviceScope.launch {
                    endSessionCleanly()
                    stopSelf()
                }
                return START_NOT_STICKY
            }
            ACTION_TAKE_BREAK -> {
                serviceScope.launch {
                    val container = (application as PebblyApplication).container
                    val prefs = container.preferences.preferences.first()
                    val breakUntil = System.currentTimeMillis() + BREAK_DURATION_MILLIS
                    container.preferences.setActiveFocusSession(
                        taskId = prefs.activeFocusTaskId,
                        taskTitle = prefs.activeFocusTaskTitle,
                        endsAtMillis = prefs.activeFocusEndsAtMillis,
                        breakUntilMillis = breakUntil
                    )
                    removeOverlay()
                }
                return START_STICKY
            }
            ACTION_COMPLETE_FOCUS_TASK -> {
                serviceScope.launch {
                    val container = (application as PebblyApplication).container
                    val prefs = container.preferences.preferences.first()
                    val taskId = prefs.activeFocusTaskId
                    if (taskId != null) {
                        val task = container.database.taskDao().getById(taskId)
                        if (task != null && !task.isCompleted) {
                            val pet = container.database.petStateDao().getPetStateOnce()
                            if (pet != null) {
                                val transition = container.rewardCalculator.toggleTaskCompletion(
                                    task = task,
                                    petState = pet,
                                    nowEpochMillis = System.currentTimeMillis(),
                                    todayEpochDay = LocalDate.now().toEpochDay()
                                )
                                val finalPet = if (transition.triggeredAdventure) {
                                    container.alarmScheduler.scheduleAdventureReturn()
                                    container.adventureManager.startAdventure(transition.updatedPetState, System.currentTimeMillis())
                                } else {
                                    transition.updatedPetState
                                }
                                container.database.taskDao().update(transition.updatedTask)
                                container.database.petStateDao().upsert(container.evolutionEngine.syncUnlockedTraitsCsv(finalPet))
                                if (transition.reward.pebbleDelta > 0) {
                                    container.database.pebbleLedgerDao().insert(
                                        PebbleLedgerEntity(
                                            deltaPebbles = transition.reward.pebbleDelta,
                                            deltaSparks = transition.reward.sparkDelta,
                                            reason = "Deep Focus: ${task.title}"
                                        )
                                    )
                                }
                                PebblyGlanceWidget.refreshAll(this@FocusShieldService)
                            }
                        }
                    }
                    endSessionCleanly()
                    stopSelf()
                }
                return START_NOT_STICKY
            }
        }

        val taskTitle = intent?.getStringExtra(EXTRA_TASK_TITLE) ?: "Deep Focus"
        val endsAtMillis = intent?.getLongExtra(EXTRA_ENDS_AT_MILLIS, 0L) ?: 0L
        startForeground(NOTIFICATION_ID, buildNotification(taskTitle, endsAtMillis))
        maybeEnableDnd()
        startMonitoringLoop()
        return START_STICKY
    }

    private fun startMonitoringLoop() {
        monitorJob?.cancel()
        monitorJob = serviceScope.launch {
            val container = (application as PebblyApplication).container
            while (isActive) {
                val prefs = container.preferences.preferences.first()
                val now = System.currentTimeMillis()
                val endsAt = prefs.activeFocusEndsAtMillis
                val taskTitle = prefs.activeFocusTaskTitle ?: "Deep Focus"

                if (endsAt == null || now >= endsAt) {
                    endSessionCleanly()
                    stopSelf()
                    break
                }

                // Update persistent notification countdown
                getSystemService(NotificationManager::class.java)?.notify(
                    NOTIFICATION_ID,
                    buildNotification(taskTitle, endsAt)
                )

                if (prefs.focusShieldEnabled && FocusShieldPermissionHelper.hasUsageStatsPermission(this@FocusShieldService)) {
                    val fgPkg = withContext(Dispatchers.IO) { queryForegroundPackage(now) }
                    if (fgPkg != null) lastForegroundPkg = fgPkg

                    val blocked = FocusCatalog.activeBlockedSet(prefs.disabledShieldPackagesCsv)
                    val shouldBlock = evaluator.shouldShieldPackage(
                        foregroundPackage = lastForegroundPkg,
                        ownPackageName = packageName,
                        shieldEnabled = prefs.focusShieldEnabled,
                        sessionEndsAtMillis = endsAt,
                        breakUntilMillis = prefs.focusBreakUntilMillis,
                        nowMillis = now,
                        blockedPackages = blocked
                    )

                    if (shouldBlock) {
                        val remainingText = formatRemaining(endsAt - now)
                        if (Settings.canDrawOverlays(this@FocusShieldService)) {
                            showOverlayShield(taskTitle, remainingText)
                        } else {
                            removeOverlay()
                            val shieldIntent = Intent(this@FocusShieldService, FocusShieldActivity::class.java).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                                putExtra(EXTRA_TASK_TITLE, taskTitle)
                                putExtra(EXTRA_ENDS_AT_MILLIS, endsAt)
                            }
                            startActivity(shieldIntent)
                        }
                    } else if (lastForegroundPkg == packageName ||
                        (prefs.focusBreakUntilMillis != null && now < prefs.focusBreakUntilMillis)
                    ) {
                        removeOverlay()
                    }
                } else {
                    removeOverlay()
                }

                delay(1_000L)
            }
        }
    }

    private fun queryForegroundPackage(nowMillis: Long): String? {
        val usm = getSystemService(UsageStatsManager::class.java) ?: return null
        val events = usm.queryEvents(nowMillis - 6_000L, nowMillis)
        val event = UsageEvents.Event()
        var latestPkg: String? = null
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED) {
                latestPkg = event.packageName
            }
        }
        return latestPkg
    }

    private fun showOverlayShield(taskTitle: String, remainingText: String) {
        if (shieldView != null) return
        windowManager = getSystemService(WindowManager::class.java)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(64, 96, 64, 96)
            setBackgroundColor(Color.parseColor("#F5FAF6F0"))
        }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(48, 48, 48, 48)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#FFFFFF"))
                cornerRadius = 48f
                setStroke(3, Color.parseColor("#F4A259"))
            }
            elevation = 18f
        }

        val badge = TextView(this).apply {
            text = "🐾 Cozy Deep Focus Shield"
            setTextColor(Color.parseColor("#F4A259"))
            textSize = 14f
        }
        val titleView = TextView(this).apply {
            text = "Focusing on: $taskTitle"
            setTextColor(Color.parseColor("#2D2622"))
            textSize = 18f
            setPadding(0, 16, 0, 8)
            gravity = Gravity.CENTER
        }
        val subtitleView = TextView(this).apply {
            text = "$remainingText remaining • Social & entertainment apps are gently paused."
            setTextColor(Color.parseColor("#7A6F66"))
            textSize = 13f
            setPadding(0, 0, 0, 28)
            gravity = Gravity.CENTER
        }

        val backBtn = Button(this).apply {
            text = "Back to Pebbly"
            setBackgroundColor(Color.parseColor("#6BBF8E"))
            setTextColor(Color.WHITE)
            setOnClickListener {
                removeOverlay()
                startActivity(Intent(this@FocusShieldService, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                })
            }
        }

        val breakBtn = Button(this).apply {
            text = "Take a 5m Break (Zero Guilt)"
            setOnClickListener {
                startService(Intent(this@FocusShieldService, FocusShieldService::class.java).apply {
                    action = ACTION_TAKE_BREAK
                })
            }
        }

        val stopBtn = Button(this).apply {
            text = "End Focus Session"
            setOnClickListener {
                startService(Intent(this@FocusShieldService, FocusShieldService::class.java).apply {
                    action = ACTION_STOP_SHIELD
                })
            }
        }

        card.addView(badge)
        card.addView(titleView)
        card.addView(subtitleView)
        card.addView(backBtn)
        card.addView(breakBtn)
        card.addView(stopBtn)
        root.addView(card)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        shieldView = root
        windowManager?.addView(root, params)
    }

    private fun removeOverlay() {
        shieldView?.let { view ->
            runCatching { windowManager?.removeView(view) }
        }
        shieldView = null
    }

    private fun maybeEnableDnd() {
        serviceScope.launch {
            val prefs = (application as PebblyApplication).container.preferences.preferences.first()
            if (!prefs.focusAutoDndEnabled || !FocusShieldPermissionHelper.hasDndPolicyAccess(this@FocusShieldService)) return@launch
            val nm = getSystemService(NotificationManager::class.java) ?: return@launch
            if (previousInterruptionFilter == null) {
                previousInterruptionFilter = nm.currentInterruptionFilter
            }
            nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
        }
    }

    private fun restoreDndIfChanged() {
        val prev = previousInterruptionFilter ?: return
        if (FocusShieldPermissionHelper.hasDndPolicyAccess(this)) {
            getSystemService(NotificationManager::class.java)?.setInterruptionFilter(prev)
        }
        previousInterruptionFilter = null
    }

    private suspend fun endSessionCleanly() {
        removeOverlay()
        restoreDndIfChanged()
        (application as PebblyApplication).container.preferences.setActiveFocusSession(null, null, null, null)
    }

    private fun buildNotification(taskTitle: String, endsAtMillis: Long): android.app.Notification {
        val remaining = formatRemaining((endsAtMillis - System.currentTimeMillis()).coerceAtLeast(0L))
        val openPending = PendingIntent.getActivity(
            this,
            5501,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopPending = PendingIntent.getService(
            this,
            5502,
            Intent(this, FocusShieldService::class.java).apply { action = ACTION_STOP_SHIELD },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val completePending = PendingIntent.getService(
            this,
            5503,
            Intent(this, FocusShieldService::class.java).apply { action = ACTION_COMPLETE_FOCUS_TASK },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, PebblyApplication.CHANNEL_FOCUS)
            .setSmallIcon(R.drawable.ic_pebbly_paw)
            .setContentTitle("Deep Focus: $taskTitle ($remaining)")
            .setContentText("Cozy App Shield active — zero guilt if you pause.")
            .setContentIntent(openPending)
            .setOngoing(true)
            .addAction(0, "Complete Task", completePending)
            .addAction(0, "Stop Shield", stopPending)
            .build()
    }

    private fun formatRemaining(millis: Long): String {
        val totalSec = (millis / 1000L).coerceAtLeast(0L)
        return String.format(Locale.US, "%02d:%02d", totalSec / 60L, totalSec % 60L)
    }

    override fun onDestroy() {
        monitorJob?.cancel()
        removeOverlay()
        restoreDndIfChanged()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val NOTIFICATION_ID = 5500
        const val BREAK_DURATION_MILLIS = 5 * 60 * 1000L
        const val ACTION_STOP_SHIELD = "com.pebbly.app.ACTION_STOP_SHIELD"
        const val ACTION_TAKE_BREAK = "com.pebbly.app.ACTION_TAKE_BREAK"
        const val ACTION_COMPLETE_FOCUS_TASK = "com.pebbly.app.ACTION_COMPLETE_FOCUS_TASK"
        const val EXTRA_TASK_TITLE = "extra_focus_task_title"
        const val EXTRA_ENDS_AT_MILLIS = "extra_focus_ends_at_millis"

        fun startSession(context: Context, taskTitle: String, endsAtMillis: Long) {
            val intent = Intent(context, FocusShieldService::class.java).apply {
                putExtra(EXTRA_TASK_TITLE, taskTitle)
                putExtra(EXTRA_ENDS_AT_MILLIS, endsAtMillis)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stopSession(context: Context) {
            context.startService(Intent(context, FocusShieldService::class.java).apply {
                action = ACTION_STOP_SHIELD
            })
        }

        fun takeBreak(context: Context) {
            context.startService(Intent(context, FocusShieldService::class.java).apply {
                action = ACTION_TAKE_BREAK
            })
        }
    }
}
