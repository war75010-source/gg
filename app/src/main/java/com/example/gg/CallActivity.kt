package com.example.gg

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.CountDownTimer
import android.widget.ImageButton
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.PeerConnectionFactory
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase

class CallActivity : AppCompatActivity() {

    private var isMuted = false
    private var isSpeaker = false
    private var callTimer: CountDownTimer? = null

    // Minimal WebRTC objects (audio-only). These will be null if the AAR isn't available.
    private var peerConnectionFactory: PeerConnectionFactory? = null
    private var audioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null

    private val requestPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                startCallReady()
            } else {
                // Permission denied — update UI accordingly
                findViewById<TextView>(R.id.tvCallStatus).text = "Microphone permission required"
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_call)

        val contactName = intent.getStringExtra("contact_name") ?: "Контакт"

        findViewById<TextView>(R.id.tvCallName).text = contactName
        findViewById<TextView>(R.id.tvCallStatus).text = "Initializing..."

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

        val btnMute = findViewById<ImageButton>(R.id.btnMute)
        val btnSpeaker = findViewById<ImageButton>(R.id.btnSpeaker)
        val btnEnd = findViewById<ImageButton>(R.id.btnEndCall)

        btnMute.setOnClickListener {
            isMuted = !isMuted
            btnMute.alpha = if (isMuted) 0.5f else 1.0f
            findViewById<TextView>(R.id.tvCallStatus).text = if (isMuted) "Muted" else "Calling..."
            // TODO: toggle actual audio track's enabled state when available
            localAudioTrack?.setEnabled(!isMuted)
        }

        btnSpeaker.setOnClickListener {
            isSpeaker = !isSpeaker
            btnSpeaker.alpha = if (isSpeaker) 0.5f else 1.0f
            val audioManager = getSystemService(AUDIO_SERVICE) as AudioManager
            audioManager.isSpeakerphoneOn = isSpeaker
        }

        btnEnd.setOnClickListener {
            callTimer?.cancel()
            finish()
        }

        // Request RECORD_AUDIO permission if needed
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            startCallReady()
        } else {
            requestPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun startCallReady() {
        findViewById<TextView>(R.id.tvCallStatus).text = "Calling..."
        callTimer?.start()

        // Setup audio mode for communication
        val audioManager = getSystemService(AUDIO_SERVICE) as AudioManager
        audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
        audioManager.isSpeakerphoneOn = isSpeaker

        // Initialize minimal WebRTC factory (audio-only). Catch any errors if AAR not present.
        try {
            // Initialize EGL for completeness (required by some WebRTC factories)
            val eglBase = EglBase.create()

            val options = PeerConnectionFactory.InitializationOptions.builder(this)
                .setEnableInternalTracer(true)
                .createInitializationOptions()
            PeerConnectionFactory.initialize(options)

            val encoderFactory = DefaultVideoEncoderFactory(eglBase.eglBaseContext, true, true)
            val decoderFactory = DefaultVideoDecoderFactory(eglBase.eglBaseContext)

            val factoryOptions = PeerConnectionFactory.Options()
            peerConnectionFactory = PeerConnectionFactory.builder()
                .setOptions(factoryOptions)
                .setVideoEncoderFactory(encoderFactory)
                .setVideoDecoderFactory(decoderFactory)
                .createPeerConnectionFactory()

            // Create audio source and track
            audioSource = peerConnectionFactory?.createAudioSource(org.webrtc.MediaConstraints())
            localAudioTrack = peerConnectionFactory?.createAudioTrack("ARDAMSa0", audioSource)
            localAudioTrack?.setEnabled(true)

            // TODO: create PeerConnection, add track and implement signaling
        } catch (t: Throwable) {
            // WebRTC library might be missing or incompatible — log and continue gracefully
            t.printStackTrace()
            findViewById<TextView>(R.id.tvCallStatus).text = "Audio initialized (no native)"
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        callTimer?.cancel()

        try {
            localAudioTrack?.setEnabled(false)
            audioSource?.dispose()
            peerConnectionFactory?.dispose()
        } catch (t: Throwable) {
            // ignore
        }
    }
}
