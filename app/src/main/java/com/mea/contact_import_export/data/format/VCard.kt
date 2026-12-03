package com.mea.contact_import_export.data.format

import com.mea.contact_import_export.data.model.Contact
import java.io.ByteArrayOutputStream
import java.nio.charset.Charset

/** Reader and writer for vCard 2.1, 3.0 and 4.0 text. */
object VCard {

    fun parse(text: String): List<Contact> {
        val contacts = mutableListOf<Contact>()
        var card: MutableList<Property>? = null
        for (line in unfold(text.removePrefix("\uFEFF"))) {
            val property = parseLine(line) ?: continue
            val isCardMarker = property.value.trim().equals("VCARD", ignoreCase = true)
            when {
                property.name == "BEGIN" && isCardMarker -> card = mutableListOf()
                property.name == "END" && isCardMarker -> {
                    card?.let { toContact(it, contacts.size) }?.let(contacts::add)
                    card = null
                }

                else -> card?.add(property)
            }
        }
        return contacts
    }

    fun write(contacts: List<Contact>): String = buildString {
        contacts.forEach { contact ->
            line("BEGIN:VCARD")
            line("VERSION:3.0")
            line("FN:${escape(contact.name)}")
            line("N:;${escape(contact.name)};;;")
            contact.phones.forEach { line("TEL;TYPE=CELL:${escape(it)}") }
            contact.emails.forEach { line("EMAIL;TYPE=INTERNET:${escape(it)}") }
            contact.addresses.forEach { line("ADR;TYPE=HOME:;;${escape(it)};;;;") }
            if (contact.organization.isNotBlank()) line("ORG:${escape(contact.organization)}")
            if (contact.birthday.isNotBlank()) line("BDAY:${escape(contact.birthday)}")
            if (contact.note.isNotBlank()) line("NOTE:${escape(contact.note)}")
            line("END:VCARD")
        }
    }

    private data class Property(val name: String, val value: String)

    private fun StringBuilder.line(content: String) {
        append(content).append("\r\n")
    }

    /** Joins folded lines and quoted-printable soft line breaks. */
    private fun unfold(text: String): List<String> {
        val lines = mutableListOf<StringBuilder>()
        var softBreak = false
        text.split(Regex("\r\n|\r|\n")).forEach { raw ->
            when {
                softBreak -> lines.last().append(raw)
                (raw.startsWith(" ") || raw.startsWith("\t")) && lines.isNotEmpty() ->
                    lines.last().append(raw.substring(1))

                else -> lines.add(StringBuilder(raw))
            }
            val current = lines.last()
            softBreak = current.endsWith("=") &&
                    current.substring(0, current.indexOf(":").coerceAtLeast(0))
                        .contains("QUOTED-PRINTABLE", ignoreCase = true)
            if (softBreak) current.setLength(current.length - 1)
        }
        return lines.map { it.toString() }
    }

    private fun parseLine(line: String): Property? {
        var inQuotes = false
        var colon = -1
        for (index in line.indices) {
            if (line[index] == '"') inQuotes = !inQuotes
            if (line[index] == ':' && !inQuotes) {
                colon = index
                break
            }
        }
        if (colon <= 0) return null
        val head = line.substring(0, colon)
        // "item1.TEL;TYPE=CELL" -> name TEL
        val name = head.substringBefore(';').substringAfterLast('.').trim().uppercase()
        val params = head.substringAfter(';', "").uppercase()
        var value = line.substring(colon + 1)
        if (params.contains("QUOTED-PRINTABLE")) value = decodeQuotedPrintable(value, params)
        return Property(name, value)
    }

    private fun decodeQuotedPrintable(value: String, params: String): String {
        val charsetName = Regex("CHARSET=([^;]+)").find(params)?.groupValues?.get(1)
        val charset = runCatching { Charset.forName(charsetName ?: "UTF-8") }
            .getOrDefault(Charsets.UTF_8)
        val bytes = ByteArrayOutputStream()
        var index = 0
        while (index < value.length) {
            val hex = if (value[index] == '=' && index + 2 < value.length) {
                value.substring(index + 1, index + 3).toIntOrNull(16)
            } else {
                null
            }
            if (hex != null) {
                bytes.write(hex)
                index += 3
            } else {
                bytes.write(value[index].toString().toByteArray(charset))
                index++
            }
        }
        return String(bytes.toByteArray(), charset)
    }

    private fun toContact(properties: List<Property>, index: Int): Contact? {
        fun all(name: String) = properties.filter { it.name == name }
        fun first(name: String) = all(name).firstOrNull()?.value.orEmpty()

        val phones = all("TEL")
            .map { unescape(it.value).removePrefix("tel:").trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        val emails = all("EMAIL")
            .map { unescape(it.value).trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        val addresses = all("ADR")
            .map { joinComponents(it.value) }
            .filter { it.isNotEmpty() }
        val organization = joinComponents(first("ORG"))

        // N is family;given;middle;prefix;suffix
        val parts = splitComponents(first("N"))
        val nameFromParts = listOf(3, 1, 2, 0, 4)
            .mapNotNull { parts.getOrNull(it)?.trim()?.takeIf(String::isNotEmpty) }
            .joinToString(" ")
        val name = unescape(first("FN")).trim()
            .ifEmpty { nameFromParts }
            .ifEmpty { organization }
            .ifEmpty { phones.firstOrNull() ?: emails.firstOrNull().orEmpty() }
        if (name.isEmpty()) return null

        return Contact(
            id = "file-$index",
            name = name,
            phones = phones,
            emails = emails,
            addresses = addresses,
            organization = organization,
            note = unescape(first("NOTE")).trim(),
            birthday = first("BDAY").trim()
        )
    }

    private fun splitComponents(value: String): List<String> {
        val components = mutableListOf<String>()
        val current = StringBuilder()
        var index = 0
        while (index < value.length) {
            val char = value[index]
            if (char == '\\' && index + 1 < value.length) {
                current.append(char).append(value[index + 1])
                index += 2
                continue
            }
            if (char == ';') {
                components.add(unescape(current.toString()))
                current.clear()
            } else {
                current.append(char)
            }
            index++
        }
        components.add(unescape(current.toString()))
        return components
    }

    private fun joinComponents(value: String): String =
        splitComponents(value).map { it.trim() }.filter { it.isNotEmpty() }.joinToString(", ")

    private fun escape(value: String): String = value
        .replace("\\", "\\\\")
        .replace("\r\n", "\n")
        .replace("\r", "\n")
        .replace("\n", "\\n")
        .replace(";", "\\;")
        .replace(",", "\\,")

    private fun unescape(value: String): String = Regex("\\\\(.)").replace(value) {
        when (val escaped = it.groupValues[1]) {
            "n", "N" -> "\n"
            else -> escaped
        }
    }
}
