package com.mea.contact_import_export

import com.mea.contact_import_export.data.format.Csv
import com.mea.contact_import_export.data.format.PhoneNumbers
import com.mea.contact_import_export.data.format.VCard
import com.mea.contact_import_export.data.model.Contact
import org.junit.Assert.assertEquals
import org.junit.Test

class FormatTest {

    private val full = Contact(
        id = "file-0",
        name = "Ayşe Yılmaz; \"A\"",
        phones = listOf("+90 532 000 00 00", "0212 000 00 00"),
        emails = listOf("ayse@example.com"),
        addresses = listOf("Örnek Sok. 1, Kat 2\nİstanbul"),
        organization = "Örnek A.Ş.",
        note = "satır 1\nsatır 2 \\ son",
        birthday = "1990-01-02"
    )

    @Test
    fun vcardRoundTrip() {
        assertEquals(listOf(full), VCard.parse(VCard.write(listOf(full))))
    }

    @Test
    fun csvRoundTrip() {
        assertEquals(listOf(full), Csv.parse(Csv.write(listOf(full))))
    }

    @Test
    fun vcardKeepsPartialCardsSeparate() {
        val text = "BEGIN:VCARD\nVERSION:3.0\nFN:Ali\nitem1.TEL;TYPE=CELL:111\nEND:VCARD\n" +
                "BEGIN:VCARD\nVERSION:3.0\nN:Kaya;Veli;;;\nEMAIL;TYPE=HOME:veli@exam\n ple.com\nEND:VCARD"
        val contacts = VCard.parse(text)
        assertEquals(listOf("Ali", "Veli Kaya"), contacts.map { it.name })
        assertEquals(listOf("111"), contacts[0].phones)
        assertEquals(emptyList<String>(), contacts[1].phones)
        assertEquals("veli@example.com", contacts[1].email)
    }

    @Test
    fun vcardDecodesQuotedPrintable() {
        val text = "BEGIN:VCARD\nVERSION:2.1\n" +
                "FN;CHARSET=UTF-8;ENCODING=QUOTED-PRINTABLE:=C5=9E=C3=BC=\nkr=C3=BC\n" +
                "TEL;CELL:222\nEND:VCARD"
        val contact = VCard.parse(text).single()
        assertEquals("Şükrü", contact.name)
        assertEquals("222", contact.phoneNumber)
    }

    @Test
    fun phoneCleanupAddsCountryCodeToNationalNumbersOnly() {
        val contact = Contact(phones = listOf("0532 000 00 00", "+49 30 123456", "112", "-", "0049 30 1"))
        assertEquals(
            listOf("+905320000000", "+49 30 123456", "112", "0049 30 1"),
            PhoneNumbers.clean(contact, "+90").phones
        )
    }

    @Test
    fun csvReadsGoogleStyleColumns() {
        val text = "First Name;Last Name;Phone 1 - Type;Phone 1 - Value;E-mail 1 - Value\n" +
                "Can;Demir;Mobile;333;can@example.com\n"
        val contact = Csv.parse(text).single()
        assertEquals("Can Demir", contact.name)
        assertEquals(listOf("333"), contact.phones)
        assertEquals(listOf("can@example.com"), contact.emails)
    }
}
