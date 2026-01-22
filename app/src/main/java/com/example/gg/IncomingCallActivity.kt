package com.example.gg

import android.content.Intent
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.ImageView
import android.widget.RelativeLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class IncomingCallActivity : AppCompatActivity() {

    private lateinit var sliderTrack: RelativeLayout
    private lateinit var sliderThumb: View
    private lateinit var sliderIcon: ImageView
    private lateinit var tvCallName: TextView
    private lateinit var tvCallStatus: TextView
    private lateinit var tvAccept: TextView
    private lateinit var tvReject: TextView

    private var initialX = 0f
    private var thumbInitialX = 0f
    private var isDragging = false
    private val sliderWidth by lazy { sliderTrack.width }
    private val thumbWidth = 80f // dp converted to pixels
    private val threshold = 0.7f // 70% of track width to trigger action

    private var callerName: String = ""
    private var callerId: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.incoming_call_slider)

        // Enable edge-to-edge
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(android.R.id.content)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        // Get caller info from intent
        callerName = intent.getStringExtra("caller_name") ?: "Неизвестный"
        callerId = intent.getStringExtra("caller_id") ?: ""

        // Initialize views
        sliderTrack = findViewById(R.id.sliderTrack)
        sliderThumb = findViewById(R.id.sliderThumb)
        sliderIcon = findViewById(R.id.sliderIcon)
        tvCallName = findViewById(R.id.tvCallName)
        tvCallStatus = findViewById(R.id.tvCallStatus)
        tvAccept = findViewById(R.id.tvAccept)
        tvReject = findViewById(R.id.tvReject)

        tvCallName.text = callerName
        tvCallStatus.text = getString(R.string.incoming_call)

        // Setup slider
        setupSlider()

        // Post to ensure views are measured
        sliderTrack.post {
            resetSliderPosition()
        }
    }

    private fun setupSlider() {
        sliderThumb.setOnTouchListener { view, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    isDragging = true
                    initialX = event.rawX
                    thumbInitialX = view.x
                    view.parent.requestDisallowInterceptTouchEvent(true)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (isDragging) {
                        val deltaX = event.rawX - initialX
                        val newX = thumbInitialX + deltaX
                        val trackWidth = sliderTrack.width.toFloat()
                        val thumbWidth = sliderThumb.width.toFloat()
                        val minX = 0f
                        val maxX = trackWidth - thumbWidth

                        // Constrain thumb position
                        val constrainedX = newX.coerceIn(minX, maxX)
                        view.x = constrainedX

                        // Update icon position
                        sliderIcon.x = constrainedX + (thumbWidth - sliderIcon.width) / 2

                        // Update text opacity based on position
                        val progress = constrainedX / maxX
                        if (progress > 0.5f) {
                            // Moving right (accept)
                            val acceptAlpha = ((progress - 0.5f) * 2).coerceIn(0f, 1f)
                            tvAccept.alpha = 0.7f + (acceptAlpha * 0.3f)
                            tvReject.alpha = 0.7f - (acceptAlpha * 0.3f)
                            sliderThumb.backgroundTintList = android.content.res.ColorStateList.valueOf(
                                android.graphics.Color.parseColor("#4CAF50") // Green
                            )
                        } else {
                            // Moving left (reject)
                            val rejectAlpha = ((0.5f - progress) * 2).coerceIn(0f, 1f)
                            tvReject.alpha = 0.7f + (rejectAlpha * 0.3f)
                            tvAccept.alpha = 0.7f - (rejectAlpha * 0.3f)
                            sliderThumb.backgroundTintList = android.content.res.ColorStateList.valueOf(
                                android.graphics.Color.parseColor("#F44336") // Red
                            )
                        }

                        true
                    } else {
                        false
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    isDragging = false
                    view.parent.requestDisallowInterceptTouchEvent(false)

                    val trackWidth = sliderTrack.width.toFloat()
                    val thumbWidth = sliderThumb.width.toFloat()
                    val maxX = trackWidth - thumbWidth
                    val currentX = view.x
                    val progress = currentX / maxX

                    if (progress > threshold) {
                        // Accept call
                        acceptCall()
                    } else if (progress < (1 - threshold)) {
                        // Reject call
                        rejectCall()
                    } else {
                        // Reset to center
                        resetSliderPosition()
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun resetSliderPosition() {
        val trackWidth = sliderTrack.width.toFloat()
        val thumbWidth = sliderThumb.width.toFloat()
        val centerX = (trackWidth - thumbWidth) / 2

        sliderThumb.animate()
            .x(centerX)
            .setDuration(200)
            .setInterpolator(DecelerateInterpolator())
            .start()

        sliderIcon.animate()
            .x(centerX + (thumbWidth - sliderIcon.width) / 2)
            .setDuration(200)
            .setInterpolator(DecelerateInterpolator())
            .start()

        tvAccept.alpha = 0.7f
        tvReject.alpha = 0.7f
        sliderThumb.backgroundTintList = android.content.res.ColorStateList.valueOf(
            android.graphics.Color.parseColor("#FFFFFF") // White
        )
    }

    private fun acceptCall() {
        // Animate thumb to right
        val trackWidth = sliderTrack.width.toFloat()
        val thumbWidth = sliderThumb.width.toFloat()
        val targetX = trackWidth - thumbWidth

        sliderThumb.animate()
            .x(targetX)
            .setDuration(150)
            .setInterpolator(DecelerateInterpolator())
            .withEndAction {
                // Start CallActivity with accept intent
                val intent = Intent(this, CallActivity::class.java).apply {
                    putExtra("contact_name", callerName)
                    putExtra("caller_id", callerId)
                    putExtra("is_incoming", true)
                    putExtra("action", "accept")
                }
                startActivity(intent)
                finish()
            }
            .start()
    }

    private fun rejectCall() {
        // Animate thumb to left
        sliderThumb.animate()
            .x(0f)
            .setDuration(150)
            .setInterpolator(DecelerateInterpolator())
            .withEndAction {
                // Send reject signal and finish
                val intent = Intent(this, CallActivity::class.java).apply {
                    putExtra("contact_name", callerName)
                    putExtra("caller_id", callerId)
                    putExtra("is_incoming", true)
                    putExtra("action", "reject")
                }
                startActivity(intent)
                finish()
            }
            .start()
    }

    override fun onBackPressed() {
        // Reject call on back press
        rejectCall()
    }
}

