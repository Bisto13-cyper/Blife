package com.blife_os.bisto.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every message the two phones exchange has to survive the wire, including a package of bytes. */
class TransferWireTest {

    private fun roundTrip(message: TransferWire.Message) =
        TransferWire.decode(TransferWire.encode(message))

    @Test
    fun `hello carries the name, the code and who started`() {
        val back = roundTrip(TransferWire.Message.Hello("Moslato's phone", "482913", TransferWire.Role.HOST))
        assertTrue(back is TransferWire.Message.Hello)
        back as TransferWire.Message.Hello
        assertEquals("Moslato's phone", back.name)
        assertEquals("482913", back.code)
        assertEquals(TransferWire.Role.HOST, back.role)
    }

    @Test
    fun `choices survive as sets`() {
        val sent = TransferWire.Message.Choices(
            send = setOf("notes.all", "roadmaps.blueprint"),
            accept = setOf("roadmaps.blueprint")
        )
        val back = roundTrip(sent) as TransferWire.Message.Choices
        assertEquals(sent.send, back.send)
        assertEquals(sent.accept, back.accept)
    }

    @Test
    fun `a package keeps its bytes and its checksum`() {
        val bytes = ByteArray(5000) { (it % 251).toByte() }
        val back = roundTrip(
            TransferWire.Message.Package("notes", 1, 987654321L, bytes)
        ) as TransferWire.Message.Package
        assertEquals("notes", back.categoryId)
        assertEquals(1, back.schemaVersion)
        assertEquals(987654321L, back.checksum)
        assertArrayEquals(bytes, back.bytes)
    }

    @Test
    fun `a result says which category failed and why`() {
        val back = roundTrip(
            TransferWire.Message.Result("ideas", false, "the link dropped")
        ) as TransferWire.Message.Result
        assertEquals("ideas", back.categoryId)
        assertEquals(false, back.ok)
        assertEquals("the link dropped", back.message)
    }

    @Test
    fun `the type can be read without the body`() {
        val frame = TransferWire.encode(TransferWire.Message.Bye("111111"))
        assertEquals(TransferWire.BYE, TransferWire.typeOf(frame))
    }

    @Test
    fun `a cut frame is refused instead of half read`() {
        val frame = TransferWire.encode(TransferWire.Message.Ready("222222"))
        assertEquals(null, TransferWire.decode(frame.copyOfRange(0, frame.size - 3)))
    }

    @Test
    fun `a code is six digits and never starts with zero`() {
        var seed = 0
        repeat(50) {
            val code = TransferWire.newCode { seed++ }
            assertEquals(6, code.length)
            assertTrue(code.first() != '0')
            assertTrue(code.all { it.isDigit() })
        }
    }
}
