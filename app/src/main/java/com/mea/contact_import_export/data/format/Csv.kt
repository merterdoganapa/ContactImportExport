package com.mea.contact_import_export.data.format

import com.mea.contact_import_export.data.model.Contact

object Csv {
    private const val MULTI_VALUE_SEPARATOR = " ::: "

    fun write(contacts: List<Contact>): String = buildString {
        // The byte order mark makes Excel read the file as UTF-8.
        append('\uFEFF')
        append("name,phone,email,address,organization,birthday,note\r\n")
        contacts.forEach { contact ->
            val row = listOf(
                contact.name,
                contact.phones.joinToString(MULTI_VALUE_SEPARATOR),
                contact.emails.joinToString(MULTI_VALUE_SEPARATOR),
                contact.addresses.joinToString(MULTI_VALUE_SEPARATOR),
                contact.organization,
                contact.birthday,
                contact.note
            )
            append(row.joinToString(",") { "\"${it.replace("\"", "\"\"")}\"" }).append("\r\n")
        }
    }

    fun parse(text: String): List<Contact> {
        val clean = text.removePrefix("\uFEFF")
        val header = clean.lineSequence().firstOrNull().orEmpty()
        val delimiter = if (header.count { it == ';' } > header.count { it == ',' }) ';' else ','
        val rows = readRows(clean, delimiter)
        if (rows.size < 2) return emptyList()

        val columns = rows.first().map { it.trim().lowercase() }
        fun indexes(vararg keys: String) = columns.indices.filter { index ->
            val column = columns[index]
            keys.any { column.contains(it) } && !column.contains("type") && !column.contains("label")
        }

        val nameColumns = columns.indices.filter {
            columns[it] in setOf("name", "full name", "display name", "ad soyad", "isim")
        }
        val partColumns = listOf("first name", "given name", "middle name", "last name", "family name")
            .mapNotNull { key -> columns.indexOf(key).takeIf { it >= 0 } }
        val phoneColumns = indexes("phone", "telefon", "mobile")
        val emailColumns = indexes("mail", "e-posta")
        val addressColumns = indexes("address", "adres").filterNot { it in emailColumns }
        val organizationColumns = indexes("organization", "company", "şirket")
        val birthdayColumns = indexes("birthday", "doğum")
        val noteColumns = indexes("note")

        return rows.drop(1).mapIndexedNotNull { rowIndex, row ->
            fun values(indexes: List<Int>) = indexes
                .flatMap { row.getOrNull(it).orEmpty().split(MULTI_VALUE_SEPARATOR) }
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()

            val phones = values(phoneColumns)
            val emails = values(emailColumns)
            val organization = values(organizationColumns).firstOrNull().orEmpty()
            val name = values(nameColumns).firstOrNull()
                ?: values(partColumns).joinToString(" ").ifEmpty {
                    organization.ifEmpty { phones.firstOrNull() ?: emails.firstOrNull().orEmpty() }
                }
            if (name.isEmpty()) return@mapIndexedNotNull null

            Contact(
                id = "file-$rowIndex",
                name = name,
                phones = phones,
                emails = emails,
                addresses = values(addressColumns),
                organization = organization,
                birthday = values(birthdayColumns).firstOrNull().orEmpty(),
                note = values(noteColumns).firstOrNull().orEmpty()
            )
        }
    }

    private fun readRows(text: String, delimiter: Char): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val field = StringBuilder()
        var quoted = false
        var index = 0

        fun endField() {
            row.add(field.toString())
            field.clear()
        }

        fun endRow() {
            endField()
            if (row.any { it.isNotBlank() }) rows.add(row)
            row = mutableListOf()
        }

        while (index < text.length) {
            val char = text[index]
            when {
                quoted && char == '"' && text.getOrNull(index + 1) == '"' -> {
                    field.append('"')
                    index++
                }

                char == '"' && (quoted || field.isEmpty()) -> quoted = !quoted
                quoted -> field.append(char)
                char == delimiter -> endField()
                char == '\n' -> endRow()
                char != '\r' -> field.append(char)
            }
            index++
        }
        if (field.isNotEmpty() || row.isNotEmpty()) endRow()
        return rows
    }
}
