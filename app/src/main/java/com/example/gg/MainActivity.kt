package com.example.gg

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.DialogFragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.gg.ui.main.MainViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    companion object {
        private const val PREFS = "gg_prefs"
        private const val KEY_USERNAME = "username"
    }

    private val viewModel: MainViewModel by viewModels()
    private lateinit var adapter: SimpleContactsAdapter
    private lateinit var tvEmptyContacts: TextView
    private lateinit var searchAdapter: ArrayAdapter<String>
    private lateinit var updateManager: UpdateManager
    private var updateDialog: UpdateDialog? = null
    
    private val registerActivityLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val name = result.data?.getStringExtra("username")
            if (!name.isNullOrEmpty()) {
                getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_USERNAME, name).apply()
                findViewById<TextView>(R.id.nav_header_name).text = name
            }
        }
    }
    
    private fun updateEmptyState(tvEmpty: TextView, itemCount: Int) {
        tvEmpty.visibility = if (itemCount == 0) android.view.View.VISIBLE else android.view.View.GONE
    }
    
    private fun updateSearchSuggestions(query: String, contacts: List<String>) {
        val filtered = if (query.isEmpty()) {
            contacts
        } else {
            val q = query.trim().lowercase()
            contacts.filter { it.lowercase().contains(q) }
        }
        
        searchAdapter.clear()
        if (filtered.isEmpty() && query.isNotEmpty()) {
            searchAdapter.add(getString(R.string.no_results_found))
        } else {
            searchAdapter.addAll(filtered)
        }
        searchAdapter.notifyDataSetChanged()
    }
    
    private fun observeViewModel() {
        // Observe contacts
        viewModel.filteredContacts.observe(this) { contacts ->
            adapter.source = contacts
            adapter.filter("")
            updateEmptyState(tvEmptyContacts, contacts.size)
        }
        
        // Observe all contacts for search suggestions
        viewModel.contacts.observe(this) { contacts ->
            val search = findViewById<AutoCompleteTextView>(R.id.searchView)
            val query = search.text?.toString() ?: ""
            updateSearchSuggestions(query, contacts)
        }
        
        // Observe empty state
        viewModel.isEmpty.observe(this) { isEmpty ->
            updateEmptyState(tvEmptyContacts, if (isEmpty) 0 else adapter.itemCount)
        }
        
        // Observe add contact result
        viewModel.addContactResult.observe(this) { result ->
            result?.let {
                when (it) {
                    is MainViewModel.AddContactResult.Success -> {
                        Toast.makeText(this, it.message, Toast.LENGTH_SHORT).show()
                        viewModel.clearAddContactResult()
                    }
                    is MainViewModel.AddContactResult.Error -> {
                        Toast.makeText(this, it.message, Toast.LENGTH_SHORT).show()
                        viewModel.clearAddContactResult()
                    }
                }
            }
        }
        
        // Observe delete contact result
        viewModel.deleteContactResult.observe(this) { result ->
            result?.let {
                when (it) {
                    is MainViewModel.DeleteContactResult.Success -> {
                        Toast.makeText(this, it.message, Toast.LENGTH_SHORT).show()
                        viewModel.clearDeleteContactResult()
                    }
                    is MainViewModel.DeleteContactResult.Error -> {
                        Toast.makeText(this, it.message, Toast.LENGTH_SHORT).show()
                        viewModel.clearDeleteContactResult()
                    }
                }
            }
        }
    }
    
    private fun checkForUpdates() {
        updateManager.checkForUpdates { updateInfo ->
            if (updateInfo != null) {
                runOnUiThread {
                    showUpdateDialog(updateInfo)
                }
            }
        }
    }
    
    private fun showUpdateDialog(updateInfo: UpdateManager.UpdateInfo) {
        updateDialog = UpdateDialog(updateInfo,
            onUpdateClick = {
                downloadAndInstallUpdate(updateInfo)
            },
            onCancelClick = {
                // Пользователь отменил обновление
            }
        )
        updateDialog?.show(supportFragmentManager, "UpdateDialog")
    }
    
    private fun downloadAndInstallUpdate(updateInfo: UpdateManager.UpdateInfo) {
        updateManager.downloadUpdate(
            updateInfo,
            onProgress = { progress ->
                runOnUiThread {
                    updateDialog?.updateProgress(progress)
                }
            },
            onComplete = { apkFile ->
                runOnUiThread {
                    if (apkFile != null) {
                        updateDialog?.dismiss()
                        updateManager.installApk(apkFile)
                    } else {
                        Toast.makeText(this, "Ошибка загрузки обновления", Toast.LENGTH_SHORT).show()
                        updateDialog?.showProgress(false)
                    }
                }
            }
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        // toolbar
        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)

        // header
        val headerName = findViewById<TextView>(R.id.nav_header_name)
        
        // Settings button
        findViewById<android.view.View>(R.id.settingsIconContainer).setOnClickListener {
            val intent = Intent(this, SettingsActivity::class.java)
            startActivity(intent)
        }

        // Применяем padding для системных панелей
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(android.R.id.content)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        val prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val savedName = prefs.getString(KEY_USERNAME, null)
        if (savedName.isNullOrEmpty()) {
            registerActivityLauncher.launch(Intent(this, RegisterActivity::class.java))
            return
        }
        headerName.text = savedName

        // RecyclerView
        val rv = findViewById<RecyclerView>(R.id.rvContacts)
        rv.layoutManager = LinearLayoutManager(this)

        // Empty state message
        tvEmptyContacts = findViewById<TextView>(R.id.tvEmptyContacts)
        
        // Initialize adapter with empty list
        adapter = SimpleContactsAdapter(emptyList(), { contactName ->
            // Start call activity when contact is clicked
            val intent = Intent(this, CallActivity::class.java)
            intent.putExtra("contact_name", contactName)
            startActivity(intent)
        }) {
            // Callback when item count changes
            updateEmptyState(tvEmptyContacts, adapter.itemCount)
        }
        rv.adapter = adapter
        
        // Observe ViewModel
        observeViewModel()

        // AutoCompleteTextView for search with dropdown
        val search = findViewById<AutoCompleteTextView>(R.id.searchView)
        searchAdapter = ArrayAdapter(this, R.layout.dropdown_item, mutableListOf<String>())
        search.setAdapter(searchAdapter)
        search.threshold = 1 // Show suggestions after 1 character
        
        // Set dropdown background programmatically using reflection
        try {
            val popup = search.javaClass.getDeclaredField("mPopup")
            popup.isAccessible = true
            val popupWindow = popup.get(search) as android.widget.ListPopupWindow
            popupWindow.setBackgroundDrawable(ContextCompat.getDrawable(this, R.drawable.dropdown_background))
        } catch (e: Exception) {
            // Fallback if reflection fails - background is already set in dropdown_item layout
        }
        
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val query = s?.toString() ?: ""
                viewModel.filterContacts(query)
            }
            
            override fun afterTextChanged(s: Editable?) {}
        })
        
        search.setOnItemClickListener { _, _, position, _ ->
            val selectedContact = searchAdapter.getItem(position)
            if (selectedContact != null && selectedContact != getString(R.string.no_results_found)) {
                val intent = Intent(this, CallActivity::class.java)
                intent.putExtra("contact_name", selectedContact)
                startActivity(intent)
            }
        }
        
        // Add contact button
        findViewById<android.widget.ImageButton>(R.id.btnAddContact).setOnClickListener {
            showAddContactDialog()
        }
        
        // Delete contact button
        findViewById<android.widget.ImageButton>(R.id.btnDeleteContact).setOnClickListener {
            showDeleteContactDialog()
        }

        // Permissions
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 1)
        }
        
        // Request install packages permission for Android 8.0+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (!packageManager.canRequestPackageInstalls()) {
                val intent = Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
                intent.data = android.net.Uri.parse("package:$packageName")
                startActivity(intent)
            }
        }
        
        // Initialize update manager and check for updates
        // UpdateManager теперь инжектится через Hilt, но для обратной совместимости создаем через Application
        updateManager = UpdateManager(this, (application as GGApplication).updateServerRepository)
        checkForUpdates()

        // placeholder buttons (если есть) — безопасно игнорировать
        // Avoid direct reference to R.id.btnCall in case that id doesn't exist in layouts
        val btnCallId = resources.getIdentifier("btnCall", "id", packageName)
        if (btnCallId != 0) {
            findViewById<Button?>(btnCallId)?.setOnClickListener {
                Toast.makeText(this, "Audio calls are disabled until WebRTC is configured", Toast.LENGTH_SHORT).show()
            }
        }
    }


    // Простая адаптация для отображения списка и фильтрации
    class SimpleContactsAdapter(
        var source: List<String>, 
        private val click: (String) -> Unit,
        private val onDataChanged: () -> Unit = {}
    ) : RecyclerView.Adapter<SimpleContactsAdapter.VH>() {
        private val items = source.toMutableList()

        override fun onCreateViewHolder(parent: android.view.ViewGroup, viewType: Int): VH {
            val tv = android.widget.TextView(parent.context)
            tv.setPadding(20, 24, 20, 24)
            tv.textSize = 16f
            tv.setTextColor(ContextCompat.getColor(parent.context, android.R.color.black))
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
            onDataChanged()
        }

        class VH(val tv: android.widget.TextView) : RecyclerView.ViewHolder(tv)
    }
    
    private fun showAddContactDialog() {
        val input = android.widget.EditText(this)
        input.hint = getString(R.string.contact_number_hint)
        input.inputType = android.text.InputType.TYPE_CLASS_NUMBER
        input.setFilters(arrayOf(android.text.InputFilter.LengthFilter(20)))
        
        val dialog = androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(getString(R.string.add_contact))
            .setView(input)
            .setPositiveButton(getString(R.string.add)) { _, _ ->
                val number = input.text.toString().trim()
                if (number.isNotEmpty()) {
                    viewModel.addContact(number)
                }
            }
            .setNegativeButton(getString(R.string.cancel), null)
            .create()
        
        dialog.show()
    }
    
    private fun showDeleteContactDialog() {
        val contacts = viewModel.contacts.value ?: emptyList()
        if (contacts.isEmpty()) {
            Toast.makeText(this, "Нет контактов для удаления", Toast.LENGTH_SHORT).show()
            return
        }
        
        val items = contacts.toTypedArray()
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(getString(R.string.delete_contact))
            .setItems(items) { _, which ->
                val contactToDelete = items[which]
                androidx.appcompat.app.AlertDialog.Builder(this)
                    .setMessage("${getString(R.string.confirm_delete)} $contactToDelete?")
                    .setPositiveButton(getString(R.string.delete)) { _, _ ->
                        viewModel.deleteContact(contactToDelete)
                    }
                    .setNegativeButton(getString(R.string.cancel), null)
                    .show()
            }
            .setNegativeButton(getString(R.string.cancel), null)
            .show()
    }
}
