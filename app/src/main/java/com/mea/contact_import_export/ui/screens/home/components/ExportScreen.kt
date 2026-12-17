package com.mea.contact_import_export.ui.screens.home.components

import androidx.compose.material3.HorizontalDivider
import com.mea.contact_import_export.ui.theme.AppColors

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mea.contact_import_export.R
import com.mea.contact_import_export.data.contacts.FileFormat
import com.mea.contact_import_export.data.model.Contact
import com.mea.contact_import_export.ui.components.PrimaryButton
import com.mea.contact_import_export.ui.screens.home.ExportContactGroup

@Composable
fun ExportScreen(
    modifier: Modifier = Modifier,
    showBackButton: Boolean = false,
    onBack: () -> Unit = {},
    defaultExportContactGroup: ExportContactGroup = ExportContactGroup.All,
    allContacts: List<Contact> = emptyList(),
    selectedContacts: List<Contact> = emptyList(),
    onExportRequest: (contacts: List<Contact>, format: FileFormat, toDevice: Boolean) -> Unit = { _, _, _ -> }
) {
    var selectedFormat by rememberSaveable { mutableStateOf("vcf") }
    var hasPhoneNumberOnly by rememberSaveable { mutableStateOf(false) }
    var selectedContactGroup by rememberSaveable(defaultExportContactGroup) {
        mutableStateOf(defaultExportContactGroup)
    }

    fun filtered(contacts: List<Contact>) =
        if (hasPhoneNumberOnly) contacts.filter { it.phones.isNotEmpty() } else contacts
    val allFiltered = filtered(allContacts)
    val selectedFiltered = filtered(selectedContacts)
    val allContactsCount = allFiltered.size
    val selectedContactsCount = selectedFiltered.size

    LaunchedEffect(selectedContactsCount) {
        if (selectedContactsCount == 0 && selectedContactGroup == ExportContactGroup.Selected) {
            selectedContactGroup = ExportContactGroup.All
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = AppColors.themed(0xFFF3F5F8, 0xFF0E1319),
        topBar = {
            ScreenTopBar(
                title = stringResource(id = R.string.export_contacts_header),
                showBackButton = showBackButton,
                onBack = onBack
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item {
                SectionBlock(title = stringResource(id = R.string.export_format_title)) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SelectableOptionRow(
                            iconRes = R.drawable.ic_export_format_vcf,
                            iconBackground = AppColors.themed(0xFFE4EEFF, 0xFF1F3350),
                            title = stringResource(id = R.string.export_to_vcf),
                            subtitle = stringResource(id = R.string.standard_contact_format),
                            isSelected = selectedFormat == "vcf",
                            badge = null,
                            onClick = { selectedFormat = "vcf" }
                        )
                        SelectableOptionRow(
                            iconRes = R.drawable.ic_export_format_csv,
                            iconBackground = AppColors.themed(0xFFFFEFC8, 0xFF3D3320),
                            title = stringResource(id = R.string.export_to_csv),
                            subtitle = stringResource(id = R.string.spreadsheet_compatible),
                            isSelected = selectedFormat == "csv",
                            badge = "PRO",
                            onClick = { selectedFormat = "csv" }
                        )
                    }
                }
            }

            item {
                val canExport = when (selectedContactGroup) {
                    ExportContactGroup.All -> allContactsCount > 0
                    ExportContactGroup.Selected -> selectedContactsCount > 0
                }
                fun request(toDevice: Boolean) = onExportRequest(
                    if (selectedContactGroup == ExportContactGroup.All) allFiltered else selectedFiltered,
                    if (selectedFormat == "csv") FileFormat.Csv else FileFormat.Vcf,
                    toDevice
                )
                Column {
                    PrimaryButton(
                        text = stringResource(id = R.string.export_contacts_button),
                        onClick = { request(false) },
                        enabled = canExport,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { request(true) },
                        enabled = canExport,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                        border = BorderStroke(1.5.dp, AppColors.themed(0xFFAED3FF, 0xFF3B6AA8))
                    ) {
                        Text(text = stringResource(id = R.string.save_to_device), fontWeight = FontWeight.Bold)
                    }
                }
            }

            item { SectionHeading(title = stringResource(id = R.string.advanced_filters)) }
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = AppColors.surface)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = stringResource(id = R.string.contact_group),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(AppColors.themed(0xFFF1F5F9, 0xFF252C37))
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            GroupSegment(
                                modifier = Modifier.weight(1f),
                                title = stringResource(id = R.string.all_contacts_count_dynamic, allContactsCount),
                                selected = selectedContactGroup == ExportContactGroup.All,
                                onClick = { selectedContactGroup = ExportContactGroup.All }
                            )
                            GroupSegment(
                                modifier = Modifier.weight(1f),
                                title = stringResource(id = R.string.selected_contacts_count_dynamic, selectedContactsCount),
                                selected = selectedContactGroup == ExportContactGroup.Selected,
                                enabled = selectedContactsCount > 0,
                                onClick = { selectedContactGroup = ExportContactGroup.Selected }
                            )
                        }
                    }
                    HorizontalDivider(color = AppColors.themed(0xFFE8EDF4, 0xFF2A323E))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(id = R.string.has_phone_number),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = stringResource(id = R.string.only_contacts_with_digits),
                                style = MaterialTheme.typography.bodySmall,
                                color = AppColors.themed(0xFF7A8593, 0xFF9AA5B5)
                            )
                        }
                        Switch(
                            checked = hasPhoneNumberOnly,
                            onCheckedChange = { hasPhoneNumberOnly = it }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupSegment(
    title: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = when {
                selected -> Color.White
                enabled -> AppColors.themed(0xFF556172, 0xFFB4BDCA)
                else -> AppColors.themed(0xFF97A3B6, 0xFF6B7686)
            }
        )
    }
}
