package com.example.xpensesplitter.ui.components

import androidx.compose.ui.unit.IntOffset
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.xpensesplitter.domain.model.Avatar
import com.example.xpensesplitter.ui.theme.BoardFont
import com.example.xpensesplitter.ui.theme.LocalReducedMotion
import com.example.xpensesplitter.ui.theme.Paint
import com.example.xpensesplitter.ui.theme.PaintName
import com.example.xpensesplitter.ui.theme.Xpense
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin

// Lorry-art trim, drawn rather than shipped as images so it fits any board and both themes.

/** Space the frame takes on each side; board content must be padded at least this much. */
val LorryFrameInset = 30.dp

/**
 * A painted lorry frame: a band in the shade colour filled with accent teeth, flower rosettes
 * at the corners and a dotted trim inside. Purely decorative; it carries no meaning.
 */
fun Modifier.lorryFrame(paint: Paint): Modifier = drawWithCache {
    val d = density
    val o = 6f * d
    val b = 12f * d
    val w = size.width
    val h = size.height

    val teeth = Path()
    fun side(len: Float, tooth: (start: Float, step: Float) -> Unit) {
        val n = max(1f, floor(len / b))
        val step = len / n
        var i = 0
        while (i < n.toInt()) { tooth(i * step, step); i++ }
    }
    val runX = w - 2 * (o + b)
    val runY = h - 2 * (o + b)
    side(runX) { s, st ->
        val x = o + b + s
        teeth.moveTo(x, o); teeth.lineTo(x + st, o); teeth.lineTo(x + st / 2, o + b); teeth.close()
        teeth.moveTo(x, h - o); teeth.lineTo(x + st, h - o); teeth.lineTo(x + st / 2, h - o - b); teeth.close()
    }
    side(runY) { s, st ->
        val y = o + b + s
        teeth.moveTo(o, y); teeth.lineTo(o, y + st); teeth.lineTo(o + b, y + st / 2); teeth.close()
        teeth.moveTo(w - o, y); teeth.lineTo(w - o, y + st); teeth.lineTo(w - o - b, y + st / 2); teeth.close()
    }

    // Dotted trim inside the band.
    val t = o + b + 7f * d
    val gap = 7f * d
    val dots = buildList {
        var x = t
        while (x <= w - t) { add(Offset(x, t)); add(Offset(x, h - t)); x += gap }
        var y = t + gap
        while (y < h - t) { add(Offset(t, y)); add(Offset(w - t, y)); y += gap }
    }

    val corners = listOf(
        Offset(o + b / 2, o + b / 2), Offset(w - o - b / 2, o + b / 2),
        Offset(o + b / 2, h - o - b / 2), Offset(w - o - b / 2, h - o - b / 2),
    )
    val bandRect = Rect(o + b / 2, o + b / 2, w - o - b / 2, h - o - b / 2)

    onDrawBehind {
        drawRect(paint.shade, topLeft = bandRect.topLeft, size = bandRect.size, style = Stroke(b))
        drawPath(teeth, paint.accent)
        drawRect(paint.accent, topLeft = Offset(o, o), size = Size(w - 2 * o, h - 2 * o), style = Stroke(1.2f * d))
        drawRect(
            paint.accent, topLeft = Offset(o + b, o + b), size = Size(w - 2 * (o + b), h - 2 * (o + b)),
            style = Stroke(1.2f * d),
        )
        drawPoints(dots, PointMode.Points, paint.ink.copy(alpha = 0.5f), strokeWidth = 2.6f * d, cap = StrokeCap.Round)
        corners.forEach { rosette(it, 11.5f * d, paint) }
    }
}

/** An eight-petal flower in accent and ink on a disc of board paint. */
private fun DrawScope.rosette(c: Offset, r: Float, paint: Paint) {
    drawCircle(paint.board, r, c)
    drawCircle(paint.accent, r, c, style = Stroke(1.2f * density))
    for (k in 0 until 8) {
        rotate(k * 45f, pivot = c) {
            drawOval(
                color = if (k % 2 == 0) paint.accent else paint.ink,
                topLeft = Offset(c.x - r * 0.2f, c.y - r * 0.86f),
                size = Size(r * 0.4f, r * 0.68f),
            )
        }
    }
    drawCircle(paint.shade, r * 0.26f, c)
    drawCircle(paint.ink, r * 0.11f, c)
}

