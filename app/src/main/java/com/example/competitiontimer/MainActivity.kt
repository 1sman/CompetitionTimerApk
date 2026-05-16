package com.example.competitiontimer

import android.app.Activity
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.TextView
import java.util.Locale

class MainActivity : Activity() {

    private lateinit var tvPhase: TextView
    private lateinit var tvTotalTime: TextView
    private lateinit var tvPhaseRemain: TextView
    private lateinit var tvAlert: TextView
    private lateinit var btnStartPause: Button
    private lateinit var btnReset: Button
    private lateinit var btnNext: Button

    private val handler = Handler(Looper.getMainLooper())

    private var isRunning = false
    private var elapsedSeconds = 0
    private var baseElapsedSeconds = 0
    private var startRealtimeMs = 0L

    /** 已经提醒过的总计时秒数，防止同一个时间点重复提醒。 */
    private val remindedMarks = mutableSetOf<Int>()

    /** 用于避免旧的 3 秒隐藏任务误删新的提示。 */
    private var alertToken = 0

    private val tickRunnable = object : Runnable {
        override fun run() {
            if (!isRunning) return

            val oldElapsed = elapsedSeconds
            val now = SystemClock.elapsedRealtime()
            val runningSeconds = ((now - startRealtimeMs) / 1000L).toInt()
            elapsedSeconds = (baseElapsedSeconds + runningSeconds).coerceAtMost(TOTAL_SECONDS)

            if (elapsedSeconds != oldElapsed) {
                updateUi()
                checkReminder(oldElapsed, elapsedSeconds)
            }

            if (elapsedSeconds >= TOTAL_SECONDS) {
                stopTimer()
                return
            }

            // 100ms 轮询，但界面只按秒变化；用 elapsedRealtime 计算真实经过时间，避免累计漂移。
            handler.postDelayed(this, 100L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(R.layout.activity_main)

        tvPhase = findViewById(R.id.tvPhase)
        tvTotalTime = findViewById(R.id.tvTotalTime)
        tvPhaseRemain = findViewById(R.id.tvPhaseRemain)
        tvAlert = findViewById(R.id.tvAlert)
        btnStartPause = findViewById(R.id.btnStartPause)
        btnReset = findViewById(R.id.btnReset)
        btnNext = findViewById(R.id.btnNext)

        btnStartPause.setOnClickListener {
            if (isRunning) pauseTimer() else startTimer()
        }

        btnReset.setOnClickListener {
            resetTimer()
        }

        btnNext.setOnClickListener {
            resetTimer()
        }

        updateUi()
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
    }

    private fun startTimer() {
        if (elapsedSeconds >= TOTAL_SECONDS) return

        isRunning = true
        baseElapsedSeconds = elapsedSeconds
        startRealtimeMs = SystemClock.elapsedRealtime()
        btnStartPause.text = "暂停"
        handler.removeCallbacks(tickRunnable)
        handler.post(tickRunnable)
    }

    private fun pauseTimer() {
        if (!isRunning) return

        // 先按真实时间补一次秒数，再暂停。
        val now = SystemClock.elapsedRealtime()
        val runningSeconds = ((now - startRealtimeMs) / 1000L).toInt()
        elapsedSeconds = (baseElapsedSeconds + runningSeconds).coerceAtMost(TOTAL_SECONDS)

        isRunning = false
        handler.removeCallbacks(tickRunnable)
        btnStartPause.text = if (elapsedSeconds >= TOTAL_SECONDS) "开始" else "继续"
        updateUi()
    }

    private fun stopTimer() {
        isRunning = false
        handler.removeCallbacks(tickRunnable)
        btnStartPause.text = "开始"
        updateUi()
    }

    private fun resetTimer() {
        isRunning = false
        handler.removeCallbacks(tickRunnable)

        elapsedSeconds = 0
        baseElapsedSeconds = 0
        startRealtimeMs = 0L
        remindedMarks.clear()
        hideAlertImmediately()

        btnStartPause.text = "开始"
        updateUi()
    }

    private fun updateUi() {
        tvTotalTime.text = formatTime(elapsedSeconds)
        tvPhase.text = currentPhaseText(elapsedSeconds)
        tvPhaseRemain.text = "当前阶段剩余：${formatTime(currentPhaseRemaining(elapsedSeconds))}"
    }

    private fun checkReminder(oldSeconds: Int, newSeconds: Int) {
        for (mark in REMINDER_MARKS) {
            val crossedThisMark = oldSeconds < mark.second && newSeconds >= mark.second
            val notReminded = !remindedMarks.contains(mark.second)

            if (crossedThisMark && notReminded) {
                remindedMarks.add(mark.second)
                showAlert(mark.message)
                vibrateOnce()
            }
        }
    }

    private fun showAlert(message: String) {
        alertToken += 1
        val currentToken = alertToken

        tvAlert.text = message
        tvAlert.visibility = View.VISIBLE

        handler.postDelayed({
            if (currentToken == alertToken) {
                tvAlert.visibility = View.INVISIBLE
                tvAlert.text = ""
            }
        }, ALERT_VISIBLE_MS)
    }

    private fun hideAlertImmediately() {
        alertToken += 1
        tvAlert.visibility = View.INVISIBLE
        tvAlert.text = ""
    }

    private fun vibrateOnce() {
        val vibrator: Vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            manager.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }

        if (!vibrator.hasVibrator()) return

        val effect = VibrationEffect.createOneShot(
            VIBRATE_MS,
            VibrationEffect.DEFAULT_AMPLITUDE
        )
        vibrator.vibrate(effect)
    }

    private fun currentPhaseText(seconds: Int): String {
        return when {
            seconds < DEFENSE_END_SECONDS -> "答辩阶段"
            seconds < TOTAL_SECONDS -> "问答阶段"
            else -> "比赛结束"
        }
    }

    private fun currentPhaseRemaining(seconds: Int): Int {
        return when {
            seconds < DEFENSE_END_SECONDS -> DEFENSE_END_SECONDS - seconds
            seconds < TOTAL_SECONDS -> TOTAL_SECONDS - seconds
            else -> 0
        }
    }

    private fun formatTime(totalSeconds: Int): String {
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        return String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
    }

    private data class ReminderMark(
        val second: Int,
        val message: String
    )

    private companion object {
        const val DEFENSE_END_SECONDS = 8 * 60
        const val QA_WARNING_SECONDS = 13 * 60
        const val TOTAL_SECONDS = 15 * 60
        const val ALERT_VISIBLE_MS = 3_000L
        const val VIBRATE_MS = 700L

        val REMINDER_MARKS = listOf(
            ReminderMark(6 * 60, "还剩两分钟"),
            ReminderMark(DEFENSE_END_SECONDS, "时间到"),
            ReminderMark(QA_WARNING_SECONDS, "还剩两分钟"),
            ReminderMark(TOTAL_SECONDS, "时间到")
        )
    }
}
