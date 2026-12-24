package com.example.xpensesplitter.debug

import com.example.xpensesplitter.domain.BalanceCalculator
import com.example.xpensesplitter.domain.SplitCalculator
import com.example.xpensesplitter.domain.SplitOutcome
import com.example.xpensesplitter.domain.SplitSpec
import com.example.xpensesplitter.domain.SplitType
import com.example.xpensesplitter.domain.model.Avatar
import com.example.xpensesplitter.domain.model.AvatarColour
import com.example.xpensesplitter.domain.model.Category
import com.example.xpensesplitter.domain.model.Expense
import com.example.xpensesplitter.domain.model.Group
import com.example.xpensesplitter.domain.model.Member
import com.example.xpensesplitter.domain.model.ActivityType
import com.example.xpensesplitter.domain.model.ExpenseActivity
import com.example.xpensesplitter.domain.model.ExpenseSnapshot
import com.example.xpensesplitter.domain.model.Settlement
import com.example.xpensesplitter.domain.model.SettlementStatus
import com.example.xpensesplitter.domain.model.countedLedger
import com.example.xpensesplitter.ui.home.GroupSummary
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Synthetic data for design screenshots. Debug builds only. */
object SampleData {
    const val ME = "u-priya"
    private val today = LocalDate.now()

    val myAvatar = Avatar(AvatarColour.RANI)

    private val avatars = mapOf(
        ME to myAvatar,
        "u-asha" to Avatar(AvatarColour.MARIGOLD),
        "u-rahul" to Avatar(AvatarColour.PEACOCK),
        "u-kabir" to Avatar(AvatarColour.LEAF),
        "u-dev" to Avatar(AvatarColour.SKY),
    )

    private fun member(uid: String, name: String, current: Boolean = true, upi: String? = null) =
        uid to Member(uid, name, null, upi, current, avatars[uid])

    val goa = Group(
        id = "goa-trip-dec",
        name = "Goa trip",
        createdBy = "u-asha",
        memberIds = listOf("u-asha", ME, "u-rahul", "u-kabir"),
        members = mapOf(
            member("u-asha", "Asha", upi = "asha@okaxis"),
            member(ME, "Priya"),
            member("u-rahul", "Rahul", upi = "rahul.m@ybl"),
            member("u-kabir", "Kabir", upi = "kabir.mehta@okicici"),
            member("u-dev", "Dev", current = false),
        ),
        inviteCode = "KQ7M4XPA",
        createdAt = Instant.now(),
    )

    private fun equal(id: String, title: String, cat: Category, payer: String, paise: Long, daysAgo: Long, people: List<String>, pending: Boolean = false): Expense {
        val shares = (SplitCalculator.split(paise, SplitSpec.Equal(people)) as SplitOutcome.Ok).shares
        return Expense(id, title, paise, mapOf(payer to paise), shares, SplitType.EQUAL, cat, null, today.minusDays(daysAgo), payer, Instant.now(), Instant.now(), pending)
    }

    private val everyone = listOf("u-asha", ME, "u-rahul", "u-kabir")

    val goaExpenses = listOf(
        equal("e1", "Fish thali at Ritz Classic", Category.FOOD, "u-asha", 2_84_000, 0, everyone).copy(editCount = 1),
        equal("e2", "Scooter rental, 2 days", Category.TRAVEL, ME, 3_20_000, 0, everyone, pending = true),
        equal("e3", "Beach shack drinks", Category.FUN, "u-rahul", 1_86_050, 1, listOf("u-asha", "u-rahul", "u-kabir")),
        Expense(
            "e4", "Villa in Assagao, 3 nights", 24_00_000,
            mapOf("u-asha" to 12_00_000, "u-kabir" to 12_00_000),
            mapOf("u-asha" to 6_00_000, ME to 6_00_000, "u-rahul" to 6_00_000, "u-kabir" to 6_00_000),
            SplitType.EQUAL, Category.STAY, null, today.minusDays(3), "u-asha", Instant.now(), Instant.now(),
        ),
        equal("e5", "Airport cab", Category.TRAVEL, "u-dev", 1_50_000, 3, listOf("u-dev", ME, "u-asha")),
        equal("e6", "Groceries for the villa", Category.GROCERIES, ME, 92_540, 3, everyone),
    )

    val goaSettlements = listOf(
        Settlement("s1", "u-asha", "u-dev", 50_000, "u-asha", Instant.now().minusSeconds(3 * 86_400L)),
        Settlement("s2", ME, "u-dev", 50_000, ME, Instant.now().minusSeconds(2 * 86_400L)),
        Settlement("s3", "u-rahul", "u-asha", 1_00_000, "u-rahul", today.minusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().plusSeconds(3600)),
        // Rahul says he paid me; waiting for my answer.
        Settlement("s4", "u-rahul", ME, 25_000, "u-rahul", Instant.now().minusSeconds(600), status = SettlementStatus.PENDING),
        // I said I paid Kabir; waiting for Kabir.
        Settlement("s5", ME, "u-kabir", 1_00_000, ME, Instant.now().minusSeconds(300), status = SettlementStatus.PENDING),
    )

    val goaActivity = listOf(
        ExpenseActivity(
            id = "e7_del", type = ActivityType.DELETE, expenseId = "e7", byUid = "u-rahul",
            at = today.minusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().plusSeconds(7200),
            before = ExpenseSnapshot("Parasailing", 4_00_000, mapOf("u-rahul" to 4_00_000L), mapOf("u-rahul" to 2_00_000L, ME to 2_00_000L), "EQUAL", "fun", null, today.minusDays(1)),
            after = null,
        ),
    )

    val justMe = Group(
        id = "flat-4b", name = "Flat 4B", createdBy = ME, memberIds = listOf(ME),
        members = mapOf(member(ME, "Priya")), inviteCode = "R8WD3NHT", createdAt = Instant.now(),
    )

    fun homeGroups(): List<GroupSummary> {
        val goaBalance = BalanceCalculator.balances(goaExpenses.map { it.toLedger() }, goaSettlements.countedLedger())[ME] ?: 0
        return listOf(
            GroupSummary("bday-dinner", "Ananya's birthday dinner at Toit", 7, -48_000, false),
            GroupSummary("flat-4b", "Flat 4B", 3, 1_24_050, true),
            GroupSummary(goa.id, goa.name, 4, goaBalance, false),
            GroupSummary("office-chai", "Office chai fund", 9, 0, false),
        )
    }
}
