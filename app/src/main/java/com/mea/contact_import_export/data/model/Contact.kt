package com.mea.contact_import_export.data.model

data class Contact(
    val id: String = "",
    val name: String = "",
    val phones: List<String> = emptyList(),
    val emails: List<String> = emptyList(),
    val addresses: List<String> = emptyList(),
    val organization: String = "",
    val note: String = "",
    val birthday: String = ""
) {
    val phoneNumber: String? get() = phones.firstOrNull()
    val email: String? get() = emails.firstOrNull()
    val address: String? get() = addresses.firstOrNull()
}
