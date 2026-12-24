package com.example.xpensesplitter.ui.settings

import com.example.xpensesplitter.domain.SplitType
import com.example.xpensesplitter.domain.model.Category
import com.example.xpensesplitter.domain.model.Expense
import com.example.xpensesplitter.domain.model.Group
import com.example.xpensesplitter.domain.model.Member
import com.example.xpensesplitter.domain.model.Settlement
import com.example.xpensesplitter.domain.model.SettlementStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class GroupSettingsMapperTest {

    private fun member(uid: String, name: String) = uid to Member(uid, name, null, null, true)

    // Asha made the group; Bala and Chitra joined.
    private val group = Group(
        id = "g", name = "Flat", createdBy = "a", memberIds = listOf("a", "b", "c"),
        members = mapOf(member("a", "Asha"), member("b", "Bala"), member("c", "Chitra")),
        inviteCode = "ABCD2345", createdAt = null,
    )

    // Asha paid 1,000 split with Bala: Bala owes Asha 500. Chitra is in nothing.
    private val rent = Expense(
        "e1", "Rent", 100_000, mapOf("a" to 100_000L), mapOf("a" to 50_000L, "b" to 50_000L),
        SplitType.EQUAL, Category.RENT, null, LocalDate.of(2026, 12, 1), "a", null, null,
    )

    private fun pay(status: SettlementStatus) =
        Settlement("s1", "b", "a", 50_000, "b", Instant.parse("2026-12-02T10:00:00Z"), status = status)

    @Test fun creator_can_remove_only_settled_people_and_cannot_leave() {
        val ui = GroupSettingsMapper.map(group, listOf(rent), emptyList(), me = "a")
        assertTrue(ui.isCreator)
        assertFalse("the creator deletes instead of leaving", ui.canLeave)
        val byUid = ui.members.associateBy { it.uid }
        assertFalse("Bala owes 500", byUid.getValue("b").canRemove)
        assertTrue("Chitra is settled", byUid.getValue("c").canRemove)
        assertFalse("not yourself", byUid.getValue("a").canRemove)
        assertTrue(ui.someoneUnsettled)
        assertEquals("me first", "a", ui.members.first().uid)
    }

    @Test fun member_who_owes_cannot_leave_until_the_payment_is_confirmed() {
        val owing = GroupSettingsMapper.map(group, listOf(rent), emptyList(), me = "b")
        assertEquals(-50_000L, owing.myBalancePaise)
        assertFalse(owing.canLeave)
        assertTrue("nobody but the creator removes people", owing.members.none { it.canRemove })

        // A payment Bala says they made doesn't count until Asha confirms it.
        assertFalse(GroupSettingsMapper.map(group, listOf(rent), listOf(pay(SettlementStatus.PENDING)), me = "b").canLeave)
        assertTrue(GroupSettingsMapper.map(group, listOf(rent), listOf(pay(SettlementStatus.CONFIRMED)), me = "b").canLeave)
    }

    @Test fun deleting_flag_is_passed_through() {
        assertTrue(GroupSettingsMapper.map(group.copy(deleting = true), emptyList(), emptyList(), me = "a").deleting)
    }
}
