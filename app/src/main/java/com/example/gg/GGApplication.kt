package com.example.gg

import android.app.Application
import com.example.gg.data.repository.UpdateServerRepository
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class GGApplication : Application() {
    
    // Для обратной совместимости с UpdateManager
    @Inject
    lateinit var updateServerRepository: UpdateServerRepository
}

