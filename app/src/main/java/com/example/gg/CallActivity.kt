package com.example.gg

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.media.audiofx.Equalizer
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.CountDownTimer
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import com.google.gson.reflect.TypeToken
import okhttp3.*
import okio.ByteString
import org.webrtc.*
import java.util.*
import java.util.concurrent.TimeUnit
import kotlin.collections.ArrayList
import kotlin.collections.HashMap

private const val TAG = "CallActivity"

class CallActivity : AppCompatActivity() {

    private var isMuted = false
    private var isSpeaker = false
    private var isBluetooth = false
    private var isEqualizerEnabled = false
    private var callTimer: CountDownTimer? = null
    private var equalizer: Equalizer? = null
    private var audioManager: AudioManager? = null
    private var bluetoothAdapter: BluetoothAdapter? = null
    private var bluetoothHeadset: BluetoothHeadset? = null
    private val prefs: SharedPreferences by lazy {
        getSharedPreferences("gg_prefs", Context.MODE_PRIVATE)
    }
    
    // Audio output modes
    private enum class AudioOutputMode {
        EARPIECE, SPEAKER, BLUETOOTH
    }
    private var currentAudioMode = AudioOutputMode.EARPIECE

    // WebRTC
    private var eglBase: EglBase? = null
    private var peerConnectionFactory: PeerConnectionFactory? = null
    private var localAudioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null
    private var peerConnection: PeerConnection? = null

    // Signaling
    private var webSocket: WebSocket? = null
    private val gson = Gson()
    private var localId: String = ""
    private var remoteId: String? = null

    // OkHttp client
    private val httpClient = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    private val mainHandler = Handler(Looper.getMainLooper())

    // Call state
    private var isIncoming = false
    private var callAttempts = 0
    private val maxCallAttempts = 3
    private var callTimeoutMs = 15000L // 15s for auto timeout

    // ICE buffering
    private val pendingIceCandidates = ArrayList<IceCandidate>()
    private var remoteDescriptionSet = false

    // WebSocket reconnect/backoff
    private var reconnectAttempts = 0
    private val maxReconnectAttempts = 5

    private lateinit var incomingActions: LinearLayout
    private lateinit var activeControls: LinearLayout

