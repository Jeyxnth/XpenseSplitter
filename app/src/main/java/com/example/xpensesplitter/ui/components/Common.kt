package com.example.xpensesplitter.ui.components

import androidx.compose.ui.unit.IntOffset
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.xpensesplitter.R
import com.example.xpensesplitter.domain.Money
import com.example.xpensesplitter.ui.theme.LocalReducedMotion
import com.example.xpensesplitter.ui.theme.Paint
import com.example.xpensesplitter.ui.theme.Xpense
import kotlin.math.abs
import android.app.Activity
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/** "you're owed ₹600" / "you owe ₹300" / "settled", in the matching state ink. */
@Composable
fun BalanceWords(balancePaise: Long, modifier: Modifier = Modifier, textAlign: TextAlign = TextAlign.End) {
    val amount = Money.format(abs(balancePaise))
    val (text, color) = when {
        balancePaise > 0 -> stringResource(R.string.row_owed, amount) to Xpense.colors.owed
        balancePaise < 0 -> stringResource(R.string.row_owe, amount) to Xpense.colors.owing
        else -> stringResource(R.string.row_settled) to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Text(text, style = Xpense.type.amountRow, color = color, textAlign = textAlign, modifier = modifier)
}

/** A group's paint chip with its first letter. Decorative: the row names the group. */
@Composable
fun PaintChip(name: String, paint: Paint, modifier: Modifier = Modifier, size: Int = 40) {
    Box(
        modifier
            .size(size.dp)
            .background(paint.board, androidx.compose.foundation.shape.RoundedCornerShape((size * 0.32f).dp))
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        // The letter is decorative and sits in a fixed box, so it does not follow font scale.
        val letterSize = with(LocalDensity.current) { (size * 0.5f).dp.toSp() }
        Text(
            text = name.trim().firstOrNull()?.uppercase() ?: "·",
            style = Xpense.type.boardTitle.copy(fontSize = letterSize, lineHeight = letterSize),
            color = paint.ink,
        )
    }
}

@Composable
fun OfflineBar(offline: Boolean) {
    val reduced = LocalReducedMotion.current
    AnimatedVisibility(
        visible = offline,
        enter = expandVertically(tween(if (reduced) 0 else 150)),
        exit = shrinkVertically(tween(if (reduced) 0 else 150)),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 32.dp)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.CloudOff, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.offline_bar), style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
fun NotSyncedMark(modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(
            Icons.Outlined.Sync,
            contentDescription = null,
            modifier = Modifier.size(12.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(4.dp))
        Text(
            stringResource(R.string.not_synced),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 10.dp)
            .semantics { heading() },
    )
}

@Composable
fun EmptyState(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    primaryLabel: String? = null,
    onPrimary: () -> Unit = {},
    secondaryLabel: String? = null,
    onSecondary: () -> Unit = {},
) {
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 32.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        Spacer(Modifier.size(4.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (primaryLabel != null || secondaryLabel != null) {
            Spacer(Modifier.size(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (primaryLabel != null) Button(onClick = onPrimary) { Text(primaryLabel) }
                if (secondaryLabel != null) OutlinedButton(onClick = onSecondary, colors = solidOutlinedButtonColors()) { Text(secondaryLabel) }
            }
        }
    }
}

/** Placeholder block for loading rows; no shimmer, which would compete with real content. */
@Composable
fun SkeletonLine(widthFraction: Float, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.surfaceContainerHigh) {
    Box(
        modifier
            .fillMaxWidth(widthFraction)
            .heightIn(min = 14.dp)
            .background(color, RoundedCornerShape(4.dp)),
    )
}

/**
 * Keeps the status bar icons readable over whatever colour sits behind them
 * (a light or dark board, or the scrolled surface).
 */
@Composable
fun StatusBarIconsFor(background: Color) {
    val view = LocalView.current
    if (view.isInEditMode) return
    val lightIcons = background.luminance() < 0.5f
    DisposableEffect(lightIcons) {
        val window = (view.context as? Activity)?.window
        if (window != null) {
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !lightIcons
        }
        onDispose { }
    }
}

/**
 * A row that leaves or comes back (deleted, restored with Undo, a payment confirmed) fades
 * over 150ms while the rows around it slide to close or open the gap. Instant when the person
 * turned animations off.
 */
@Composable
fun Modifier.rowMotion(scope: LazyItemScope): Modifier = with(scope) {
    if (LocalReducedMotion.current) {
        this@rowMotion.animateItem(fadeInSpec = null, placementSpec = null, fadeOutSpec = null)
    } else {
        this@rowMotion.animateItem(
            fadeInSpec = tween(150),
            placementSpec = spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntOffset.VisibilityThreshold),
            fadeOutSpec = tween(150),
        )
    }
}

/** "Today", "Mon 21 Dec": a small label above a day's rows. */
@Composable
fun DateHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp)
            .semantics { heading() },
    )
}
