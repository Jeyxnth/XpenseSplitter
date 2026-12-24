package com.example.xpensesplitter.ui.group

import com.example.xpensesplitter.domain.SplitType
import com.example.xpensesplitter.domain.model.ActivityType
import com.example.xpensesplitter.domain.model.Category
import com.example.xpensesplitter.domain.model.Expense
import com.example.xpensesplitter.domain.model.ExpenseActivity
import com.example.xpensesplitter.domain.model.ExpenseSnapshot
import com.example.xpensesplitter.domain.model.Group
import com.example.xpensesplitter.domain.model.Member
import com.example.xpensesplitter.domain.model.Settlement
import com.example.xpensesplitter.domain.model.SettlementStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class GroupMapperTest {

    private fun member(uid: String, name: String) = uid to Member(uid, name, null, null, true)

    private val group = Group(
        id = "g", name = "Flat", createdBy = "a", memberIds = listOf("a", "b"),
        members = mapOf(member("a", "Asha"), member("b", "Bala")), inviteCode = "ABCD2345", createdAt = null,
    )

    // Asha paid 1,000 for both: Bala owes Asha 500.
    private val rent = Expense(
        "e1", "Rent", 100_000, mapOf("a" to 100_000L), mapOf("a" to 50_000L, "b" to 50_000L),
        SplitType.EQUAL, Category.RENT, null, LocalDate.of(2026, 12, 1), "a", null, null, editCount = 2,
    )

    private fun pay(id: String, status: SettlementStatus) =
        Settlement(id, "b", "a", 50_000, "b", Instant.parse("2026-12-02T10:00:00Z"), status = status)

    private fun map(me: String, settlements: List<Settlement>, activity: List<ExpenseActivity> = emptyList()) =
        GroupMapper.map(group, listOf(rent), settlements, me, "You", "you", ZoneOffset.UTC, activity)

    @Test
    fun `a pending payment does not change balances`() {
        val ui = map("b", listOf(pay("s1", SettlementStatus.PENDING)))
        assertEquals(-50_000L, ui.myBalancePaise)
        assertTrue(ui.anyoneUnsettled)
    }

    @Test
    fun `a confirmed payment settles it`() {
        val ui = map("b", listOf(pay("s1", SettlementStatus.CONFIRMED)))
        assertEquals(0L, ui.myBalancePaise)
    }

    @Test
    fun `a declined payment does not count`() {
        val ui = map("b", listOf(pay("s1", SettlementStatus.DECLINED)))
        assertEquals(-50_000L, ui.myBalancePaise)
        val row = ui.days.flatMap { it.rows }.filterIsInstance<LedgerRow.PaymentRow>().single()
        assertEquals(SettlementStatus.DECLINED, row.status)
        assertTrue(row.fromIsMe)
    }

    @Test
    fun `the receiver sees pending payments to confirm, apart from the list`() {
        val ui = map("a", listOf(pay("s1", SettlementStatus.PENDING)))
        assertEquals(listOf("s1"), ui.toConfirm.map { it.id })
        assertEquals("Bala", ui.toConfirm.single().fromRealName)
        assertTrue(ui.days.flatMap { it.rows }.none { it is LedgerRow.PaymentRow })
    }

    @Test
    fun `the payer sees their pending payment in the list`() {
        val ui = map("b", listOf(pay("s1", SettlementStatus.PENDING)))
        assertTrue(ui.toConfirm.isEmpty())
        val row = ui.days.flatMap { it.rows }.filterIsInstance<LedgerRow.PaymentRow>().single()
        assertEquals("Asha", row.toRealName)
    }

    @Test
    fun `edited expenses are marked and deleted ones stay visible`() {
        val deleted = ExpenseActivity(
            id = "e9_del", type = ActivityType.DELETE, expenseId = "e9", byUid = "a",
            at = Instant.parse("2026-12-03T09:00:00Z"),
            before = ExpenseSnapshot("Groceries", 40_000, mapOf("b" to 40_000L), mapOf("a" to 20_000L, "b" to 20_000L), "EQUAL", null, null, LocalDate.of(2026, 12, 3)),
            after = null,
        )
        val ui = map("b", emptyList(), listOf(deleted))
        val rows = ui.days.flatMap { it.rows }
        assertTrue((rows.first { it is LedgerRow.ExpenseRow } as LedgerRow.ExpenseRow).edited)
        val d = rows.filterIsInstance<LedgerRow.DeletedRow>().single()
        assertEquals("Asha", d.byName)
        assertEquals("Groceries", d.title)
        assertEquals(LocalDate.of(2026, 12, 3), ui.days.first { d in it.rows }.date)
    }
}
