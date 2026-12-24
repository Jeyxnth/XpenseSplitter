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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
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
 * A signboard: a flat field of [paint] with a pinstripe set in from the edge.
 * Content is drawn in the paint's ink. Callers pad for the status bar with [topInset].
 */
@Composable
fun Board(
    paint: Paint,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val stripe = with(LocalDensity.current) { 1.5.dp.toPx() }
    val inset = with(LocalDensity.current) { 8.dp.toPx() }
    Box(
        modifier
            .fillMaxWidth()
            .background(paint.board)
            .drawBehind {
                drawRect(
                    color = paint.ink.copy(alpha = 0.30f),
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - inset * 2, size.height - inset * 2),
                    style = Stroke(width = stripe),
                )
            },
    ) {
        CompositionLocalProvider(LocalContentColor provides paint.ink) {
            Column(Modifier.padding(horizontal = 28.dp, vertical = 28.dp), content = content)
        }
    }
}

/** Board lettering: the text, with a solid signwriter's shade 2dp right and down. */
@Composable
fun ShadedText(text: String, style: TextStyle, paint: Paint, modifier: Modifier = Modifier) {
    Box(modifier) {
        Text(
            text = text,
            style = style,
            color = paint.shade,
            modifier = Modifier.offset(x = 2.dp, y = 2.dp).semantics { },
        )
        Text(text = text, style = style, color = paint.ink)
    }
}

/** The painted balance: sentence, figure and context, read by TalkBack as one sentence. */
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
        Text(context, style = MaterialTheme.typography.bodyMedium, color = paint.ink.copy(alpha = 0.8f))
        Spacer(Modifier.height(12.dp))
        Text(sentence, style = MaterialTheme.typography.bodyLarge)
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
                ShadedText(value, figureStyle, paint, Modifier.padding(top = 4.dp))
            }
        }
    }
}

@Composable
fun acrossGroups(count: Int) = pluralStringResource(R.plurals.across_groups, count, count)
