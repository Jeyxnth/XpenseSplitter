package com.example.xpensesplitter.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyTest {

    @Test
    fun `formats with Indian digit grouping`() {
        assertEquals("₹0", Money.format(0))
        assertEquals("₹5", Money.format(500))
        assertEquals("₹0.05", Money.format(5))
        assertEquals("₹999.90", Money.format(99_990))
        assertEquals("₹1,000", Money.format(100_000))
        assertEquals("₹12,345.60", Money.format(1_234_560))
        assertEquals("₹1,25,000.50", Money.format(12_500_050))
        assertEquals("₹10,00,000", Money.format(100_000_000))
        assertEquals("₹1,00,00,00,000", Money.format(100_000_000_000))
    }

    @Test
    fun `can always show paise`() {
        assertEquals("₹1,000.00", Money.format(100_000, alwaysShowPaise = true))
    }

    @Test
    fun `negative amounts use a real minus sign`() {
        assertEquals("−₹1,25,000.50", Money.format(-12_500_050))
        assertEquals("₹1,25,000.50", Money.format(-12_500_050, absolute = true))
    }

    @Test
    fun `plain input form has no symbol or grouping`() {
        assertEquals("1250.5", Money.toInput(125_050))
        assertEquals("1250", Money.toInput(125_000))
        assertEquals("0.05", Money.toInput(5))
        assertEquals("", Money.toInput(0))
    }

    @Test
    fun `parses user input into paise`() {
        assertEquals(90_000L, Money.parse("900"))
        assertEquals(90_050L, Money.parse("900.5"))
        assertEquals(90_055L, Money.parse("900.55"))
        assertEquals(12_500_050L, Money.parse("1,25,000.50"))
        assertEquals(12_500_050L, Money.parse("₹ 1,25,000.50"))
        assertEquals(50L, Money.parse(".5"))
        assertEquals(10_000L, Money.parse(" 100 "))
    }

    @Test
    fun `rejects input that is not an amount`() {
        assertNull(Money.parse(""))
        assertNull(Money.parse("abc"))
        assertNull(Money.parse("1.234"))
        assertNull(Money.parse("1.2.3"))
        assertNull(Money.parse("-5"))
        assertNull(Money.parse("."))
        assertNull(Money.parse("99999999999999999999"))
        assertNull(Money.parse((Money.MAX_PAISE / 100 + 1).toString()))
    }

    @Test
    fun `zero parses so the form can say why it is not allowed`() {
        assertEquals(0L, Money.parse("0"))
        assertEquals(0L, Money.parse("0.00"))
    }

    @Test
    fun `percent basis points round trip`() {
        assertEquals(3_333, Money.parsePercent("33.33"))
        assertEquals(5_000, Money.parsePercent("50"))
        assertNull(Money.parsePercent("100.01"))
        assertNull(Money.parsePercent("12.345"))
        assertEquals("33.33", Money.formatPercent(3_333))
        assertEquals("50", Money.formatPercent(5_000))
        assertEquals("0.5", Money.formatPercent(50))
    }
}