    private val requestPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                startCallReady()
            } else {
                findViewById<TextView>(R.id.tvCallStatus).text = "Microphone permission required"
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_call)

        localId = getSharedPreferences("gg_prefs", Context.MODE_PRIVATE).getString("username", "") ?: ""
        
        // Check if this is from IncomingCallActivity
        val action = intent.getStringExtra("action")
        if (action == "accept") {
            remoteId = intent.getStringExtra("caller_id") ?: intent.getStringExtra("contact_name")
            isIncoming = true
        } else if (action == "reject") {
            // Reject call and finish
            val callerId = intent.getStringExtra("caller_id") ?: ""
            if (callerId.isNotEmpty()) {
                // Need to connect signaling first to send reject
                connectSignaling()
                mainHandler.postDelayed({
                    sendSignalingMessage(mapOf("type" to "reject", "to" to callerId))
                    finish()
                }, 500)
            } else {
                finish()
            }
            return
        } else {
            remoteId = intent.getStringExtra("contact_name")
        }

        incomingActions = findViewById(R.id.incomingActions)
        activeControls = findViewById(R.id.activeControls)

        findViewById<TextView>(R.id.tvCallName).text = remoteId ?: "Контакт"
        findViewById<TextView>(R.id.tvCallStatus).text = "Initializing..."
        
        // For outgoing calls, show active controls immediately
        if (action != "accept" && !isIncoming) {
            incomingActions.visibility = View.GONE
            activeControls.visibility = View.VISIBLE
        } else {
            incomingActions.visibility = View.GONE
            activeControls.visibility = View.GONE
        }

        val tvTimer = findViewById<TextView>(R.id.tvCallTimer)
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
        val btnBluetooth = findViewById<ImageButton>(R.id.btnBluetooth)
        val btnSpeaker = findViewById<ImageButton>(R.id.btnSpeaker)
        val btnEnd = findViewById<ImageButton>(R.id.btnEndCall)
        val btnAccept = findViewById<ImageButton>(R.id.btnAccept)
        val btnReject = findViewById<ImageButton>(R.id.btnReject)
        val switchEqualizer = findViewById<com.google.android.material.switchmaterial.SwitchMaterial>(R.id.switchEqualizer)
        
        // Initialize AudioManager
        audioManager = getSystemService(AUDIO_SERVICE) as AudioManager
        
        // Initialize Bluetooth
        initBluetooth()
        
        // Загружаем сохраненное состояние эквалайзера
        isEqualizerEnabled = prefs.getBoolean("equalizer_enabled", false)
        switchEqualizer.isChecked = isEqualizerEnabled

        // Microphone toggle
        btnMute.setOnClickListener {
            isMuted = !isMuted
            btnMute.alpha = if (isMuted) 0.5f else 1.0f
            findViewById<TextView>(R.id.tvCallStatus).text = if (isMuted) getString(R.string.mic_muted) else getString(R.string.mic_unmuted)
            localAudioTrack?.setEnabled(!isMuted)
        }

        // Bluetooth toggle
        btnBluetooth.setOnClickListener {
            toggleBluetooth()
        }

        // Speaker toggle
        btnSpeaker.setOnClickListener {
            toggleSpeaker()
        }

        switchEqualizer.setOnCheckedChangeListener { _, isChecked ->
            isEqualizerEnabled = isChecked
            prefs.edit().putBoolean("equalizer_enabled", isChecked).apply()
            if (isChecked) {
                enableEqualizer()
            } else {
                disableEqualizer()
            }
        }

        btnEnd.setOnClickListener {
            callTimer?.cancel()
            hangup()
            finish()
        }

        btnAccept.setOnClickListener {
            // Accept incoming call
            incomingActions.visibility = View.GONE
            activeControls.visibility = View.VISIBLE
            isIncoming = false
            sendSignalingMessage(mapOf("type" to "accept", "to" to (remoteId ?: "")))
            // Now create peer connection and proceed
            peerConnection = createPeerConnection()
        }

        btnReject.setOnClickListener {
            // Reject incoming call
            sendSignalingMessage(mapOf("type" to "reject", "to" to (remoteId ?: "")))
            finish()
        }

        // Update button states initially
        updateBluetoothButtonState()
        updateAudioRouting()
        
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            startCallReady()
        } else {
            requestPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun startCallReady() {
        findViewById<TextView>(R.id.tvCallStatus).text = "Ready"
        callTimer?.start()

        val audioManager = getSystemService(AUDIO_SERVICE) as AudioManager
        audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
        audioManager.isSpeakerphoneOn = isSpeaker

        initPeerConnectionFactory()
        initLocalAudio()
        connectSignaling()

        // Check action from intent
        val action = intent.getStringExtra("action")
        
        // If remoteId provided and not incoming, we are the caller: start call flow (send 'call')
        if (!remoteId.isNullOrEmpty() && !isIncoming && action != "accept") {
            isIncoming = false
            // Ensure active controls are visible for outgoing calls
            incomingActions.visibility = View.GONE
            activeControls.visibility = View.VISIBLE
            startOutgoingCall()
        } else if (isIncoming && action == "accept") {
            // Accept incoming call
            incomingActions.visibility = View.GONE
            activeControls.visibility = View.VISIBLE
            sendSignalingMessage(mapOf("type" to "accept", "to" to (remoteId ?: "")))
            peerConnection = createPeerConnection()
        } else {
            isIncoming = false
            // For regular outgoing calls, show controls
            if (action != "accept" && !remoteId.isNullOrEmpty()) {
                incomingActions.visibility = View.GONE
                activeControls.visibility = View.VISIBLE
            } else {
                activeControls.visibility = View.GONE
            }
        }
    }

    private fun initPeerConnectionFactory() {
        try {
            eglBase = EglBase.create()
            val initOptions = PeerConnectionFactory.InitializationOptions.builder(this)
                .setEnableInternalTracer(true)
                .createInitializationOptions()
            PeerConnectionFactory.initialize(initOptions)

            val encoderFactory = DefaultVideoEncoderFactory(eglBase!!.eglBaseContext, true, true)
            val decoderFactory = DefaultVideoDecoderFactory(eglBase!!.eglBaseContext)

            val options = PeerConnectionFactory.Options()
            peerConnectionFactory = PeerConnectionFactory.builder()
                .setOptions(options)
                .setVideoEncoderFactory(encoderFactory)
                .setVideoDecoderFactory(decoderFactory)
                .createPeerConnectionFactory()
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to init PeerConnectionFactory", t)
        }
    }

    private fun initLocalAudio() {
        try {
            val audioConstraints = MediaConstraints()
            localAudioSource = peerConnectionFactory?.createAudioSource(audioConstraints)
            localAudioTrack = peerConnectionFactory?.createAudioTrack("ARDAMSa0", localAudioSource)
            localAudioTrack?.setEnabled(true)
            
            // Инициализируем эквалайзер если он включен
            if (isEqualizerEnabled) {
                enableEqualizer()
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to create local audio", t)
        }
    }
    
    private fun enableEqualizer() {
        try {
            // Use 0 for global audio output (applies to all audio)
            // For WebRTC calls, this will affect the call audio
            val audioSessionId = 0
            
            equalizer?.release()
            equalizer = Equalizer(0, audioSessionId)
            equalizer?.enabled = true
            
            // Применяем настройки эквалайзера из SharedPreferences
            applyEqualizerSettings()
            
            Log.d(TAG, "Equalizer enabled")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to enable equalizer", e)
        }
    }
    
    private fun disableEqualizer() {
        try {
            equalizer?.enabled = false
            equalizer?.release()
            equalizer = null
            Log.d(TAG, "Equalizer disabled")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to disable equalizer", e)
        }
    }
    
    private fun applyEqualizerSettings() {
        try {
            val equalizer = this.equalizer ?: return
            val bandCount = equalizer.numberOfBands
            
            // Загружаем настройки из SharedPreferences
            for (i in 0 until minOf(bandCount, 12)) {
                val value = prefs.getInt("equalizer_band_$i", 0)
                // Преобразуем значение из dB (-12..+12) в миллибелы для Equalizer API
                // Equalizer API использует миллибелы (100 = 1 dB)
                val level = (value * 100).toShort()
                equalizer.setBandLevel(i.toShort(), level)
            }
            
            Log.d(TAG, "Equalizer settings applied")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to apply equalizer settings", e)
        }
    }

    private fun createPeerConnection(): PeerConnection? {
        val iceServers = listOf<PeerConnection.IceServer>(
            PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer()
        )

        val rtcConfig = PeerConnection.RTCConfiguration(iceServers)
        rtcConfig.sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN

        val observer = object : PeerConnection.Observer {
            override fun onSignalingChange(newState: PeerConnection.SignalingState) {}
            override fun onIceConnectionChange(newState: PeerConnection.IceConnectionState) {}
            override fun onIceConnectionReceivingChange(receiving: Boolean) {}
            override fun onIceGatheringChange(newState: PeerConnection.IceGatheringState) {}
            override fun onIceCandidate(candidate: IceCandidate) {
                // send ICE candidate to remote
                if (remoteDescriptionSet) {
                    sendSignalingMessage(mapOf("type" to "ice", "to" to (remoteId ?: ""), "candidate" to candidate.sdp, "sdpMid" to candidate.sdpMid, "sdpMLineIndex" to candidate.sdpMLineIndex))
                } else {
                    pendingIceCandidates.add(candidate)
                }
            }

            override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>) {}
            override fun onAddStream(stream: MediaStream) {}
            override fun onRemoveStream(stream: MediaStream) {}
            override fun onDataChannel(dc: DataChannel) {}
            override fun onRenegotiationNeeded() {}
            override fun onAddTrack(receiver: RtpReceiver, streams: Array<out MediaStream>) {}
        }

        val pc = peerConnectionFactory?.createPeerConnection(rtcConfig, observer)
        // add audio track
        val stream = peerConnectionFactory?.createLocalMediaStream("ARDAMS")
        stream?.addTrack(localAudioTrack)
        pc?.addStream(stream)
        return pc
    }

    private fun startOutgoingCall() {
        // UI
        findViewById<TextView>(R.id.tvCallStatus).text = "Calling..."
        activeControls.visibility = View.GONE
        incomingActions.visibility = View.GONE

        callAttempts = 0
        attemptCall()
    }

    private fun attemptCall() {
        if (callAttempts >= maxCallAttempts) {
            findViewById<TextView>(R.id.tvCallStatus).text = "No answer"
            return
        }
        callAttempts++
        // send call request
        sendSignalingMessage(mapOf("type" to "call", "to" to (remoteId ?: "")))
        findViewById<TextView>(R.id.tvCallStatus).text = "Calling... (attempt $callAttempts)"

        // set timeout to check for answer
        mainHandler.postDelayed({
            // if not accepted yet, retry
            if (activeControls.visibility != View.VISIBLE) {
                if (callAttempts < maxCallAttempts) {
                    attemptCall()
                } else {
                    findViewById<TextView>(R.id.tvCallStatus).text = "No answer"
                }
            }
        }, callTimeoutMs)
    }

    private fun connectSignaling() {
        val signalingUrl = "ws://localhost:3000" // change to ws://<host>:3000 when testing on devices
        val request = Request.Builder().url(signalingUrl).build()
        webSocket = httpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                Log.d(TAG, "WebSocket open")
                reconnectAttempts = 0
                // join with local id
                sendSignalingMessage(mapOf("type" to "join", "id" to localId))
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                Log.d(TAG, "WS msg: $text")
                handleSignalingMessage(text)
            }

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {}
            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                Log.d(TAG, "WS closed: $code $reason")
                scheduleReconnect()
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Log.e(TAG, "WS failure", t)
                scheduleReconnect()
            }
        })
    }

    private fun scheduleReconnect() {
        reconnectAttempts++
        if (reconnectAttempts > maxReconnectAttempts) return
        val delay = (1000L * reconnectAttempts)
        mainHandler.postDelayed({
            connectSignaling()
        }, delay)
    }

    private fun handleSignalingMessage(text: String) {
        val type = object : TypeToken<Map<String, Any>>() {}.type
        val map: Map<String, Any> = gson.fromJson(text, type)
        when (map["type"]) {
            "joined" -> runOnUiThread { findViewById<TextView>(R.id.tvCallStatus).text = "Joined signaling" }

            "call" -> {
                // Incoming call request
                val from = map["from"] as? String
                if (from != null) {
                    remoteId = from
                    isIncoming = true
                    runOnUiThread {
                        // Open IncomingCallActivity with slider
                        val intent = Intent(this@CallActivity, IncomingCallActivity::class.java).apply {
                            putExtra("caller_name", remoteId)
                            putExtra("caller_id", remoteId)
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        }
                        startActivity(intent)
                    }
                }
            }

            "accept" -> {
                // remote accepted our call -> proceed to create offer
                runOnUiThread {
                    findViewById<TextView>(R.id.tvCallStatus).text = "Accepted"
                    activeControls.visibility = View.VISIBLE
                    incomingActions.visibility = View.GONE
                }
                peerConnection = createPeerConnection()
                createOffer()
            }

            "reject" -> {
                runOnUiThread {
                    findViewById<TextView>(R.id.tvCallStatus).text = "Rejected"
                }
            }

            "offer" -> {
                remoteId = (map["from"] as? String) ?: remoteId
                val sdp = map["sdp"] as? String ?: return
                runOnUiThread {
                    findViewById<TextView>(R.id.tvCallStatus).text = "Offer received"
                    incomingActions.visibility = View.GONE
                    activeControls.visibility = View.VISIBLE
                }
                peerConnection = createPeerConnection()
                val desc = SessionDescription(SessionDescription.Type.OFFER, sdp)
                peerConnection?.setRemoteDescription(object : SdpObserver {
                    override fun onSetSuccess() {
                        remoteDescriptionSet = true
                        // drain pending ICE
                        drainPendingIce()
                        createAnswer()
                    }

                    override fun onSetFailure(p0: String?) {}
                    override fun onCreateSuccess(p0: SessionDescription?) {}
                    override fun onCreateFailure(p0: String?) {}
                }, desc)
            }

            "answer" -> {
                val sdp = map["sdp"] as? String ?: return
                val desc = SessionDescription(SessionDescription.Type.ANSWER, sdp)
                peerConnection?.setRemoteDescription(object : SdpObserver {
                    override fun onSetSuccess() {
                        remoteDescriptionSet = true
                        drainPendingIce()
                        runOnUiThread { findViewById<TextView>(R.id.tvCallStatus).text = "Call connected" }
                    }

                    override fun onSetFailure(p0: String?) {}
                    override fun onCreateSuccess(p0: SessionDescription?) {}
                    override fun onCreateFailure(p0: String?) {}
                }, desc)
            }

            "ice" -> {
                val candidate = map["candidate"] as? String ?: return
                val sdpMid = map["sdpMid"] as? String
                val sdpMLineIndex = (map["sdpMLineIndex"] as? Double)?.toInt() ?: 0
                val ic = IceCandidate(sdpMid, sdpMLineIndex, candidate)
                if (remoteDescriptionSet) {
                    peerConnection?.addIceCandidate(ic)
                } else {
                    pendingIceCandidates.add(ic)
                }
            }

            "error" -> {
                val msg = map["message"] as? String
                Log.w(TAG, "Signaling error: $msg")
            }
        }
    }

    private fun drainPendingIce() {
        for (c in pendingIceCandidates) {
            try { peerConnection?.addIceCandidate(c) } catch (t: Throwable) {}
        }
        pendingIceCandidates.clear()
    }

    private fun createOffer() {
        val pc = peerConnection ?: createPeerConnection().also { peerConnection = it }
        val constraints = MediaConstraints()
        constraints.mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
        pc?.createOffer(object : SdpObserver {
            override fun onCreateSuccess(desc: SessionDescription) {
                pc.setLocalDescription(object : SdpObserver {
                    override fun onSetSuccess() {
                        // send offer via signaling
                        sendSignalingMessage(mapOf("type" to "offer", "to" to (remoteId ?: ""), "sdp" to desc.description))
                    }

                    override fun onSetFailure(p0: String?) {}
                    override fun onCreateSuccess(p0: SessionDescription?) {}
                    override fun onCreateFailure(p0: String?) {}
                }, desc)
            }

            override fun onSetSuccess() {}
            override fun onCreateFailure(error: String) {
                Log.e(TAG, "Offer create failed: $error")
            }

            override fun onSetFailure(p0: String?) {}
        }, constraints)
    }

    private fun createAnswer() {
        val pc = peerConnection ?: createPeerConnection().also { peerConnection = it }
        val constraints = MediaConstraints()
        pc?.createAnswer(object : SdpObserver {
            override fun onCreateSuccess(desc: SessionDescription) {
                pc.setLocalDescription(object : SdpObserver {
                    override fun onSetSuccess() {
                        sendSignalingMessage(mapOf("type" to "answer", "to" to (remoteId ?: ""), "sdp" to desc.description))
                    }

                    override fun onSetFailure(p0: String?) {}
                    override fun onCreateSuccess(p0: SessionDescription?) {}
                    override fun onCreateFailure(p0: String?) {}
                }, desc)
            }

            override fun onSetSuccess() {}
            override fun onCreateFailure(error: String) {
                Log.e(TAG, "Answer create failed: $error")
            }

            override fun onSetFailure(p0: String?) {}
        }, constraints)
    }

    private fun sendSignalingMessage(map: Map<String, Any>) {
        val json = gson.toJson(map)
        try {
            webSocket?.send(json)
        } catch (t: Throwable) {
            Log.w(TAG, "WS send failed, scheduling reconnect: ${t.message}")
            scheduleReconnect()
        }
    }

    private fun hangup() {
        try {
            webSocket?.close(1000, "bye")
        } catch (t: Throwable) {}
        try {
            peerConnection?.close()
            localAudioTrack?.setEnabled(false)
            localAudioSource?.dispose()
            peerConnectionFactory?.dispose()
        } catch (t: Throwable) {}
    }

    override fun onDestroy() {
        super.onDestroy()
        disableEqualizer()
        releaseBluetooth()
        callTimer?.cancel()
        hangup()
    }
    
    private fun initBluetooth() {
        try {
            bluetoothAdapter = BluetoothAdapter.getDefaultAdapter()
            if (bluetoothAdapter != null) {
                val profileListener = object : BluetoothProfile.ServiceListener {
                    override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                        if (profile == BluetoothProfile.HEADSET) {
                            bluetoothHeadset = proxy as BluetoothHeadset
                            updateBluetoothButtonState()
                        }
                    }
                    override fun onServiceDisconnected(profile: Int) {
                        if (profile == BluetoothProfile.HEADSET) {
                            bluetoothHeadset = null
                        }
                    }
                }
                bluetoothAdapter?.getProfileProxy(this, profileListener, BluetoothProfile.HEADSET)
            }
            
            // Register receiver for Bluetooth connection changes
            val filter = IntentFilter().apply {
                addAction(BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED)
                addAction(AudioManager.ACTION_SCO_AUDIO_STATE_UPDATED)
            }
            registerReceiver(bluetoothReceiver, filter)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize Bluetooth", e)
        }
    }
    
    private fun releaseBluetooth() {
        try {
            unregisterReceiver(bluetoothReceiver)
            bluetoothAdapter?.closeProfileProxy(BluetoothProfile.HEADSET, bluetoothHeadset)
        } catch (e: Exception) {
            Log.e(TAG, "Error releasing Bluetooth", e)
        }
    }
    
    private val bluetoothReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED -> {
                    updateBluetoothButtonState()
                }
                AudioManager.ACTION_SCO_AUDIO_STATE_UPDATED -> {
                    val state = intent.getIntExtra(AudioManager.EXTRA_SCO_AUDIO_STATE, -1)
                    if (state == AudioManager.SCO_AUDIO_STATE_CONNECTED) {
                        isBluetooth = true
                        updateBluetoothButtonState()
                    } else if (state == AudioManager.SCO_AUDIO_STATE_DISCONNECTED) {
                        isBluetooth = false
                        updateBluetoothButtonState()
                    }
                }
            }
        }
    }
    
    private fun toggleBluetooth() {
        if (isBluetooth) {
            // Disconnect Bluetooth
            audioManager?.stopBluetoothSco()
            audioManager?.setBluetoothScoOn(false)
            isBluetooth = false
            currentAudioMode = AudioOutputMode.EARPIECE
            updateAudioRouting()
        } else {
            // Connect Bluetooth
            if (bluetoothHeadset != null && bluetoothHeadset?.connectedDevices?.isNotEmpty() == true) {
                audioManager?.startBluetoothSco()
                audioManager?.setBluetoothScoOn(true)
                isBluetooth = true
                currentAudioMode = AudioOutputMode.BLUETOOTH
                isSpeaker = false
                updateAudioRouting()
            }
        }
        updateBluetoothButtonState()
    }
    
    private fun toggleSpeaker() {
        if (isSpeaker) {
            // Turn off speaker
            isSpeaker = false
            currentAudioMode = AudioOutputMode.EARPIECE
        } else {
            // Turn on speaker
            isSpeaker = true
            currentAudioMode = AudioOutputMode.SPEAKER
            if (isBluetooth) {
                audioManager?.stopBluetoothSco()
                audioManager?.setBluetoothScoOn(false)
                isBluetooth = false
            }
        }
        updateAudioRouting()
        updateBluetoothButtonState()
    }
    
    private fun updateAudioRouting() {
        audioManager?.let { am ->
            when (currentAudioMode) {
                AudioOutputMode.SPEAKER -> {
                    am.isSpeakerphoneOn = true
                    am.mode = AudioManager.MODE_IN_COMMUNICATION
                }
                AudioOutputMode.BLUETOOTH -> {
                    am.isSpeakerphoneOn = false
                    am.mode = AudioManager.MODE_IN_COMMUNICATION
                    if (isBluetooth) {
                        am.setBluetoothScoOn(true)
                    }
                }
                AudioOutputMode.EARPIECE -> {
                    am.isSpeakerphoneOn = false
                    am.mode = AudioManager.MODE_IN_COMMUNICATION
                    am.setBluetoothScoOn(false)
                }
            }
        }
        
        // Update button states
        findViewById<ImageButton>(R.id.btnSpeaker).alpha = if (isSpeaker) 1.0f else 0.5f
    }
    
    private fun updateBluetoothButtonState() {
        val btnBluetooth = findViewById<ImageButton>(R.id.btnBluetooth)
        val isConnected = bluetoothHeadset?.connectedDevices?.isNotEmpty() == true
        
        if (isBluetooth && isConnected) {
            btnBluetooth.alpha = 1.0f
            btnBluetooth.isEnabled = true
        } else if (isConnected) {
            btnBluetooth.alpha = 0.5f
            btnBluetooth.isEnabled = true
        } else {
            btnBluetooth.alpha = 0.3f
            btnBluetooth.isEnabled = false
        }
    }
}

// Simple message models (if needed for typed parsing)
data class SignalingMessage(
    @SerializedName("type") val type: String,
    @SerializedName("id") val id: String? = null,
    @SerializedName("from") val from: String? = null,
    @SerializedName("to") val to: String? = null,
    @SerializedName("sdp") val sdp: String? = null,
    @SerializedName("candidate") val candidate: String? = null,
    @SerializedName("sdpMid") val sdpMid: String? = null,
    @SerializedName("sdpMLineIndex") val sdpMLineIndex: Int? = null
)
