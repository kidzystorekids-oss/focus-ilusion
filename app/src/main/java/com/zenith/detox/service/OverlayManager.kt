package com.zenith.detox.service

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.CountDownTimer
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import com.zenith.detox.domain.UsageStatsHelper

data class ReelGateStats(
    val appDisplayName: String,
    val reelsWatchedSession: Int,
    val sessionElapsedSeconds: Long,
    val todayScreenTimeMs: Long,
    val weeklyScreenTimeMs: Long
)

class OverlayManager(private val context: Context) {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private var currentView: View? = null
    private var activeTimer: CountDownTimer? = null
    private var sessionTicker: Runnable? = null

    val isShowing: Boolean
        get() = currentView != null

    fun showReelEndGate(
        stats: ReelGateStats,
        pauseSeconds: Int = 7,
        autoCloseSeconds: Int = 5,
        useAccessibilityOverlay: Boolean = true,
        onContinue: () -> Unit,
        onAutoCloseApp: () -> Unit
    ) {
        mainHandler.post {
            dismissInternal()

            val windowType = resolveWindowType(useAccessibilityOverlay) ?: return@post
            val root = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setBackgroundColor(Color.argb(242, 10, 12, 18))
                setPadding(dp(24), dp(36), dp(24), dp(36))
                isClickable = true
                isFocusable = true
            }

            val card = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(22), dp(24), dp(22), dp(24))
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#161A23"))
                    cornerRadius = dp(24).toFloat()
                    setStroke(dp(1), Color.parseColor("#2E3748"))
                }
            }

            val badge = TextView(context).apply {
                text = "${stats.appDisplayName} • REEL PAUSE"
                setTextColor(Color.parseColor("#6EE7B7"))
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
            }

            val title = TextView(context).apply {
                text = "Take a 7s Mindful Pause"
                setTextColor(Color.WHITE)
                textSize = 21f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setPadding(0, dp(8), 0, dp(4))
            }

            val subtitle = TextView(context).apply {
                text = "Har reel ke baad thoda ruk kar check karein:"
                setTextColor(Color.parseColor("#9CA3AF"))
                textSize = 13f
                gravity = Gravity.CENTER
                setPadding(0, 0, 0, dp(16))
            }

            // Stats Grid (2x2)
            val statsGrid = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
            }

            val row1 = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
            val row2 = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }

            val reelsCard = buildStatBox("Reels Watched", "${stats.reelsWatchedSession}")
            val sessionTimeValue = TextView(context)
            val sessionCard = buildStatBoxWithRef(
                "App Open Time",
                UsageStatsHelper.formatSecondsMmSs(stats.sessionElapsedSeconds),
                sessionTimeValue
            )

            val todayCard = buildStatBox(
                "Today Screen Time",
                UsageStatsHelper.formatDurationShort(stats.todayScreenTimeMs)
            )
            val weekCard = buildStatBox(
                "Weekly Screen Time",
                UsageStatsHelper.formatDurationShort(stats.weeklyScreenTimeMs)
            )

            row1.addView(reelsCard, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(8) })
            row1.addView(sessionCard, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dp(8) })
            row2.addView(todayCard, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(8); topMargin = dp(10) })
            row2.addView(weekCard, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dp(8); topMargin = dp(10) })

            statsGrid.addView(row1)
            statsGrid.addView(row2)

            val progressBar = ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = pauseSeconds * 10
                progress = 0
                setPadding(0, dp(20), 0, dp(8))
            }

            val countdownText = TextView(context).apply {
                text = "Pause: ${pauseSeconds}s (Close option unlocked after ${pauseSeconds}s)"
                setTextColor(Color.parseColor("#FBBF24"))
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setPadding(0, dp(4), 0, dp(14))
            }

            val closeBtn = Button(context).apply {
                text = "Close Overlay & Continue"
                visibility = View.GONE
                setTextColor(Color.parseColor("#0D0F14"))
                typeface = Typeface.DEFAULT_BOLD
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#6EE7B7"))
                    cornerRadius = dp(14).toFloat()
                }
                setPadding(dp(18), dp(12), dp(18), dp(12))
                setOnClickListener {
                    dismissInternal()
                    onContinue()
                }
            }

            val exitNowBtn = Button(context).apply {
                text = "Exit App Now"
                setTextColor(Color.parseColor("#F87171"))
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#23181C"))
                    cornerRadius = dp(14).toFloat()
                    setStroke(dp(1), Color.parseColor("#7F1D1D"))
                }
                setPadding(dp(18), dp(10), dp(18), dp(10))
                setOnClickListener {
                    dismissInternal()
                    onAutoCloseApp()
                }
            }

            card.addView(badge)
            card.addView(title)
            card.addView(subtitle)
            card.addView(statsGrid, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            card.addView(progressBar, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            card.addView(countdownText)
            card.addView(closeBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) })
            card.addView(exitNowBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

            root.addView(card, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

            val params = buildOverlayLayoutParams(windowType)
            runCatching {
                windowManager.addView(root, params)
                currentView = root
            }.onFailure { return@post }

            // Live session ticker while overlay is visible
            var elapsedSec = stats.sessionElapsedSeconds
            sessionTicker = object : Runnable {
                override fun run() {
                    elapsedSec++
                    sessionTimeValue.text = UsageStatsHelper.formatSecondsMmSs(elapsedSec)
                    mainHandler.postDelayed(this, 1000L)
                }
            }
            mainHandler.postDelayed(sessionTicker!!, 1000L)

            // Phase 1: Mandatory 7s Pause
            activeTimer = object : CountDownTimer(pauseSeconds * 1000L, 100L) {
                override fun onTick(millisUntilFinished: Long) {
                    val remSec = ((millisUntilFinished + 999) / 1000).toInt()
                    val elapsedSteps = (pauseSeconds * 10) - (millisUntilFinished / 100).toInt()
                    progressBar.progress = elapsedSteps.coerceIn(0, pauseSeconds * 10)
                    countdownText.text = "Pause: ${remSec}s • Close button ${remSec}s mein aayega"
                }

                override fun onFinish() {
                    progressBar.progress = progressBar.max
                    closeBtn.visibility = View.VISIBLE
                    title.text = "Continue or Close?"
                    countdownText.setTextColor(Color.parseColor("#F87171"))

                    // Phase 2: 5s decision window before auto-closing the target app
                    activeTimer = object : CountDownTimer(autoCloseSeconds * 1000L, 250L) {
                        override fun onTick(millisUntilFinished: Long) {
                            val rem = ((millisUntilFinished + 999) / 1000).toInt()
                            countdownText.text = "Close nahi kiya toh ${rem}s mein app auto-close ho jayega!"
                            closeBtn.text = "Close Overlay (${rem}s)"
                        }

                        override fun onFinish() {
                            dismissInternal()
                            onAutoCloseApp()
                        }
                    }.start()
                }
            }.start()
        }
    }

    fun showHardBlockOverlay(
        appName: String,
        reason: String,
        isHardMode: Boolean,
        useAccessibilityOverlay: Boolean = true,
        onGoHome: () -> Unit
    ) {
        mainHandler.post {
            dismissInternal()
            val windowType = resolveWindowType(useAccessibilityOverlay) ?: return@post

            val root = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setBackgroundColor(Color.argb(248, 12, 14, 20))
                setPadding(dp(28), dp(40), dp(28), dp(40))
                isClickable = true
                isFocusable = true
            }

            val badge = TextView(context).apply {
                text = if (isHardMode) "HARD MODE • NO WAY OUT" else "ZENITH BLOCKER"
                setTextColor(Color.parseColor("#F87171"))
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
            }

            val title = TextView(context).apply {
                text = "$appName Blocked"
                setTextColor(Color.WHITE)
                textSize = 24f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setPadding(0, dp(10), 0, dp(8))
            }

            val msg = TextView(context).apply {
                text = reason
                setTextColor(Color.parseColor("#D1D5DB"))
                textSize = 15f
                gravity = Gravity.CENTER
                setPadding(0, 0, 0, dp(24))
            }

            val homeBtn = Button(context).apply {
                text = "Return to Zenith Home"
                setTextColor(Color.parseColor("#0D0F14"))
                typeface = Typeface.DEFAULT_BOLD
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#6EE7B7"))
                    cornerRadius = dp(14).toFloat()
                }
                setPadding(dp(22), dp(14), dp(22), dp(14))
                setOnClickListener {
                    dismissInternal()
                    onGoHome()
                }
            }

            root.addView(badge)
            root.addView(title)
            root.addView(msg)
            root.addView(homeBtn)

            runCatching {
                windowManager.addView(root, buildOverlayLayoutParams(windowType))
                currentView = root
            }
        }
    }

    fun showBreatheDelayOverlay(
        appName: String,
        delaySeconds: Int,
        useAccessibilityOverlay: Boolean = true,
        onProceed: () -> Unit,
        onCancelGoHome: () -> Unit
    ) {
        mainHandler.post {
            dismissInternal()
            val windowType = resolveWindowType(useAccessibilityOverlay) ?: return@post

            val root = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setBackgroundColor(Color.argb(244, 11, 15, 22))
                setPadding(dp(28), dp(40), dp(28), dp(40))
                isClickable = true
                isFocusable = true
            }

            val label = TextView(context).apply {
                text = "BREATHE • MINDFUL PAUSE"
                setTextColor(Color.parseColor("#93C5FD"))
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
            }

            val title = TextView(context).apply {
                text = "Inhale... Exhale..."
                setTextColor(Color.WHITE)
                textSize = 24f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setPadding(0, dp(12), 0, dp(8))
            }

            val sub = TextView(context).apply {
                text = "Kya aapko abhi $appName kholna zaroori hai?"
                setTextColor(Color.parseColor("#9CA3AF"))
                textSize = 14f
                gravity = Gravity.CENTER
                setPadding(0, 0, 0, dp(22))
            }

            val continueBtn = Button(context).apply {
                text = "Wait ${delaySeconds}s..."
                isEnabled = false
                setTextColor(Color.WHITE)
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#1F2937"))
                    cornerRadius = dp(14).toFloat()
                }
                setPadding(dp(20), dp(12), dp(20), dp(12))
                setOnClickListener {
                    dismissInternal()
                    onProceed()
                }
            }

            val skipAppBtn = Button(context).apply {
                text = "Skip $appName & Stay Focused"
                setTextColor(Color.parseColor("#0D0F14"))
                typeface = Typeface.DEFAULT_BOLD
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#6EE7B7"))
                    cornerRadius = dp(14).toFloat()
                }
                setPadding(dp(20), dp(12), dp(20), dp(12))
                setOnClickListener {
                    dismissInternal()
                    onCancelGoHome()
                }
            }

            root.addView(label)
            root.addView(title)
            root.addView(sub)
            root.addView(skipAppBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) })
            root.addView(continueBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

            runCatching {
                windowManager.addView(root, buildOverlayLayoutParams(windowType))
                currentView = root
            }.onFailure { return@post }

            activeTimer = object : CountDownTimer(delaySeconds * 1000L, 500L) {
                override fun onTick(millisUntilFinished: Long) {
                    val sec = ((millisUntilFinished + 999) / 1000).toInt()
                    continueBtn.text = "Open anyway (${sec}s)"
                }

                override fun onFinish() {
                    continueBtn.isEnabled = true
                    continueBtn.text = "Open $appName"
                }
            }.start()
        }
    }

    fun showAppEntryTimePrompt(
        appName: String,
        useAccessibilityOverlay: Boolean = true,
        onTimeSelected: (minutes: Int, reason: String) -> Unit,
        onCancelGoHome: () -> Unit
    ) {
        mainHandler.post {
            dismissInternal()
            val windowType = resolveWindowType(useAccessibilityOverlay) ?: return@post

            val root = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setBackgroundColor(Color.argb(244, 10, 12, 18))
                setPadding(dp(24), dp(36), dp(24), dp(36))
                isClickable = true
                isFocusable = true
            }

            val card = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(22), dp(24), dp(22), dp(24))
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#161A23"))
                    cornerRadius = dp(24).toFloat()
                    setStroke(dp(1), Color.parseColor("#2E3748"))
                }
            }

            val badge = TextView(context).apply {
                text = "MINDFUL APP ENTRY"
                setTextColor(Color.parseColor("#6EE7B7"))
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
            }

            val title = TextView(context).apply {
                text = "Kitni der $appName use karna hai?"
                setTextColor(Color.WHITE)
                textSize = 20f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setPadding(0, dp(8), 0, dp(4))
            }

            val sub = TextView(context).apply {
                text = "Time select karein — time khatam hote hi app lock ho jayega"
                setTextColor(Color.parseColor("#9CA3AF"))
                textSize = 12f
                gravity = Gravity.CENTER
                setPadding(0, 0, 0, dp(16))
            }

            var selectedReason = "Quick Check"
            val reasons = listOf("Quick Reply", "Work / Study", "Break", "Just Checking")
            val reasonRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            val reasonBtns = mutableListOf<Button>()
            reasons.forEach { reason ->
                val b = Button(context).apply {
                    text = reason
                    textSize = 10f
                    setPadding(dp(8), dp(6), dp(8), dp(6))
                    setTextColor(if (reason == selectedReason) Color.parseColor("#0D0F14") else Color.WHITE)
                    background = GradientDrawable().apply {
                        setColor(if (reason == selectedReason) Color.parseColor("#6EE7B7") else Color.parseColor("#1F2430"))
                        cornerRadius = dp(10).toFloat()
                    }
                    setOnClickListener {
                        selectedReason = reason
                        reasonBtns.forEachIndexed { idx, btn ->
                            val active = reasons[idx] == selectedReason
                            btn.setTextColor(if (active) Color.parseColor("#0D0F14") else Color.WHITE)
                            (btn.background as? GradientDrawable)?.setColor(
                                if (active) Color.parseColor("#6EE7B7") else Color.parseColor("#1F2430")
                            )
                        }
                    }
                }
                reasonBtns.add(b)
                reasonRow.addView(b, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    leftMargin = dp(3)
                    rightMargin = dp(3)
                })
            }

            val presetsRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                setPadding(0, dp(14), 0, dp(12))
            }
            listOf(1, 5, 10, 15, 30).forEach { mins ->
                val btn = Button(context).apply {
                    text = "${mins}m"
                    setTextColor(Color.WHITE)
                    typeface = Typeface.DEFAULT_BOLD
                    background = GradientDrawable().apply {
                        setColor(Color.parseColor("#242B38"))
                        cornerRadius = dp(12).toFloat()
                    }
                    setOnClickListener {
                        dismissInternal()
                        onTimeSelected(mins, selectedReason)
                    }
                }
                presetsRow.addView(btn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    leftMargin = dp(4)
                    rightMargin = dp(4)
                })
            }

            val exitBtn = Button(context).apply {
                text = "Rehne Do • Return Home"
                setTextColor(Color.parseColor("#0D0F14"))
                typeface = Typeface.DEFAULT_BOLD
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#6EE7B7"))
                    cornerRadius = dp(14).toFloat()
                }
                setPadding(dp(18), dp(12), dp(18), dp(12))
                setOnClickListener {
                    dismissInternal()
                    onCancelGoHome()
                }
            }

            card.addView(badge)
            card.addView(title)
            card.addView(sub)
            card.addView(reasonRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            card.addView(presetsRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            card.addView(exitBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            root.addView(card, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

            runCatching {
                windowManager.addView(root, buildOverlayLayoutParams(windowType))
                currentView = root
            }
        }
    }

    fun showSessionTimeUpOverlay(
        appName: String,
        grantedMinutes: Int,
        allowExtraMinutes: Boolean,
        useAccessibilityOverlay: Boolean = true,
        onAddTwoMinutes: () -> Unit,
        onExitHome: () -> Unit
    ) {
        mainHandler.post {
            dismissInternal()
            val windowType = resolveWindowType(useAccessibilityOverlay) ?: return@post

            val root = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setBackgroundColor(Color.argb(248, 12, 14, 20))
                setPadding(dp(28), dp(40), dp(28), dp(40))
                isClickable = true
                isFocusable = true
            }

            val badge = TextView(context).apply {
                text = "ENTRY TIME COMPLETE"
                setTextColor(Color.parseColor("#FBBF24"))
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
            }

            val title = TextView(context).apply {
                text = "$appName Time's Up!"
                setTextColor(Color.WHITE)
                textSize = 24f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setPadding(0, dp(10), 0, dp(8))
            }

            val msg = TextView(context).apply {
                text = "Aapne jo $grantedMinutes min select kiye the woh poore ho gaye."
                setTextColor(Color.parseColor("#D1D5DB"))
                textSize = 14f
                gravity = Gravity.CENTER
                setPadding(0, 0, 0, dp(22))
            }

            val homeBtn = Button(context).apply {
                text = "Exit App & Stay Focused"
                setTextColor(Color.parseColor("#0D0F14"))
                typeface = Typeface.DEFAULT_BOLD
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#6EE7B7"))
                    cornerRadius = dp(14).toFloat()
                }
                setPadding(dp(22), dp(14), dp(22), dp(14))
                setOnClickListener {
                    dismissInternal()
                    onExitHome()
                }
            }

            root.addView(badge)
            root.addView(title)
            root.addView(msg)
            root.addView(homeBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) })

            if (allowExtraMinutes) {
                val extraBtn = Button(context).apply {
                    text = "+2 Min Extra"
                    setTextColor(Color.WHITE)
                    background = GradientDrawable().apply {
                        setColor(Color.parseColor("#1F2937"))
                        cornerRadius = dp(14).toFloat()
                    }
                    setPadding(dp(20), dp(12), dp(20), dp(12))
                    setOnClickListener {
                        dismissInternal()
                        onAddTwoMinutes()
                    }
                }
                root.addView(extraBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            }

            runCatching {
                windowManager.addView(root, buildOverlayLayoutParams(windowType))
                currentView = root
            }
        }
    }

    fun dismiss() {
        mainHandler.post { dismissInternal() }
    }

    private fun dismissInternal() {
        activeTimer?.cancel()
        activeTimer = null
        sessionTicker?.let { mainHandler.removeCallbacks(it) }
        sessionTicker = null
        currentView?.let { v ->
            runCatching { windowManager.removeViewImmediate(v) }
        }
        currentView = null
    }

    private fun resolveWindowType(useAccessibilityOverlay: Boolean): Int? {
        if (useAccessibilityOverlay) {
            return WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        }
        if (!Settings.canDrawOverlays(context)) return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
    }

    private fun buildOverlayLayoutParams(windowType: Int): WindowManager.LayoutParams {
        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            windowType,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }
    }

    private fun buildStatBox(label: String, value: String): LinearLayout {
        val tv = TextView(context)
        return buildStatBoxWithRef(label, value, tv)
    }

    private fun buildStatBoxWithRef(label: String, value: String, valueView: TextView): LinearLayout {
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1F2430"))
                cornerRadius = dp(14).toFloat()
            }
            addView(TextView(context).apply {
                text = label
                setTextColor(Color.parseColor("#9CA3AF"))
                textSize = 11f
            })
            valueView.apply {
                text = value
                setTextColor(Color.WHITE)
                textSize = 17f
                typeface = Typeface.DEFAULT_BOLD
                setPadding(0, dp(4), 0, 0)
            }
            addView(valueView)
        }
    }

    private fun dp(value: Int): Int {
        return (value * context.resources.displayMetrics.density).toInt()
    }
}
