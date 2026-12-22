package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Test

/** A person's numbers, emails and links: the lines that there can be more than one of. */
class ContactBookTest {

    @Test
    fun aLineIsALabelAndAValue() {
        val entries = ContactBook.parse("mobile|0100 000 0000\nhome|022345678")
        assertEquals(2, entries.size)
        assertEquals(ContactEntry("mobile", "0100 000 0000"), entries[0])
        assertEquals("home", entries[1].label)
    }

    @Test
    fun aLineWithoutALabelStillCounts() {
        assertEquals(listOf(ContactEntry("", "someone@example.com")), ContactBook.parse("someone@example.com"))
    }

    @Test
    fun emptyLinesAreDropped() {
        assertEquals("", ContactBook.format(emptyList()))
        assertEquals(0, ContactBook.parse("\n\n").size)
    }

    @Test
    fun addingAnEntryKeepsTheOthers() {
        val raw = ContactBook.add("mobile|111", "work", "222")
        assertEquals(listOf("111", "222"), ContactBook.parse(raw).map { it.value })
    }

    @Test
    fun anEntryCanBeTakenAway() {
        val raw = ContactBook.add(ContactBook.add("", "a", "1"), "b", "2")
        val after = ContactBook.remove(raw, 0)
        assertEquals(listOf("2"), ContactBook.parse(after).map { it.value })
        assertEquals(raw, ContactBook.remove(raw, 9))
    }

    @Test
    fun anEntryCanBeEditedInPlace() {
        val raw = ContactBook.add("", "old", "1")
        val edited = ContactBook.replace(raw, 0, ContactEntry("new", "9"))
        assertEquals(listOf(ContactEntry("new", "9")), ContactBook.parse(edited))
    }
}
