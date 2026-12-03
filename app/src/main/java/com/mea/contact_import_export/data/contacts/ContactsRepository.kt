package com.mea.contact_import_export.data.contacts

import android.content.ContentProviderOperation
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Email
import android.provider.ContactsContract.CommonDataKinds.Event
import android.provider.ContactsContract.CommonDataKinds.Note
import android.provider.ContactsContract.CommonDataKinds.Organization
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.CommonDataKinds.StructuredName
import android.provider.ContactsContract.CommonDataKinds.StructuredPostal
import com.mea.contact_import_export.data.model.Contact
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Singleton
class ContactsRepository @Inject constructor(
    @ApplicationContext context: Context
) {
    private val resolver = context.contentResolver

    private class Builder(val id: String, val name: String) {
        val phones = linkedMapOf<String, String>()
        val emails = linkedSetOf<String>()
        val addresses = linkedSetOf<String>()
        var organization = ""
        var note = ""
        var birthday = ""

        fun build() = Contact(
            id, name, phones.values.toList(), emails.toList(), addresses.toList(),
            organization, note, birthday
        )
    }

    /** Reads all contacts, including those without a phone number. */
    suspend fun loadContacts(): List<Contact> = withContext(Dispatchers.IO) {
        val contacts = linkedMapOf<String, Builder>()
        resolver.query(
            ContactsContract.Contacts.CONTENT_URI,
            arrayOf(ContactsContract.Contacts._ID, ContactsContract.Contacts.DISPLAY_NAME_PRIMARY),
            null,
            null,
            "${ContactsContract.Contacts.DISPLAY_NAME_PRIMARY} COLLATE LOCALIZED ASC"
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getString(0) ?: continue
                contacts[id] = Builder(id, cursor.getString(1).orEmpty())
            }
        } ?: error("Contacts provider is not available")

        resolver.query(
            ContactsContract.Data.CONTENT_URI,
            arrayOf(
                ContactsContract.Data.CONTACT_ID,
                ContactsContract.Data.MIMETYPE,
                ContactsContract.Data.DATA1,
                ContactsContract.Data.DATA2
            ),
            null,
            null,
            null
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val builder = contacts[cursor.getString(0)] ?: continue
                val mimeType = cursor.getString(1)
                val value = when (mimeType) {
                    Phone.CONTENT_ITEM_TYPE, Email.CONTENT_ITEM_TYPE, StructuredPostal.CONTENT_ITEM_TYPE,
                    Organization.CONTENT_ITEM_TYPE, Note.CONTENT_ITEM_TYPE, Event.CONTENT_ITEM_TYPE ->
                        cursor.getString(2)?.trim().orEmpty()

                    // Other rows, such as photos, hold binary data.
                    else -> ""
                }
                if (value.isEmpty()) continue
                when (mimeType) {
                    Phone.CONTENT_ITEM_TYPE -> {
                        // Accounts often repeat a number with different formatting.
                        val key = value.filter { it.isDigit() || it == '+' }.ifEmpty { value }
                        builder.phones.putIfAbsent(key, value)
                    }

                    Email.CONTENT_ITEM_TYPE -> builder.emails.add(value)
                    StructuredPostal.CONTENT_ITEM_TYPE -> builder.addresses.add(value)
                    Organization.CONTENT_ITEM_TYPE -> builder.organization = value
                    Note.CONTENT_ITEM_TYPE -> builder.note = value
                    Event.CONTENT_ITEM_TYPE ->
                        if (cursor.getInt(3) == Event.TYPE_BIRTHDAY) builder.birthday = value
                }
            }
        }
        contacts.values.map { it.build() }
    }

    /** Adds the contacts to the device and returns how many were saved. */
    suspend fun insertContacts(contacts: List<Contact>): Int = withContext(Dispatchers.IO) {
        contacts.count { contact ->
            runCatching {
                resolver.applyBatch(ContactsContract.AUTHORITY, insertOperations(contact))
            }.isSuccess
        }
    }

    private fun insertOperations(contact: Contact): ArrayList<ContentProviderOperation> {
        val operations = ArrayList<ContentProviderOperation>()
        operations.add(
            ContentProviderOperation.newInsert(ContactsContract.RawContacts.CONTENT_URI)
                .withValue(ContactsContract.RawContacts.ACCOUNT_TYPE, null)
                .withValue(ContactsContract.RawContacts.ACCOUNT_NAME, null)
                .build()
        )

        fun add(mimeType: String, value: String, type: Int? = null) {
            if (value.isBlank()) return
            val values = ContentValues().apply {
                put(ContactsContract.Data.MIMETYPE, mimeType)
                put(ContactsContract.Data.DATA1, value)
                if (type != null) put(ContactsContract.Data.DATA2, type)
            }
            operations.add(
                ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                    .withValues(values)
                    .build()
            )
        }

        add(StructuredName.CONTENT_ITEM_TYPE, contact.name)
        contact.phones.forEach { add(Phone.CONTENT_ITEM_TYPE, it, Phone.TYPE_MOBILE) }
        contact.emails.forEach { add(Email.CONTENT_ITEM_TYPE, it, Email.TYPE_HOME) }
        contact.addresses.forEach { add(StructuredPostal.CONTENT_ITEM_TYPE, it, StructuredPostal.TYPE_HOME) }
        add(Organization.CONTENT_ITEM_TYPE, contact.organization, Organization.TYPE_WORK)
        add(Note.CONTENT_ITEM_TYPE, contact.note)
        add(Event.CONTENT_ITEM_TYPE, contact.birthday, Event.TYPE_BIRTHDAY)
        return operations
    }

    /** Deletes the contacts from the device and returns how many were removed. */
    suspend fun deleteContacts(ids: List<String>): Int = withContext(Dispatchers.IO) {
        ids.count { id ->
            val uri = Uri.withAppendedPath(ContactsContract.Contacts.CONTENT_URI, id)
            runCatching { resolver.delete(uri, null, null) > 0 }.getOrDefault(false)
        }
    }

    /**
     * Links each group of contacts into a single contact. No data is removed,
     * and the link can be undone from the system contacts app.
     * Returns how many groups were linked.
     */
    suspend fun linkContacts(groups: List<List<String>>): Int = withContext(Dispatchers.IO) {
        groups.count { ids ->
            runCatching {
                val rawIds = rawContactIds(ids)
                if (rawIds.size < 2) return@runCatching false
                val operations = ArrayList<ContentProviderOperation>()
                rawIds.drop(1).forEach { other ->
                    operations.add(
                        ContentProviderOperation
                            .newUpdate(ContactsContract.AggregationExceptions.CONTENT_URI)
                            .withValue(
                                ContactsContract.AggregationExceptions.TYPE,
                                ContactsContract.AggregationExceptions.TYPE_KEEP_TOGETHER
                            )
                            .withValue(ContactsContract.AggregationExceptions.RAW_CONTACT_ID1, rawIds.first())
                            .withValue(ContactsContract.AggregationExceptions.RAW_CONTACT_ID2, other)
                            .build()
                    )
                }
                resolver.applyBatch(ContactsContract.AUTHORITY, operations)
                true
            }.getOrDefault(false)
        }
    }

    private fun rawContactIds(contactIds: List<String>): List<Long> {
        val placeholders = contactIds.joinToString(",") { "?" }
        val result = mutableListOf<Long>()
        resolver.query(
            ContactsContract.RawContacts.CONTENT_URI,
            arrayOf(ContactsContract.RawContacts._ID),
            "${ContactsContract.RawContacts.CONTACT_ID} IN ($placeholders) AND " +
                    "${ContactsContract.RawContacts.DELETED} = 0",
            contactIds.toTypedArray(),
            null
        )?.use { cursor ->
            while (cursor.moveToNext()) result.add(cursor.getLong(0))
        }
        return result
    }
}
