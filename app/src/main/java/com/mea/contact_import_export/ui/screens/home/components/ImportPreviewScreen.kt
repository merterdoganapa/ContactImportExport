package com.mea.contact_import_export.ui.screens.home.components

import com.mea.contact_import_export.ui.theme.AppColors

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mea.contact_import_export.R
import com.mea.contact_import_export.data.model.Contact
import com.mea.contact_import_export.ui.components.PrimaryButton
import com.mea.contact_import_export.ui.screens.importcontacts.ImportContactsUIState

@Composable
fun ImportPreviewScreen(
    state: ImportContactsUIState,
    onBack: () -> Unit,
    onToggle: (Contact) -> Unit,
    onSelectAll: (Boolean) -> Unit,
    onCountryCodeChange: (String) -> Unit,
    onSave: () -> Unit
) {
    val selectedCount = state.selectedIds.size
    val allSelected = selectedCount == state.preview.size

    Scaffold(
        containerColor = AppColors.themed(0xFFF3F5F8, 0xFF0E1319),
        topBar = {
            ScreenTopBar(
                title = stringResource(R.string.import_preview_title),
                showBackButton = true,
                onBack = onBack
            )
        },
        bottomBar = {
            PrimaryButton(
                text = stringResource(R.string.save_to_phone_count, selectedCount),
                onClick = onSave,
                enabled = selectedCount > 0 && !state.isWorking,
                modifier = Modifier.padding(16.dp)
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            if (state.isWorking) LinearProgressIndicator(Modifier.fillMaxWidth())
            OutlinedTextField(
                value = state.countryCode,
                onValueChange = onCountryCodeChange,
                label = { Text(stringResource(R.string.country_code_label)) },
                supportingText = { Text(stringResource(R.string.country_code_hint)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            )
            TextButton(
                onClick = { onSelectAll(!allSelected) },
                enabled = state.preview.isNotEmpty(),
                modifier = Modifier
                    .align(Alignment.End)
                    .padding(horizontal = 12.dp)
            ) {
                Text(stringResource(if (allSelected) R.string.deselect_all else R.string.select_all))
            }
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(state.preview, key = { it.id }) { contact ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggle(contact) },
                        colors = CardDefaults.cardColors(containerColor = AppColors.surface)
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = contact.id in state.selectedIds,
                                onCheckedChange = { onToggle(contact) }
                            )
                            Column {
                                Text(contact.name, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = (contact.phones + contact.emails).joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppColors.themed(0xFF7A8593, 0xFF9AA5B5)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