/**
 * The bumper fringe that hangs under a board: a strip of board paint with little
 * chains and drops, the way lorries trail them. Decorative and hidden from TalkBack.
 */
@Composable
fun LorryFringe(paint: Paint, modifier: Modifier = Modifier) {
    val dark = Xpense.colors.isDark
    Canvas(modifier.fillMaxWidth().height(20.dp).clearAndSetSemantics { }) {
        val d = density
        drawRect(paint.board, size = Size(size.width, 4f * d))
        drawRect(paint.accent, topLeft = Offset(0f, 4f * d), size = Size(size.width, 1.2f * d))
        val spacing = 18f * d
        val n = floor(size.width / spacing).toInt()
        val start = (size.width - (n - 1) * spacing) / 2
        for (i in 0 until n) {
            val x = start + i * spacing
            val long = i % 2 == 0
            val drop = if (long) 13.5f * d else 10f * d
            drawLine(paint.accent, Offset(x, 5f * d), Offset(x, drop - 2.5f * d), strokeWidth = 1.2f * d)
            val fill = if (long) paint.accent else if (dark) paint.ink else paint.board
            val tear = Path().apply {
                moveTo(x, drop - 4f * d)
                lineTo(x + 2.6f * d, drop)
                lineTo(x - 2.6f * d, drop)
                close()
            }
            drawPath(tear, fill)
            drawCircle(fill, 2.9f * d, Offset(x, drop + 0.8f * d))
        }
    }
}

/**
 * A painted plaque button: cut corners, pinstripe, shaded board lettering and a hard
 * painted shadow. Pressing pushes the plaque into its shadow, so feedback is physical.
 */
@Composable
fun PlaqueButton(
    text: String,
    icon: ImageVector,
    paint: Paint,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val reduced = LocalReducedMotion.current
    val push by animateDpAsState(
        targetValue = if (pressed) 3.dp else 0.dp,
        animationSpec = if (reduced) snap() else tween(if (pressed) 60 else 140),
        label = "plaque press",
    )
    val shape = CutCornerShape(12.dp)
    // A hard black shadow; the paint's own shade can be blue or teal.
    val shadow = if (Xpense.colors.isDark) Color.Black else Color(0xFF1B1600)
    Box(
        modifier
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .semantics(mergeDescendants = true) { role = Role.Button; contentDescription = text },
    ) {
        Row(
            Modifier
                .offset { IntOffset(push.roundToPx(), push.roundToPx()) }
                .drawWithCache {
                    // The shadow stays put while the plaque moves into it.
                    val outline = shape.createOutline(size, layoutDirection, this)
                    val gap = (4.dp - push).toPx()
                    onDrawBehind { translate(gap, gap) { drawOutline(outline, shadow) } }
                }
                .background(paint.board, shape)
                .drawWithCache {
                    val inset = 4f * density
                    val outline = shape.createOutline(
                        Size(size.width - inset * 2, size.height - inset * 2), layoutDirection, this,
                    )
                    onDrawBehind {
                        translate(inset, inset) {
                            drawOutline(outline, paint.accent, style = Stroke(1.5f * density))
                        }
                    }
                }
                .heightIn(min = 58.dp)
                .padding(start = 18.dp, end = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = paint.ink, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(10.dp))
            KeylineText(text, Xpense.type.plaque, paint.ink, Modifier.padding(top = 2.dp))
        }
    }
}

/**
 * A faint block-print ground: small four-petal flowers in a half-drop repeat.
 * Kept at a few percent of the text colour so it never competes with content.
 */
