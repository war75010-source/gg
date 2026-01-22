package com.example.gg.data.repository

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ContactsRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        private const val TAG = "ContactsRepository"
        private const val PREFS_NAME = "gg_encrypted_prefs"
        private const val KEY_CONTACTS = "contacts"
        private const val FAKE_CONTACT = "777222"
    }

    private val gson = Gson()
    private val prefs: SharedPreferences by lazy {
        try {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()

            EncryptedSharedPreferences.create(
                context,
                PREFS_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to create encrypted preferences, falling back to regular", e)
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        }
    }

    fun getAllContacts(): List<String> {
        return try {
            val contactsJson = prefs.getString(KEY_CONTACTS, null)
            if (contactsJson != null) {
                val type = object : TypeToken<List<String>>() {}.type
                gson.fromJson<List<String>>(contactsJson, type) ?: emptyList()
            } else {
                emptyList()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error loading contacts", e)
            emptyList()
        }
    }

    fun saveContacts(contacts: List<String>) {
        try {
            val contactsJson = gson.toJson(contacts)
            prefs.edit().putString(KEY_CONTACTS, contactsJson).apply()
            Log.d(TAG, "Contacts saved: ${contacts.size}")
        } catch (e: Exception) {
            Log.e(TAG, "Error saving contacts", e)
        }
    }

    fun addContact(contact: String): Boolean {
        val contacts = getAllContacts().toMutableList()
        return if (!contacts.contains(contact)) {
            contacts.add(contact)
            saveContacts(contacts)
            true
        } else {
            false
        }
    }

    fun removeContact(contact: String): Boolean {
        val contacts = getAllContacts().toMutableList()
        return if (contacts.remove(contact)) {
            saveContacts(contacts)
            true
        } else {
            false
        }
    }

    fun ensureFakeContactExists() {
        val contacts = getAllContacts().toMutableList()
        if (!contacts.contains(FAKE_CONTACT)) {
            contacts.add(FAKE_CONTACT)
            saveContacts(contacts)
        }
    }

    fun contactExists(contact: String): Boolean {
        return getAllContacts().contains(contact)
    }
}

