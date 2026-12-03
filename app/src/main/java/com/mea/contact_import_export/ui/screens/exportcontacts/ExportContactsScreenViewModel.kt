package com.mea.contact_import_export.ui.screens.exportcontacts

import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mea.contact_import_export.data.contacts.Backup
import com.mea.contact_import_export.data.contacts.ContactFiles
import com.mea.contact_import_export.data.contacts.ContactsRepository
import com.mea.contact_import_export.data.contacts.FileFormat
import com.mea.contact_import_export.data.model.Contact
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ExportContactsUIState(
    val isLoading: Boolean = false,
    val allContacts: List<Contact> = emptyList(),
    val selectedContacts: List<Contact> = emptyList(),
    val searchText: String = ""
)

@HiltViewModel
class ExportContactsScreenViewModel @Inject constructor(
    private val repository: ContactsRepository,
    private val files: ContactFiles
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExportContactsUIState())
    val uiState: StateFlow<ExportContactsUIState> = _uiState.asStateFlow()

    /** Reloads the device contacts. [onResult] receives the count, or null on failure. */
    fun loadContacts(onResult: (Int?) -> Unit = {}) {
        viewModelScope.launch { onResult(reload()) }
    }

    private suspend fun reload(): Int? {
        _uiState.update { it.copy(isLoading = true) }
        val contacts = runCatching { repository.loadContacts() }.getOrNull()
        _uiState.update { state ->
            if (contacts == null) {
                state.copy(isLoading = false)
            } else {
                val selectedIds = state.selectedContacts.mapTo(HashSet()) { it.id }
                state.copy(
                    isLoading = false,
                    allContacts = contacts,
                    selectedContacts = contacts.filter { it.id in selectedIds }
                )
            }
        }
        return contacts?.size
    }

    fun toggleSelection(contact: Contact) {
        _uiState.update { state ->
            val selected = state.selectedContacts
            state.copy(
                selectedContacts = if (selected.any { it.id == contact.id }) {
                    selected.filterNot { it.id == contact.id }
                } else {
                    selected + contact
                }
            )
        }
    }

    fun setSelection(contacts: List<Contact>) {
        _uiState.update { it.copy(selectedContacts = contacts) }
    }

    fun searchContacts(searchText: String) {
        _uiState.update { it.copy(searchText = searchText) }
    }

    /** Backs up and then deletes the selected contacts. */
    fun deleteSelected(onResult: (Int?) -> Unit) {
        val selected = _uiState.value.selectedContacts
        if (selected.isEmpty()) return
        viewModelScope.launch {
            val deleted = runCatching {
                files.backup(selected)
                repository.deleteContacts(selected.map { it.id })
            }.getOrNull()
            _uiState.update { it.copy(selectedContacts = emptyList()) }
            reload()
            onResult(deleted)
        }
    }

    fun linkContacts(groups: List<List<Contact>>, onResult: (Int?) -> Unit) {
        viewModelScope.launch {
            val linked = runCatching {
                files.backup(groups.flatten())
                repository.linkContacts(groups.map { group -> group.map { it.id } })
            }.getOrNull()
            _uiState.update { it.copy(selectedContacts = emptyList()) }
            reload()
            onResult(linked)
        }
    }

    fun save(uri: Uri, contacts: List<Contact>, format: FileFormat, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            onResult(runCatching { files.save(uri, contacts, format) }.isSuccess)
        }
    }

    private val _backups = MutableStateFlow<List<Backup>>(emptyList())
    val backups: StateFlow<List<Backup>> = _backups.asStateFlow()

    fun loadBackups() {
        viewModelScope.launch {
            _backups.value = runCatching { files.listBackups() }.getOrDefault(emptyList())
        }
    }

    fun backupAll(onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val result = runCatching {
                val contacts = repository.loadContacts()
                check(contacts.isNotEmpty())
                files.backup(contacts)
            }
            loadBackups()
            onResult(result.isSuccess)
        }
    }

    fun share(contacts: List<Contact>, format: FileFormat, onResult: (Intent?) -> Unit) {
        viewModelScope.launch {
            onResult(runCatching { files.createShareIntent(contacts, format) }.getOrNull())
        }
    }
}