fun Modifier.paintedGround(color: Color): Modifier = drawWithCache {
    val d = density
    val tile = 44f * d
    val petal = 2.1f * d
    val reach = 3.1f * d
    val path = Path()
    var row = 0
    var y = tile / 2
    while (y < size.height + tile) {
        var x = if (row % 2 == 0) tile / 2 else 0f
        while (x < size.width + tile) {
            path.addOval(Rect(Offset(x, y - reach), petal))
            path.addOval(Rect(Offset(x, y + reach), petal))
            path.addOval(Rect(Offset(x - reach, y), petal))
            path.addOval(Rect(Offset(x + reach, y), petal))
            x += tile
        }
        y += tile * 0.866f
        row++
    }
    onDrawBehind { drawPath(path, color) }
}

fun Avatar.paint(): PaintName = PaintName.valueOf(colour.name)

/** An avatar: the person's initial in board lettering on a disc of their colour, with a pinstripe ring. */
@Composable
fun PaintedAvatar(avatar: Avatar, name: String, size: Dp, modifier: Modifier = Modifier) {
    val paint = Xpense.colors.paint(avatar.paint())
    val letterSize = with(LocalDensity.current) { (size * 0.56f).toSp() }
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(paint.board)
            .drawWithCache {
                val c = Offset(this.size.width / 2, this.size.height / 2)
                val r = this.size.minDimension / 2
                onDrawBehind { drawCircle(paint.accent, r * 0.86f, c, style = Stroke(r * 0.07f)) }
            }
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = name.trim().firstOrNull()?.uppercase() ?: "·",
            style = Xpense.type.boardTitle.copy(
                fontFamily = BoardFont, fontWeight = FontWeight.SemiBold,
                fontSize = letterSize, lineHeight = letterSize,
            ),
            color = paint.ink,
            modifier = Modifier.padding(top = size * 0.06f),
        )
    }
}

/** The app's name in Rozha One, shaded like the board lettering. */
@Composable
fun Wordmark(text: String, paint: Paint, modifier: Modifier = Modifier) {
    // Solid lettering: Rozha's hairline serifs blur under any drop shadow at this size.
    Text(text, style = Xpense.type.wordmark, color = paint.ink, modifier = modifier, maxLines = 1)
}

/**
 * Signwriter's keyline: the letters filled in [ink] with a thin outline in a contrasting
 * colour drawn underneath. The outline hugs the letters, so nothing looks offset or doubled.
 */
@Composable
fun KeylineText(text: String, style: TextStyle, ink: Color, modifier: Modifier = Modifier) {
    val line = if (ink.luminance() < 0.5f) Color(0xFFFFF6DC) else Color(0xFF1B1600)
    val width = with(LocalDensity.current) { 3.dp.toPx() }
    Box(modifier) {
        Text(
            text,
            style = style.copy(drawStyle = androidx.compose.ui.graphics.drawscope.Stroke(width = width, join = androidx.compose.ui.graphics.StrokeJoin.Round)),
            color = line,
            modifier = Modifier.clearAndSetSemantics { },
        )
        Text(text, style = style, color = ink)
    }
}

/** The screen ground: background colour with the faint block-print repeat on top. */
@Composable
fun Modifier.screenGround(): Modifier {
    val bg = androidx.compose.material3.MaterialTheme.colorScheme.background
    val ink = androidx.compose.material3.MaterialTheme.colorScheme.onBackground
    val alpha = if (Xpense.colors.isDark) 0.07f else 0.055f
    return this.background(bg).paintedGround(ink.copy(alpha = alpha))
}

/** Text fields get a solid fill so the ground pattern never shows inside them. */
@Composable
fun solidFieldColors() = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
    focusedContainerColor = androidx.compose.material3.MaterialTheme.colorScheme.surface,
    unfocusedContainerColor = androidx.compose.material3.MaterialTheme.colorScheme.surface,
    errorContainerColor = androidx.compose.material3.MaterialTheme.colorScheme.surface,
    disabledContainerColor = androidx.compose.material3.MaterialTheme.colorScheme.surface,
)

/** Outlined buttons get a solid fill for the same reason. */
@Composable
fun solidOutlinedButtonColors() = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
    containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surface,
)
