package com.mea.contact_import_export.data.backup

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.mea.contact_import_export.data.contacts.ContactFiles
import com.mea.contact_import_export.data.contacts.ContactsRepository
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Writes a backup of all contacts once a week. */
class AutoBackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val granted = ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.READ_CONTACTS) ==
                PackageManager.PERMISSION_GRANTED
        if (!granted) return Result.success()
        return runCatching {
            val contacts = ContactsRepository(applicationContext).loadContacts()
            if (contacts.isNotEmpty()) ContactFiles(applicationContext).backup(contacts)
        }.fold({ Result.success() }, { Result.retry() })
    }
}

object AutoBackup {
    private const val WORK_NAME = "auto_backup"

    fun isEnabled(context: Context): Flow<Boolean> =
        WorkManager.getInstance(context).getWorkInfosForUniqueWorkFlow(WORK_NAME).map { infos ->
            infos.any { it.state != WorkInfo.State.CANCELLED }
        }

    fun setEnabled(context: Context, enabled: Boolean) {
        val workManager = WorkManager.getInstance(context)
        if (enabled) {
            workManager.enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<AutoBackupWorker>(7, TimeUnit.DAYS).build()
            )
        } else {
            workManager.cancelUniqueWork(WORK_NAME)
        }
    }
}
