package com.example.xpensesplitter.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.Commute
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Hotel
import androidx.compose.material.icons.outlined.LocalGroceryStore
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.example.xpensesplitter.R
import com.example.xpensesplitter.domain.model.Category
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

val Category.icon: ImageVector
    get() = when (this) {
        Category.GENERAL -> Icons.AutoMirrored.Outlined.ReceiptLong
        Category.FOOD -> Icons.Outlined.Restaurant
        Category.GROCERIES -> Icons.Outlined.LocalGroceryStore
        Category.TRAVEL -> Icons.Outlined.Commute
        Category.STAY -> Icons.Outlined.Hotel
        Category.RENT -> Icons.Outlined.Home
        Category.UTILITIES -> Icons.Outlined.Bolt
        Category.FUN -> Icons.Outlined.Celebration
        Category.SHOPPING -> Icons.Outlined.ShoppingBag
        Category.OTHER -> Icons.Outlined.MoreHoriz
    }

// Built per call so a language change on the phone shows at once.
private fun sameYear() = DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())
private fun otherYear() = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault())

@Composable
fun dayLabel(date: LocalDate, today: LocalDate = LocalDate.now()): String = when {
    date == today -> stringResource(R.string.today)
    date == today.minusDays(1) -> stringResource(R.string.yesterday)
    date.year == today.year -> date.format(sameYear())
    else -> date.format(otherYear())
}
