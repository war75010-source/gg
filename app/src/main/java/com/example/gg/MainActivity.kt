package com.example.gg

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class MainActivity : AppCompatActivity() {

    companion object {
        private const val PREFS = "gg_prefs"
        private const val KEY_USERNAME = "username"
        private const val REQ_REGISTER = 1001
    }

    // WebRTC-related fields removed temporarily

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Edge-to-edge UI
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        // Применяем padding для системных панелей
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(android.R.id.content)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        // Если нет сохранённого имени — откроем RegisterActivity
        val prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val savedName = prefs.getString(KEY_USERNAME, null)
        if (savedName.isNullOrEmpty()) {
            startActivityForResult(Intent(this, RegisterActivity::class.java), REQ_REGISTER)
            return
        }

        // Запрос разрешений на микрофон (если ещё не выданы)
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 1)
        }

        // WebRTC initialization disabled until dependency is configured
        Log.d("APP", "WebRTC disabled — set up dependency to enable audio calls")

        // Кнопки звонка — пока показывают заглушку
        findViewById<Button>(R.id.btnCall).setOnClickListener {
            Toast.makeText(this, "Audio calls are disabled until WebRTC is configured", Toast.LENGTH_SHORT).show()
        }
        findViewById<Button>(R.id.btnHang).setOnClickListener {
            Toast.makeText(this, "No active call", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_REGISTER && resultCode == Activity.RESULT_OK) {
            val name = data?.getStringExtra("username")
            if (!name.isNullOrEmpty()) {
                // Сохраняем имя
                getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_USERNAME, name).apply()
                Log.d("APP", "Username set: $name")
            }
        }
    }

    // Placeholder functions for WebRTC (removed) — kept for future implementation
}
