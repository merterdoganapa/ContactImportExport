package com.mea.contact_import_export.data.contacts

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.mea.contact_import_export.data.format.Csv
import com.mea.contact_import_export.data.format.VCard
import com.mea.contact_import_export.data.model.Contact
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class FileFormat(val extension: String, val mimeType: String) {
    Vcf("vcf", "text/x-vcard"),
    Csv("csv", "text/csv")
}

data class Backup(val uri: Uri, val timestampMillis: Long, val contactCount: Int)

@Singleton
class ContactFiles @Inject constructor(
    @ApplicationContext private val context: Context
) {

    suspend fun read(uri: Uri): List<Contact> = withContext(Dispatchers.IO) {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Cannot open the file")
        val text = String(bytes, Charsets.UTF_8)
        if (text.contains("BEGIN:VCARD", ignoreCase = true)) VCard.parse(text) else Csv.parse(text)
    }

    suspend fun createShareIntent(contacts: List<Contact>, format: FileFormat): Intent =
        withContext(Dispatchers.IO) {
            val directory = File(context.cacheDir, "exports").apply { mkdirs() }
            directory.listFiles()?.forEach { it.delete() }
            val file = File(directory, "contacts_export.${format.extension}")
            file.writeText(encode(contacts, format))
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
            val send = Intent(Intent.ACTION_SEND).apply {
                type = format.mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            Intent.createChooser(send, null)
        }

    suspend fun save(uri: Uri, contacts: List<Contact>, format: FileFormat) = withContext(Dispatchers.IO) {
        val stream = context.contentResolver.openOutputStream(uri, "wt") ?: error("Cannot write the file")
        stream.use { it.write(encode(contacts, format).toByteArray()) }
    }

    /** Newest first. */
    suspend fun listBackups(): List<Backup> = withContext(Dispatchers.IO) {
        backupDirectory().listFiles().orEmpty()
            .mapNotNull { file ->
                val time = file.name.removePrefix("backup_").removeSuffix(".vcf").toLongOrNull()
                    ?: return@mapNotNull null
                Backup(Uri.fromFile(file), time, VCard.parse(file.readText()).size)
            }
            .sortedByDescending { it.timestampMillis }
    }

    /** Keeps a copy of contacts that are about to be changed. */
    suspend fun backup(contacts: List<Contact>): File = withContext(Dispatchers.IO) {
        val directory = backupDirectory().apply { mkdirs() }
        val file = File(directory, "backup_${System.currentTimeMillis()}.vcf")
        file.writeText(VCard.write(contacts))
        directory.listFiles()
            ?.sortedByDescending { it.name }
            ?.drop(MAX_BACKUPS)
            ?.forEach { it.delete() }
        file
    }

    private fun backupDirectory(): File = File(context.filesDir, "backups")

    private fun encode(contacts: List<Contact>, format: FileFormat): String = when (format) {
        FileFormat.Vcf -> VCard.write(contacts)
        FileFormat.Csv -> Csv.write(contacts)
    }

    private companion object {
        const val MAX_BACKUPS = 20
    }
}
