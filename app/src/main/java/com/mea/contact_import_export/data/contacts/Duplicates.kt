package com.mea.contact_import_export.data.contacts

import com.mea.contact_import_export.data.model.Contact

object Duplicates {

    /** Groups contacts that share a phone number or e-mail, or only a name when they have neither. */
    fun find(contacts: List<Contact>): List<List<Contact>> {
        val parent = IntArray(contacts.size) { it }

        fun root(index: Int): Int {
            var current = index
            while (parent[current] != current) {
                parent[current] = parent[parent[current]]
                current = parent[current]
            }
            return current
        }

        val owners = HashMap<String, Int>()
        contacts.forEachIndexed { index, contact ->
            keys(contact).forEach { key ->
                val owner = owners.putIfAbsent(key, index)
                if (owner != null) parent[root(index)] = root(owner)
            }
        }
        return contacts.indices
            .groupBy(::root)
            .values
            .filter { it.size > 1 }
            .map { group -> group.map(contacts::get) }
    }

    private fun keys(contact: Contact): List<String> {
        val phones = contact.phones.mapNotNull { phone ->
            val digits = phone.filter { it.isDigit() }
            // The last ten digits match numbers written with and without a country code.
            digits.takeIf { it.length >= 7 }?.let { "phone:${it.takeLast(10)}" }
        }
        val emails = contact.emails.map { "email:${it.trim().lowercase()}" }
        val keys = phones + emails
        if (keys.isNotEmpty() || contact.name.isBlank()) return keys
        return listOf("name:${contact.name.trim().lowercase()}")
    }
}
