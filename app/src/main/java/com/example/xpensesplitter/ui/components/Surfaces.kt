package com.example.xpensesplitter.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.xpensesplitter.domain.model.Avatar
import com.example.xpensesplitter.ui.theme.LocalReducedMotion
import com.example.xpensesplitter.ui.theme.Paint
import com.example.xpensesplitter.ui.theme.PaintName
import com.example.xpensesplitter.ui.theme.TextFont
import com.example.xpensesplitter.ui.theme.Xpense

/**
 * The main action pill: 56dp tall, full radius. With no [paint] it uses the primary colours;
 * with one (on a hero card) it inverts the card's colours. Pressing scales it to 0.96.
 */
@Composable
fun PlaqueButton(
    text: String,
    icon: ImageVector,
    paint: Paint?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val reduced = LocalReducedMotion.current
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = if (reduced) snap() else tween(if (pressed) 80 else 160),
        label = "pill press",
    )
    val container = paint?.ink ?: MaterialTheme.colorScheme.primary
    val content = paint?.board ?: MaterialTheme.colorScheme.onPrimary
    Row(
        modifier
            .scale(scale)
            .clip(CircleShape)
            .background(container)
            .clickable(interactionSource = interaction, onClick = onClick)
            .semantics(mergeDescendants = true) { role = Role.Button; contentDescription = text }
            .heightIn(min = 56.dp)
            .padding(start = 20.dp, end = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, style = Xpense.type.plaque, color = content, maxLines = 1)
    }
}

/** A white rounded card that holds rows; dividers between rows come from [CardDivider]. */
@Composable
fun ListCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surface),
        content = content,
    )
}

@Composable
fun CardDivider(inset: Dp = 72.dp) {
    HorizontalDivider(Modifier.padding(start = inset), color = MaterialTheme.colorScheme.outlineVariant)
}

fun Avatar.paint(): PaintName = PaintName.valueOf(colour.name)

/** An avatar: the person's initial on a circle of their tint. */
@Composable
fun PaintedAvatar(avatar: Avatar, name: String, size: Dp, modifier: Modifier = Modifier) {
    val paint = Xpense.colors.paint(avatar.paint())
    val letterSize = with(LocalDensity.current) { (size * 0.44f).toSp() }
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(paint.board)
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = name.trim().firstOrNull()?.uppercase() ?: "·",
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = TextFont, fontWeight = FontWeight.Bold, fontSize = letterSize, lineHeight = letterSize,
            ),
            color = paint.ink,
        )
    }
}

/** The app's name, set in the display face. */
@Composable
fun Wordmark(text: String, paint: Paint, modifier: Modifier = Modifier) {
    Text(text, style = Xpense.type.wordmark, color = paint.ink, modifier = modifier, maxLines = 1)
}

/** The screen ground: a flat background colour. */
@Composable
fun Modifier.screenGround(): Modifier = this.background(MaterialTheme.colorScheme.background)

/** Fields sit on the card colour with rounded corners. */
@Composable
fun solidFieldColors() = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.colorScheme.surface,
    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
    errorContainerColor = MaterialTheme.colorScheme.surface,
    disabledContainerColor = MaterialTheme.colorScheme.surface,
    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
    focusedBorderColor = MaterialTheme.colorScheme.onSurface,
)

/** Outlined buttons sit on the card colour too. */
@Composable
fun solidOutlinedButtonColors() = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
    containerColor = MaterialTheme.colorScheme.surface,
    contentColor = MaterialTheme.colorScheme.onSurface,
)

/** A tinted circle holding an icon, for activity rows and empty states. */
@Composable
fun IconDisc(icon: ImageVector, paint: Paint, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    Box(
        modifier.size(size).clip(CircleShape).background(paint.board).clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = paint.ink, modifier = Modifier.size(size * 0.5f))
    }
}

