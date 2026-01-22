package com.example.gg.ui.update

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.gg.data.repository.UpdateServerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class UpdateViewModel @Inject constructor(
    private val updateServerRepository: UpdateServerRepository
) : ViewModel() {

    private val _serverUrl = MutableLiveData<String>()
    val serverUrl: LiveData<String> = _serverUrl

    private val _saveResult = MutableLiveData<SaveResult>()
    val saveResult: LiveData<SaveResult> = _saveResult

    init {
        loadServerUrl()
    }

    fun loadServerUrl() {
        _serverUrl.value = updateServerRepository.getServerUrl()
    }

    fun saveServerUrl(url: String) {
        viewModelScope.launch {
            val validation = updateServerRepository.saveServerUrl(url)
            if (validation.isValid) {
                _serverUrl.value = url
                _saveResult.value = SaveResult.Success("Настройки сохранены")
            } else {
                _saveResult.value = SaveResult.Error(validation.errorMessage ?: "Ошибка валидации")
            }
        }
    }

    fun validateServerUrl(url: String): UpdateServerRepository.ValidationResult {
        return updateServerRepository.validateServerUrl(url)
    }

    fun clearSaveResult() {
        _saveResult.value = null
    }

    sealed class SaveResult {
        data class Success(val message: String) : SaveResult()
        data class Error(val message: String) : SaveResult()
    }
}

