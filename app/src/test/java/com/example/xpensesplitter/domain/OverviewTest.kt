package com.example.xpensesplitter.domain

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

class OverviewTest {
    private val day = LocalDate.of(2026, 12, 24)
    private fun group(id: String, name: String, vararg uids: String) = Group(
        id, name, uids.first(), uids.toList(),
        uids.associateWith { Member(it, it.replaceFirstChar(Char::uppercase), null, if (it == "bob") "bob@okaxis" else null, true) },
        "CODE", null,
    )
    private fun expense(id: String, paidBy: Map<String, Long>, shares: Map<String, Long>, at: Long) = Expense(
        id, "E$id", paidBy.values.sum(), paidBy, shares, SplitType.EXACT, Category.GENERAL, null, day,
        paidBy.keys.first(), Instant.ofEpochSecond(at), null,
    )

    private val pune = GroupLedger(
        group("g1", "Pune flat", "asha", "bob"),
        listOf(expense("1", mapOf("bob" to 90_000), mapOf("asha" to 45_000, "bob" to 45_000), 100)),
        listOf(Settlement("s1", "asha", "bob", 20_000, "asha", Instant.ofEpochSecond(300), status = SettlementStatus.CONFIRMED)),
        emptyList(),
    )
    private val goa = GroupLedger(
        group("g2", "Goa trip", "asha", "bob", "kabir"),
        listOf(expense("2", mapOf("asha" to 30_000), mapOf("asha" to 10_000, "bob" to 10_000, "kabir" to 10_000), 200)),
        emptyList(),
        emptyList(),
    )

    @Test fun `people net out across groups and match each group's suggested payments`() {
        val people = PeopleBalances.forMe("asha", listOf(pune, goa))
        // Pune: Asha owes Bob 450 - 200 = 250. Goa: Bob and Kabir each owe Asha 100.
        val bob = people.single { it.uid == "bob" }
        assertEquals(-25_000L + 10_000L, bob.netPaise)
        assertEquals(setOf(GroupShare("g1", "Pune flat", -25_000), GroupShare("g2", "Goa trip", 10_000)), bob.groups.toSet())
        assertEquals("bob@okaxis", bob.upiId)
        val kabir = people.single { it.uid == "kabir" }
        assertEquals(10_000L, kabir.netPaise)
        // Owed-to-me first.
        assertEquals(listOf("kabir", "bob"), people.map { it.uid })
    }

    @Test fun `people who are square are left out`() {
        val even = pune.copy(settlements = listOf(Settlement("s1", "asha", "bob", 45_000, "asha", null)))
        assertTrue(PeopleBalances.forMe("asha", listOf(even)).isEmpty())
    }

    @Test fun `pending payments don't change people's balances`() {
        val waiting = pune.copy(settlements = listOf(Settlement("s1", "asha", "bob", 45_000, "asha", null, status = SettlementStatus.PENDING)))
        assertEquals(-45_000L, PeopleBalances.forMe("asha", listOf(waiting)).single().netPaise)
    }

    @Test fun `feed is newest first and says what each item means for me`() {
        val snap = ExpenseSnapshot("E1", 90_000, mapOf("bob" to 90_000), mapOf("asha" to 45_000, "bob" to 45_000), "EXACT", null, null, day)
        val edited = pune.copy(activity = listOf(ExpenseActivity("a1", ActivityType.EDIT, "1", "bob", Instant.ofEpochSecond(250), snap, snap)))
        val feed = Feed.build("asha", listOf(edited, goa))
        assertEquals(listOf(FeedKind.PAYMENT_CONFIRMED, FeedKind.EDITED, FeedKind.ADDED, FeedKind.ADDED), feed.map { it.kind })
        assertEquals(listOf(300L, 250L, 200L, 100L), feed.map { it.at.epochSecond })
        assertEquals(-45_000L, feed.last().myEffect)
        assertEquals(20_000L, feed.first().myEffect)
        assertEquals("Bob", feed.first().toName)
        assertEquals(20_000L, feed[2].myEffect)
    }

    @Test fun `reminder names the groups and adds my UPI ID`() {
        val kabir = PersonBalance("k", "Kabir Singh", com.example.xpensesplitter.domain.model.Avatar.defaultFor("k"), null, 30_000,
            listOf(GroupShare("g1", "Pune flat", 20_000), GroupShare("g2", "Goa trip", 10_000)))
        val text = Reminders.message(kabir.name, kabir, "asha@okicici")
        assertTrue(text, text.startsWith("Hi Kabir!"))
        assertTrue(text, "₹300" in text && "Pune flat ₹200" in text && "Goa trip ₹100" in text)
        assertTrue(text, "My UPI ID: asha@okicici" in text)
        val one = Reminders.message("Kabir", kabir.copy(groups = kabir.groups.take(1), netPaise = 20_000), null)
        assertTrue(one, "₹200 for Pune flat." in one && "UPI" !in one)
    }

    @Test fun `reminder shows both sides when money goes both ways`() {
        val asha = PersonBalance("a", "Asha", com.example.xpensesplitter.domain.model.Avatar.defaultFor("a"), null, 14_025,
            listOf(GroupShare("g2", "Goa trip", 100_025), GroupShare("g1", "Pune flat", -86_000)))
        val text = Reminders.message("Asha", asha, null)
        assertTrue(text, "₹140.25 overall: ₹1,000.25 for Goa trip, less ₹860 I owe you for Pune flat." in text)
    }
}
