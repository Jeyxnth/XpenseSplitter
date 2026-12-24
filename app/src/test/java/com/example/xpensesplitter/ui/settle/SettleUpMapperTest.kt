package com.example.xpensesplitter.ui.settle

import com.example.xpensesplitter.domain.SplitType
import com.example.xpensesplitter.domain.model.Category
import com.example.xpensesplitter.domain.model.Expense
import com.example.xpensesplitter.domain.model.Group
import com.example.xpensesplitter.domain.model.Member
import com.example.xpensesplitter.domain.model.Settlement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SettleUpMapperTest {

    private fun member(uid: String, name: String, upi: String? = null) = uid to Member(uid, name, null, upi, true)

    private val group = Group(
        id = "g", name = "Goa trip", createdBy = "a",
        memberIds = listOf("a", "b", "c"),
        members = mapOf(member("a", "Asha", "asha@okaxis"), member("b", "Bala"), member("c", "Chitra", "  ")),
        inviteCode = "ABCD2345", createdAt = null,
    )

    // Asha paid 900 for three people: Bala and Chitra each owe Asha 300.
    private val dinner = Expense(
        "e1", "Dinner", 90_000, mapOf("a" to 90_000L), mapOf("a" to 30_000L, "b" to 30_000L, "c" to 30_000L),
        SplitType.EQUAL, Category.FOOD, null, LocalDate.of(2026, 12, 1), "a", null, null,
    )

    @Test
    fun `when I owe them I pay the planned amount to their upi id`() {
        val s = SettleUpMapper.map(group, listOf(dinner), emptyList(), me = "b", otherUid = "a")
        assertEquals(SettleDirection.I_PAY, s.direction)
        assertEquals(30_000L, s.owedPaise)
        assertEquals("300", s.amountText)
        assertEquals("asha@okaxis", s.payeeUpiId)
        assertEquals("upi://pay?pa=asha@okaxis&pn=Asha&am=300.00&cu=INR&tn=Goa%20trip", s.upiLink)
    }

    @Test
    fun `when they owe me I record what I received and no upi link is offered`() {
        val s = SettleUpMapper.map(group, listOf(dinner), emptyList(), me = "a", otherUid = "b")
        assertEquals(SettleDirection.I_RECEIVE, s.direction)
        assertEquals(30_000L, s.owedPaise)
        assertNull(s.payeeUpiId)
        assertNull(s.upiLink)
    }

    @Test
    fun `a blank upi id counts as none`() {
        val s = SettleUpMapper.map(group, listOf(dinner), emptyList(), me = "a", otherUid = "c")
        assertEquals(SettleDirection.I_RECEIVE, s.direction)
        val pay = SettleUpMapper.map(group, emptyList(), emptyList(), me = "a", otherUid = "c")
        assertNull(pay.payeeUpiId)
    }

    @Test
    fun `nothing owed leaves the amount empty`() {
        val s = SettleUpMapper.map(group, emptyList(), emptyList(), me = "b", otherUid = "a")
        assertEquals(0L, s.owedPaise)
        assertEquals("", s.amountText)
        assertNull(s.upiLink)
    }

    @Test
    fun `a recorded payment reduces what is owed`() {
        val paid = Settlement("s1", "b", "a", 10_000, "b", null)
        val s = SettleUpMapper.map(group, listOf(dinner), listOf(paid), me = "b", otherUid = "a")
        assertEquals(20_000L, s.owedPaise)
    }

    @Test
    fun `a payment waiting for confirmation is not suggested again`() {
        val pending = Settlement("s1", "b", "a", 10_000, "b", null, status = com.example.xpensesplitter.domain.model.SettlementStatus.PENDING)
        val s = SettleUpMapper.map(group, listOf(dinner), listOf(pending), me = "b", otherUid = "a")
        assertEquals(30_000L, s.owedPaise)
        assertEquals(10_000L, s.pendingPaise)
        assertEquals("200", s.amountText)
    }

    @Test
    fun `a partial amount the user typed goes into the link`() {
        val s = SettleUpMapper.map(group, listOf(dinner), emptyList(), me = "b", otherUid = "a").copy(amountText = "150.5")
        assertEquals(15_050L, s.amountPaise)
        assertTrue(s.upiLink!!.contains("am=150.50"))
    }

    @Test
    fun `someone who left or myself is unavailable`() {
        val left = group.copy(memberIds = listOf("a", "b"))
        assertTrue(SettleUpMapper.map(left, emptyList(), emptyList(), me = "a", otherUid = "c").unavailable)
        assertTrue(SettleUpMapper.map(group, emptyList(), emptyList(), me = "a", otherUid = "a").unavailable)
        assertTrue(SettleUpMapper.map(group, emptyList(), emptyList(), me = "a", otherUid = "zz").unavailable)
    }

    @Test
    fun `amount validation explains what is wrong`() {
        assertEquals(AmountError.EMPTY, SettleUpMapper.validate(" "))
        assertEquals(AmountError.ZERO, SettleUpMapper.validate("0"))
        assertEquals(AmountError.INVALID, SettleUpMapper.validate("12.345"))
        assertNull(SettleUpMapper.validate("1,250.50"))
    }
}
