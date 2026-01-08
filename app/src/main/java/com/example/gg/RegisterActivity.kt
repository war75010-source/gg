package com.example.gg

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.textfield.TextInputEditText

class RegisterActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register)

        val etName = findViewById<TextInputEditText>(R.id.etName)
        val btnContinue = findViewById<com.google.android.material.button.MaterialButton>(R.id.btnContinue)

        btnContinue.setOnClickListener {
            val name = etName.text?.toString()?.trim().orEmpty()

            // No validation required per spec; save name and open main screen
            val prefs = getSharedPreferences("gg_prefs", Context.MODE_PRIVATE)
            prefs.edit().putString("username", name).apply()

            // Start main activity
            val intent = Intent(this, MainActivity::class.java)
            startActivity(intent)
            finish()
        }
    }
}
