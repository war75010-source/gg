package com.example.gg.ui.main

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.gg.data.repository.ContactsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    private val contactsRepository: ContactsRepository
) : ViewModel() {

    private val _contacts = MutableLiveData<List<String>>()
    val contacts: LiveData<List<String>> = _contacts

    private val _filteredContacts = MutableLiveData<List<String>>()
    val filteredContacts: LiveData<List<String>> = _filteredContacts

    private val _isEmpty = MutableLiveData<Boolean>()
    val isEmpty: LiveData<Boolean> = _isEmpty

    private val _addContactResult = MutableLiveData<AddContactResult>()
    val addContactResult: LiveData<AddContactResult> = _addContactResult

    private val _deleteContactResult = MutableLiveData<DeleteContactResult>()
    val deleteContactResult: LiveData<DeleteContactResult> = _deleteContactResult

    init {
        loadContacts()
        contactsRepository.ensureFakeContactExists()
    }

    fun loadContacts() {
        viewModelScope.launch {
            val contactsList = contactsRepository.getAllContacts()
            _contacts.value = contactsList
            _filteredContacts.value = contactsList
            _isEmpty.value = contactsList.isEmpty()
        }
    }

    fun filterContacts(query: String) {
        val allContacts = _contacts.value ?: emptyList()
        val filtered = if (query.isBlank()) {
            allContacts
        } else {
            val q = query.trim().lowercase()
            allContacts.filter { it.lowercase().contains(q) }
        }
        _filteredContacts.value = filtered
        _isEmpty.value = filtered.isEmpty()
    }

    fun addContact(contactNumber: String) {
        viewModelScope.launch {
            // Валидация: только цифры
            if (!contactNumber.matches(Regex("^[0-9]+$"))) {
                _addContactResult.value = AddContactResult.Error("Номер должен содержать только цифры")
                return@launch
            }

            if (contactNumber.length < 6) {
                _addContactResult.value = AddContactResult.Error("Номер должен содержать минимум 6 цифр")
                return@launch
            }

            if (contactsRepository.contactExists(contactNumber)) {
                _addContactResult.value = AddContactResult.Error("Контакт уже существует")
                return@launch
            }

            val success = contactsRepository.addContact(contactNumber)
            if (success) {
                loadContacts()
                _addContactResult.value = AddContactResult.Success("Контакт добавлен")
            } else {
                _addContactResult.value = AddContactResult.Error("Ошибка при добавлении контакта")
            }
        }
    }

    fun deleteContact(contactNumber: String) {
        viewModelScope.launch {
            val success = contactsRepository.removeContact(contactNumber)
            if (success) {
                loadContacts()
                _deleteContactResult.value = DeleteContactResult.Success("Контакт удален")
            } else {
                _deleteContactResult.value = DeleteContactResult.Error("Ошибка при удалении контакта")
            }
        }
    }

    fun clearAddContactResult() {
        _addContactResult.value = null
    }

    fun clearDeleteContactResult() {
        _deleteContactResult.value = null
    }

    sealed class AddContactResult {
        data class Success(val message: String) : AddContactResult()
        data class Error(val message: String) : AddContactResult()
    }

    sealed class DeleteContactResult {
        data class Success(val message: String) : DeleteContactResult()
        data class Error(val message: String) : DeleteContactResult()
    }
}

