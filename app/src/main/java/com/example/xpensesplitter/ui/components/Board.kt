package com.example.xpensesplitter.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.example.xpensesplitter.R
import com.example.xpensesplitter.domain.Money
import com.example.xpensesplitter.ui.theme.LocalReducedMotion
import com.example.xpensesplitter.ui.theme.Paint
import com.example.xpensesplitter.ui.theme.Xpense
import kotlin.math.abs

/**
 * A hero card: a 28dp rounded card in [paint], inset from the screen edges. Content is drawn
 * in the paint's ink.
 */
@Composable
fun Board(
    paint: Paint,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        CompositionLocalProvider(LocalContentColor provides paint.ink) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(paint.board)
                    .padding(horizontal = 24.dp, vertical = 22.dp),
                content = content,
            )
        }
    }
}

/** Card lettering in the paint's ink. [shade] is accepted for older callers and ignored. */
@Composable
fun ShadedText(
    text: String,
    style: TextStyle,
    paint: Paint,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") shade: androidx.compose.ui.graphics.Color = paint.shade,
) {
    Text(text = text, style = style, color = paint.ink, modifier = modifier)
}

/** The balance: sentence, figure and context, read by TalkBack as one sentence. */
@Composable
fun BalanceBoardContent(
    balancePaise: Long,
    context: String,
    paint: Paint,
    title: String? = null,
) {
    val sentence = when {
        balancePaise > 0 -> stringResource(R.string.board_owed)
        balancePaise < 0 -> stringResource(R.string.board_owe)
        else -> stringResource(R.string.board_settled)
    }
    val amount = Money.format(abs(balancePaise))
    val spoken = when {
        balancePaise > 0 -> stringResource(R.string.cd_board_owed, amount, context)
        balancePaise < 0 -> stringResource(R.string.cd_board_owe, amount, context)
        else -> stringResource(R.string.cd_board_settled, context)
    }
    val fontScale = LocalDensity.current.fontScale
    val figureStyle = if (fontScale >= 1.5f) Xpense.type.boardFigureSmall else Xpense.type.boardFigure
    val reduced = LocalReducedMotion.current

    Column(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = spoken; heading() }) {
        if (title != null) {
            ShadedText(title, Xpense.type.boardTitle, paint)
            Spacer(Modifier.height(4.dp))
        }
        Text(context, style = MaterialTheme.typography.labelLarge, color = paint.shade)
        Spacer(Modifier.height(14.dp))
        Text(sentence, style = MaterialTheme.typography.bodyLarge, color = paint.shade)
        if (balancePaise != 0L) {
            AnimatedContent(
                targetState = amount,
                transitionSpec = {
                    if (reduced) {
                        fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                    } else {
                        (slideInVertically(tween(180)) { it / 6 } + fadeIn(tween(180))) togetherWith
                            (slideOutVertically(tween(180)) { -it / 6 } + fadeOut(tween(120)))
                    }
                },
                label = "board figure",
            ) { value ->
                ShadedText(value, figureStyle, paint, Modifier.padding(top = 2.dp))
            }
        }
    }
}

@Composable
fun acrossGroups(count: Int) = pluralStringResource(R.plurals.across_groups, count, count)
