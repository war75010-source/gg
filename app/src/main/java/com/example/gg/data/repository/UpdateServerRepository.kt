package com.example.gg.data.repository

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UpdateServerRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        private const val TAG = "UpdateServerRepository"
        private const val PREFS_NAME = "gg_prefs"
        private const val KEY_SERVER_URL = "update_server_url"
        private const val DEFAULT_SERVER_URL = "http://localhost:3001/api/check-update"
    }

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * Валидирует URL сервера обновлений
     */
    fun validateServerUrl(url: String): ValidationResult {
        if (url.isBlank()) {
            return ValidationResult(false, "URL не может быть пустым")
        }

        return try {
            val urlObj = URL(url)
            val protocol = urlObj.protocol.lowercase()
            
            // Проверяем, что протокол HTTP или HTTPS
            if (protocol != "http" && protocol != "https") {
                return ValidationResult(false, "URL должен использовать протокол HTTP или HTTPS")
            }

            // Проверяем наличие хоста
            if (urlObj.host.isBlank()) {
                return ValidationResult(false, "URL должен содержать адрес сервера")
            }

            // Проверяем, что порт в допустимом диапазоне (если указан)
            val port = urlObj.port
            if (port != -1 && (port < 1 || port > 65535)) {
                return ValidationResult(false, "Порт должен быть в диапазоне 1-65535")
            }

            // Проверяем, что путь содержит /api/check-update
            val path = urlObj.path
            if (!path.contains("/api/check-update")) {
                return ValidationResult(false, "URL должен содержать путь /api/check-update")
            }

            ValidationResult(true, null)
        } catch (e: Exception) {
            Log.e(TAG, "URL validation error", e)
            ValidationResult(false, "Некорректный формат URL: ${e.message}")
        }
    }

    fun getServerUrl(): String {
        return prefs.getString(KEY_SERVER_URL, DEFAULT_SERVER_URL) ?: DEFAULT_SERVER_URL
    }

    fun saveServerUrl(url: String): ValidationResult {
        val validation = validateServerUrl(url)
        if (validation.isValid) {
            prefs.edit().putString(KEY_SERVER_URL, url).apply()
            Log.d(TAG, "Server URL saved: $url")
        }
        return validation
    }

    data class ValidationResult(
        val isValid: Boolean,
        val errorMessage: String?
    )
}

