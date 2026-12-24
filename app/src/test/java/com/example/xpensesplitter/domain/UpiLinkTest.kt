package com.example.xpensesplitter.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpiLinkTest {

    @Test
    fun `builds a person-to-person link with payee, amount and note`() {
        assertEquals(
            "upi://pay?pa=kabir@okicici&pn=Kabir%20Mehta&am=3615.95&cu=INR&tn=Goa%20trip",
            UpiLink.pay("kabir@okicici", "Kabir Mehta", 361_595, "Goa trip"),
        )
    }

    @Test
    fun `amount always has two decimals and no grouping`() {
        assertEquals("1.00", UpiLink.amount(100))
        assertEquals("0.05", UpiLink.amount(5))
        assertEquals("125000.50", UpiLink.amount(12_500_050))
    }

    @Test
    fun `upi id is trimmed and lower-cased`() {
        val link = UpiLink.pay("  Kabir@OKICICI ", "Kabir", 100, null)!!
        assertTrue(link, link.startsWith("upi://pay?pa=kabir@okicici&"))
    }

    @Test
    fun `note is optional, cleaned and trimmed to the limit`() {
        assertEquals("upi://pay?pa=a.b@ybl&pn=A&am=1.00&cu=INR", UpiLink.pay("a.b@ybl", "A", 100, "  "))
        val long = UpiLink.pay("a.b@ybl", "A", 100, "x".repeat(80))!!
        val tn = long.substringAfter("tn=")
        assertEquals(UpiLink.NOTE_MAX - 1, tn.substringBefore("%E2%80%A6").length)
    }

    @Test
    fun `reserved and non-Latin characters are percent-encoded`() {
        val link = UpiLink.pay("a.b@ybl", "Ananya & Co", 100, "Chai + samosa ₹ दिल्ली")!!
        assertTrue(link, "pn=Ananya%20%26%20Co" in link)
        assertTrue(link, "tn=Chai%20%2B%20samosa%20%E2%82%B9%20%E0%A4%A6" in link)
        assertTrue(link, '+' !in link && ' ' !in link)
    }

    @Test
    fun `no link for an invalid upi id or a non-positive amount`() {
        assertNull(UpiLink.pay("not-an-id", "A", 100, null))
        assertNull(UpiLink.pay("a.b@ybl", "A", 0, null))
        assertNull(UpiLink.pay("a.b@ybl", "A", -5, null))
    }
}
