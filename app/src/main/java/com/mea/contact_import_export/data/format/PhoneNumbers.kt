package com.mea.contact_import_export.data.format

import com.mea.contact_import_export.data.model.Contact

object PhoneNumbers {

    /**
     * Rewrites national numbers (starting with a single 0) to international form and drops
     * entries without any digits. Other numbers are left as they are.
     */
    fun clean(contact: Contact, countryCode: String): Contact {
        val code = countryCode.filter { it.isDigit() }
        val phones = contact.phones
            .filter { phone -> phone.any { it.isDigit() } }
            .map { phone ->
                val compact = phone.filter { it.isDigit() || it in "+*#,;" }
                val isNational = compact.startsWith("0") && !compact.startsWith("00") &&
                        compact.length >= 10 && compact.all { it.isDigit() }
                if (code.isNotEmpty() && isNational) "+$code${compact.drop(1)}" else phone.trim()
            }
            .distinct()
        return contact.copy(phones = phones)
    }
}
