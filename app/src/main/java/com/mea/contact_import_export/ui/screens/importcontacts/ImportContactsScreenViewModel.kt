package com.mea.contact_import_export.ui.screens.importcontacts

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mea.contact_import_export.data.contacts.ContactFiles
import com.mea.contact_import_export.data.contacts.ContactsRepository
import com.mea.contact_import_export.data.format.PhoneNumbers
import com.mea.contact_import_export.data.model.Contact
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ImportContactsUIState(
    val isWorking: Boolean = false,
    val preview: List<Contact> = emptyList(),
    val selectedIds: Set<String> = emptySet(),
    val countryCode: String = ""
) {
    val selected: List<Contact> get() = preview.filter { it.id in selectedIds }
}

@HiltViewModel
class ImportContactsScreenViewModel @Inject constructor(
    private val repository: ContactsRepository,
    private val files: ContactFiles
) : ViewModel() {

    private val _uiState = MutableStateFlow(ImportContactsUIState())
    val uiState: StateFlow<ImportContactsUIState> = _uiState.asStateFlow()

    /** Parses the file into a preview. [onResult] receives the count, or null on failure. */
    fun readFile(uri: Uri, onResult: (Int?) -> Unit) {
        if (_uiState.value.isWorking) return
        _uiState.update { it.copy(isWorking = true) }
        viewModelScope.launch {
            val contacts = runCatching { files.read(uri) }.getOrNull()
            _uiState.value = ImportContactsUIState(
                preview = contacts.orEmpty(),
                selectedIds = contacts.orEmpty().mapTo(HashSet()) { it.id }
            )
            onResult(contacts?.size)
        }
    }

    fun toggle(contact: Contact) {
        _uiState.update {
            val ids = it.selectedIds
            it.copy(selectedIds = if (contact.id in ids) ids - contact.id else ids + contact.id)
        }
    }

    fun setAllSelected(selected: Boolean) {
        _uiState.update { state ->
            state.copy(
                selectedIds = if (selected) state.preview.mapTo(HashSet()) { it.id } else emptySet()
            )
        }
    }

    fun setCountryCode(value: String) {
        _uiState.update { state ->
            state.copy(countryCode = value.filter { it.isDigit() || it == '+' }.take(5))
        }
    }

    fun saveSelected(onResult: (saved: Int, total: Int) -> Unit) {
        val countryCode = _uiState.value.countryCode
        val selected = _uiState.value.selected.map { PhoneNumbers.clean(it, countryCode) }
        if (selected.isEmpty() || _uiState.value.isWorking) return
        _uiState.update { it.copy(isWorking = true) }
        viewModelScope.launch {
            val saved = repository.insertContacts(selected)
            _uiState.value = ImportContactsUIState()
            onResult(saved, selected.size)
        }
    }
}
