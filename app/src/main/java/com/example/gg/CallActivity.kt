package com.example.gg

import android.os.Bundle
import android.os.CountDownTimer
import android.view.View
import android.widget.ImageButton
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class CallActivity : AppCompatActivity() {

    private var isMuted = false
    private var isSpeaker = false
    private var callTimer: CountDownTimer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_call)

        val contactName = intent.getStringExtra("contact_name") ?: "Контакт"

        findViewById<TextView>(R.id.tvCallName).text = contactName
        findViewById<TextView>(R.id.tvCallStatus).text = "Calling..."

        val tvTimer = findViewById<TextView>(R.id.tvCallTimer)
        // Простая имитация: таймер, показывающий секунды с момента начала звонка
        callTimer = object : CountDownTimer(Long.MAX_VALUE, 1000) {
            var seconds = 0
            override fun onTick(millisUntilFinished: Long) {
                seconds++
                val mm = seconds / 60
                val ss = seconds % 60
                tvTimer.text = String.format("%02d:%02d", mm, ss)
            }

            override fun onFinish() {}
        }
        callTimer?.start()

        val btnMute = findViewById<ImageButton>(R.id.btnMute)
        val btnSpeaker = findViewById<ImageButton>(R.id.btnSpeaker)
        val btnEnd = findViewById<ImageButton>(R.id.btnEndCall)

        btnMute.setOnClickListener {
            isMuted = !isMuted
            btnMute.alpha = if (isMuted) 0.5f else 1.0f
            findViewById<TextView>(R.id.tvCallStatus).text = if (isMuted) "Muted" else "Calling..."
        }

        btnSpeaker.setOnClickListener {
            isSpeaker = !isSpeaker
            btnSpeaker.alpha = if (isSpeaker) 0.5f else 1.0f
        }

        btnEnd.setOnClickListener {
            callTimer?.cancel()
            finish()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        callTimer?.cancel()
    }
}

