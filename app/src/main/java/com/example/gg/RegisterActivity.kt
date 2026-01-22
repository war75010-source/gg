package com.example.gg

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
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

            // Enforce numeric-only code with minimum length of 6
            val isNumeric = name.matches(Regex("^[0-9]{6,}"))
            if (!isNumeric) {
                Toast.makeText(this, "Номер должен содержать только цифры и быть не короче 6 символов", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // Save name and open main screen
            val prefs = getSharedPreferences("gg_prefs", Context.MODE_PRIVATE)
            prefs.edit().putString("username", name).apply()

            val intent = Intent(this, MainActivity::class.java)
            intent.putExtra("username", name)
            startActivity(intent)
            finish()
        }
    }
}
