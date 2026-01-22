package com.example.gg

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.util.Log
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.gg.data.repository.UpdateServerRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import okhttp3.*
import org.json.JSONObject
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UpdateManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val updateServerRepository: UpdateServerRepository
) {
    
    companion object {
        private const val TAG = "UpdateManager"
        private const val APK_DOWNLOAD_DIR = "updates"
    }
    
    private val httpClient = OkHttpClient()
    
    // Получаем URL из Repository
    private val serverUrl: String
        get() = updateServerRepository.getServerUrl()
    
    data class UpdateInfo(
        val versionCode: Int,
        val versionName: String,
        val downloadUrl: String,
        val description: String? = null,
        val forceUpdate: Boolean = false
    )
    
    /**
     * Проверяет наличие обновлений на сервере
     */
    fun checkForUpdates(callback: (UpdateInfo?) -> Unit) {
        val currentVersionCode = getCurrentVersionCode()
        val url = serverUrl
        
        // Валидация URL перед использованием
        val validation = updateServerRepository.validateServerUrl(url)
        if (!validation.isValid) {
            Log.e(TAG, "Invalid server URL: ${validation.errorMessage}")
            callback(null)
            return
        }
        
        val request = Request.Builder()
            .url("$url?currentVersion=$currentVersionCode")
            .build()
        
        httpClient.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                Log.e(TAG, "Failed to check for updates", e)
                callback(null)
            }
            
            override fun onResponse(call: Call, response: Response) {
                if (!response.isSuccessful) {
                    callback(null)
                    return
                }
                
                try {
                    val json = response.body?.string() ?: return
                    val updateInfo = parseUpdateInfo(json)
                    
                    if (updateInfo != null && updateInfo.versionCode > currentVersionCode) {
                        callback(updateInfo)
                    } else {
                        callback(null)
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error parsing update info", e)
                    callback(null)
                }
            }
        })
    }
    
    /**
     * Загружает APK файл
     */
    fun downloadUpdate(updateInfo: UpdateInfo, onProgress: (Int) -> Unit, onComplete: (File?) -> Unit) {
        val downloadDir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), APK_DOWNLOAD_DIR)
        if (!downloadDir.exists()) {
            downloadDir.mkdirs()
        }
        
        val apkFile = File(downloadDir, "app_update_${updateInfo.versionCode}.apk")
        
        val request = Request.Builder()
            .url(updateInfo.downloadUrl)
            .build()
        
        httpClient.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                Log.e(TAG, "Failed to download update", e)
                onComplete(null)
            }
            
            override fun onResponse(call: Call, response: Response) {
                if (!response.isSuccessful) {
                    onComplete(null)
                    return
                }
                
                try {
                    val body = response.body ?: return
                    val totalBytes = body.contentLength()
                    var downloadedBytes = 0L
                    
                    apkFile.outputStream().use { output ->
                        body.byteStream().use { input ->
                            val buffer = ByteArray(8192)
                            var bytesRead: Int
                            
                            while (input.read(buffer).also { bytesRead = it } != -1) {
                                output.write(buffer, 0, bytesRead)
                                downloadedBytes += bytesRead
                                
                                if (totalBytes > 0) {
                                    val progress = ((downloadedBytes * 100) / totalBytes).toInt()
                                    onProgress(progress)
                                }
                            }
                        }
                    }
                    
                    onComplete(apkFile)
                } catch (e: Exception) {
                    Log.e(TAG, "Error downloading update", e)
                    onComplete(null)
                }
            }
        })
    }
    
    /**
     * Устанавливает APK файл
     */
    fun installApk(apkFile: File) {
        try {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
                
                val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        apkFile
                    )
                } else {
                    Uri.fromFile(apkFile)
                }
                
                setDataAndType(uri, "application/vnd.android.package-archive")
            }
            
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Error installing APK", e)
            Toast.makeText(context, "Ошибка установки обновления", Toast.LENGTH_SHORT).show()
        }
    }
    
    private fun getCurrentVersionCode(): Int {
        return try {
            context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode.toInt()
        } catch (e: Exception) {
            Log.e(TAG, "Error getting version code", e)
            0
        }
    }
    
    private fun parseUpdateInfo(json: String): UpdateInfo? {
        return try {
            val jsonObject = JSONObject(json)
            UpdateInfo(
                versionCode = jsonObject.getInt("versionCode"),
                versionName = jsonObject.getString("versionName"),
                downloadUrl = jsonObject.getString("downloadUrl"),
                description = jsonObject.optString("description", null),
                forceUpdate = jsonObject.optBoolean("forceUpdate", false)
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing update info", e)
            null
        }
    }
}

