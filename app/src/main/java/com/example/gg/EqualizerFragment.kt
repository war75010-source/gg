package com.example.gg

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment

class EqualizerFragment : Fragment() {

    companion object {
        private const val PREFS = "gg_prefs"
        private const val KEY_EQUALIZER_PREFIX = "equalizer_band_"
        private const val DEFAULT_VALUE = 0 // Центральное положение (0 dB)
        private const val MIN_VALUE = -12
        private const val MAX_VALUE = 12
        private const val BAND_COUNT = 12
        
        // Частоты для 12-полосного эквалайзера (в Hz)
        private val BAND_FREQUENCIES = arrayOf(
            "31", "62", "125", "250", "500", "1k",
            "2k", "4k", "8k", "16k", "20k", "24k"
        )
    }

    private lateinit var prefs: SharedPreferences
    private val seekBars = mutableListOf<SeekBar>()
    private val bandLabels = mutableListOf<TextView>()
    private val valueLabels = mutableListOf<TextView>()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_equalizer, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        prefs = requireContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)

        val container = view.findViewById<LinearLayout>(R.id.equalizerContainer)
        setupEqualizerBands(container)

        // Reset button
        view.findViewById<com.google.android.material.button.MaterialButton>(R.id.btnReset)
            .setOnClickListener {
                resetEqualizer()
            }
    }

    private fun setupEqualizerBands(container: LinearLayout) {
        val screenWidth = resources.displayMetrics.widthPixels
        val screenHeight = resources.displayMetrics.heightPixels
        val bandWidth = (screenWidth - 32) / BAND_COUNT // 32dp padding
        val seekBarHeight = (screenHeight * 0.25f).toInt() // 1/4 экрана

        for (i in 0 until BAND_COUNT) {
            val bandLayout = createBandLayout(i, bandWidth, seekBarHeight)
            container.addView(bandLayout)
        }

        // Загружаем сохраненные значения
        loadEqualizerValues()
    }

    private fun createBandLayout(bandIndex: Int, width: Int, seekBarHeight: Int): LinearLayout {
        val context = requireContext()
        val bandLayout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                width,
                LinearLayout.LayoutParams.MATCH_PARENT
            ).apply {
                setMargins(4, 0, 4, 0)
            }
        }

        // Frequency label (top)
        val freqLabel = TextView(context).apply {
            text = BAND_FREQUENCIES[bandIndex]
            textSize = 11f
            setTextColor(ContextCompat.getColor(context, android.R.color.black))
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(0, 0, 0, 4)
            }
        }
        bandLabels.add(freqLabel)
        bandLayout.addView(freqLabel)

        // Value label (shows current dB value)
        val valueLabel = TextView(context).apply {
            text = "0 dB"
            textSize = 9f
            setTextColor(ContextCompat.getColor(context, android.R.color.darker_gray))
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(0, 0, 0, 4)
            }
        }
        valueLabels.add(valueLabel)
        bandLayout.addView(valueLabel)

        // SeekBar container (for vertical layout)
        val seekBarContainer = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                seekBarHeight
            ).apply {
                gravity = Gravity.CENTER
            }
        }

        // SeekBar (horizontal, rotated 270 degrees to be vertical)
        val seekBar = SeekBar(context).apply {
            max = MAX_VALUE - MIN_VALUE
            progress = max / 2 // Центральное положение
            
            // Поворачиваем SeekBar на 270 градусов для вертикального отображения (вверх-вниз)
            // Размеры: ширина SeekBar = высота контейнера, высота SeekBar = ширина контейнера
            layoutParams = FrameLayout.LayoutParams(
                seekBarHeight, // Ширина SeekBar (после поворота станет высотой)
                width - 16 // Высота SeekBar (после поворота станет шириной)
            ).apply {
                gravity = Gravity.CENTER
            }
            
            // Поворачиваем после установки layoutParams
            post {
                rotation = 270f
                pivotX = seekBarHeight / 2f
                pivotY = (width - 16) / 2f
            }
            
            // Увеличиваем размер thumb для удобства
            thumbOffset = 0
            
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (fromUser) {
                        val value = progress + MIN_VALUE
                        saveBandValue(bandIndex, value)
                        val sign = if (value >= 0) "+" else ""
                        valueLabel.text = "$sign$value dB"
                    }
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }
        seekBars.add(seekBar)
        seekBarContainer.addView(seekBar)
        bandLayout.addView(seekBarContainer)

        return bandLayout
    }

    private fun updateBandLabel(bandIndex: Int, value: Int) {
        // Обновляем значение в соответствующем TextView
        // Значение обновляется в listener SeekBar
    }

    private fun saveBandValue(bandIndex: Int, value: Int) {
        prefs.edit().putInt("$KEY_EQUALIZER_PREFIX$bandIndex", value).apply()
    }

    private fun loadEqualizerValues() {
        for (i in 0 until BAND_COUNT) {
            val savedValue = prefs.getInt("$KEY_EQUALIZER_PREFIX$i", DEFAULT_VALUE)
            val progress = savedValue - MIN_VALUE
            seekBars[i].progress = progress
            val sign = if (savedValue >= 0) "+" else ""
            valueLabels[i].text = "$sign$savedValue dB"
        }
    }

    private fun resetEqualizer() {
        for (i in 0 until BAND_COUNT) {
            val progress = DEFAULT_VALUE - MIN_VALUE
            seekBars[i].progress = progress
            saveBandValue(i, DEFAULT_VALUE)
            valueLabels[i].text = "0 dB"
        }
    }

    /**
     * Получить значения всех полос эквалайзера
     */
    fun getEqualizerValues(): IntArray {
        return IntArray(BAND_COUNT) { i ->
            prefs.getInt("$KEY_EQUALIZER_PREFIX$i", DEFAULT_VALUE)
        }
    }

    /**
     * Получить частоты полос
     */
    fun getBandFrequencies(): Array<String> {
        return BAND_FREQUENCIES
    }
}

