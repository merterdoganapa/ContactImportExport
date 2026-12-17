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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mea.contact_import_export.R
import com.mea.contact_import_export.data.contacts.Backup
import com.mea.contact_import_export.ui.components.PrimaryButton
import java.text.DateFormat
import java.util.Date

@Composable
fun BackupsScreen(
    backups: List<Backup>,
    autoBackupEnabled: Boolean,
    onAutoBackupChange: (Boolean) -> Unit,
    onBackupNow: () -> Unit,
    onRestore: (Backup) -> Unit,
    onBack: () -> Unit
) {
    val cardColors = CardDefaults.cardColors(containerColor = AppColors.surface)
    Scaffold(
        containerColor = AppColors.themed(0xFFF3F5F8, 0xFF0E1319),
        topBar = {
            ScreenTopBar(title = stringResource(R.string.backups_title), showBackButton = true, onBack = onBack)
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Card(modifier = Modifier.fillMaxWidth(), colors = cardColors) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.auto_backup_title), fontWeight = FontWeight.SemiBold)
                            Text(
                                stringResource(R.string.auto_backup_description),
                                style = MaterialTheme.typography.bodySmall,
                                color = AppColors.themed(0xFF7A8593, 0xFF9AA5B5)
                            )
                        }
                        Switch(checked = autoBackupEnabled, onCheckedChange = onAutoBackupChange)
                    }
                }
            }
            item { PrimaryButton(text = stringResource(R.string.backup_now), onClick = onBackupNow) }
            if (backups.isEmpty()) {
                item { Text(stringResource(R.string.backups_empty), modifier = Modifier.padding(8.dp)) }
            }
            items(backups, key = { it.timestampMillis }) { backup ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onRestore(backup) },
                    colors = cardColors
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                                .format(Date(backup.timestampMillis)),
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            stringResource(R.string.backup_contact_count, backup.contactCount),
                            style = MaterialTheme.typography.bodySmall,
                            color = AppColors.themed(0xFF7A8593, 0xFF9AA5B5)
                        )
                    }
                }
            }
        }
    }
}
