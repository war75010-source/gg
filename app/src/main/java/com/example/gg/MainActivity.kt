package com.example.gg

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SearchView
import androidx.appcompat.widget.Toolbar
import androidx.core.app.ActivityCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

class MainActivity : AppCompatActivity() {

    companion object {
        private const val PREFS = "gg_prefs"
        private const val KEY_USERNAME = "username"
        private const val REQ_REGISTER = 1001
    }

    private lateinit var adapter: SimpleContactsAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        // toolbar
        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)

        // header
        val headerName = findViewById<TextView>(R.id.nav_header_name)

        // Применяем padding для системных панелей
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(android.R.id.content)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        val prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val savedName = prefs.getString(KEY_USERNAME, null)
        if (savedName.isNullOrEmpty()) {
            startActivityForResult(Intent(this, RegisterActivity::class.java), REQ_REGISTER)
            return
        }
        headerName.text = savedName

        // RecyclerView
        val rv = findViewById<RecyclerView>(R.id.rvContacts)
        rv.layoutManager = LinearLayoutManager(this)

        // mock contacts — replace with real source later
        val allContacts = mutableListOf("Alice", "Bob", "Charlie", "David", "Eve")
        adapter = SimpleContactsAdapter(allContacts) { contactName ->
            // Start call activity when contact is clicked
            val intent = Intent(this, CallActivity::class.java)
            intent.putExtra("contact_name", contactName)
            startActivity(intent)
        }
        rv.adapter = adapter

        // SearchView
        val search = findViewById<SearchView>(R.id.searchView)
        search.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean {
                return false
            }

            override fun onQueryTextChange(newText: String?): Boolean {
                adapter.filter(newText ?: "")
                return true
            }
        })

        // Permissions
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 1)
        }

        // placeholder buttons (если есть) — безопасно игнорировать
        // Avoid direct reference to R.id.btnCall in case that id doesn't exist in layouts
        val btnCallId = resources.getIdentifier("btnCall", "id", packageName)
        if (btnCallId != 0) {
            findViewById<Button?>(btnCallId)?.setOnClickListener {
                Toast.makeText(this, "Audio calls are disabled until WebRTC is configured", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_REGISTER && resultCode == Activity.RESULT_OK) {
            val name = data?.getStringExtra("username")
            if (!name.isNullOrEmpty()) {
                getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_USERNAME, name).apply()
                findViewById<TextView>(R.id.nav_header_name).text = name
            }
        }
    }

    // Простая адаптация для отображения списка и фильтрации
    class SimpleContactsAdapter(private val source: List<String>, private val click: (String) -> Unit) : RecyclerView.Adapter<SimpleContactsAdapter.VH>() {
        private val items = source.toMutableList()

        override fun onCreateViewHolder(parent: android.view.ViewGroup, viewType: Int): VH {
            val tv = android.widget.TextView(parent.context)
            tv.setPadding(20, 24, 20, 24)
            tv.textSize = 16f
            tv.setTextColor(parent.context.resources.getColor(android.R.color.black))
            return VH(tv)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            holder.tv.text = items[position]
            holder.tv.setOnClickListener { click(items[position]) }
        }

        override fun getItemCount(): Int = items.size

        fun filter(query: String) {
            val q = query.trim().lowercase()
            items.clear()
            if (q.isEmpty()) {
                items.addAll(source)
            } else {
                for (s in source) if (s.lowercase().contains(q)) items.add(s)
            }
            notifyDataSetChanged()
        }

        class VH(val tv: android.widget.TextView) : RecyclerView.ViewHolder(tv)
    }
}
