package com.example.xpensesplitter.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.xpensesplitter.R
import com.example.xpensesplitter.domain.model.Avatar
import com.example.xpensesplitter.domain.model.AvatarColour
import com.example.xpensesplitter.domain.model.AvatarMotif
import com.example.xpensesplitter.domain.model.ThemeMode
import com.example.xpensesplitter.ui.components.Board
import com.example.xpensesplitter.ui.components.OfflineBar
import com.example.xpensesplitter.ui.components.PaintedAvatar
import com.example.xpensesplitter.ui.components.SectionHeader
import com.example.xpensesplitter.ui.components.ShadedText
import com.example.xpensesplitter.ui.components.StatusBarIconsFor
import com.example.xpensesplitter.ui.components.paint
import com.example.xpensesplitter.ui.components.screenGround
import com.example.xpensesplitter.ui.theme.Xpense
import com.example.xpensesplitter.ui.theme.barPaintFor
import com.example.xpensesplitter.ui.components.solidFieldColors
import com.example.xpensesplitter.ui.components.solidOutlinedButtonColors

data class ProfileUiState(
    val name: String = "",
    val email: String? = null,
    val upiId: String = "",
    val avatar: Avatar = Avatar(AvatarColour.PEACOCK, AvatarMotif.INITIAL),
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val nameError: String? = null,
    val upiError: String? = null,
    val canSave: Boolean = false,
    val offline: Boolean = false,
)

/**
 * Profile: a painted avatar (colour and pattern), name, optional UPI ID, theme and sign out.
 * The board at the top repaints live in the chosen colour, so the choice is visible at once.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    state: ProfileUiState,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onNameChange: (String) -> Unit,
    onUpiChange: (String) -> Unit,
    onColour: (AvatarColour) -> Unit,
    onMotif: (AvatarMotif) -> Unit,
    onTheme: (ThemeMode) -> Unit,
    onSave: () -> Unit,
    onSignOut: () -> Unit,
) {
    val paint = Xpense.colors.paint(state.avatar.paint())
    val bar = Xpense.colors.paint(barPaintFor(state.avatar.paint()))
    StatusBarIconsFor(bar.board)
    Scaffold(
        modifier = Modifier.screenGround(),
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            Column {
                TopAppBar(
                    title = { Text(stringResource(R.string.profile_title)) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.back))
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = bar.board,
                        titleContentColor = bar.ink,
                        navigationIconContentColor = bar.ink,
                    ),
                )
                OfflineBar(state.offline)
            }
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState()),
        ) {
            Board(paint) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PaintedAvatar(state.avatar, state.name, 84.dp, Modifier.border(3.dp, paint.ink, CircleShape))
                    Spacer(Modifier.width(18.dp))
                    Column(Modifier.weight(1f)) {
                        ShadedText(
                            state.name.ifBlank { stringResource(R.string.profile_name_placeholder) },
                            Xpense.type.boardTitle,
                            paint,
                        )
                        if (state.email != null) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                state.email,
                                style = MaterialTheme.typography.bodyMedium,
                                color = paint.ink.copy(alpha = 0.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            SectionHeader(stringResource(R.string.profile_picture))
            Text(
                stringResource(R.string.profile_colour),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp).selectableGroup(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                AvatarColour.entries.forEach { colour ->
                    ColourSwatch(colour, selected = colour == state.avatar.colour, onClick = { onColour(colour) })
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                stringResource(R.string.profile_pattern),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            Column(Modifier.padding(horizontal = 8.dp).selectableGroup()) {
                AvatarMotif.entries.chunked(3).forEach { row ->
                    Row(Modifier.fillMaxWidth()) {
                        row.forEach { motif ->
                            MotifOption(
                                avatar = state.avatar.copy(motif = motif),
                                name = state.name,
                                selected = motif == state.avatar.motif,
                                onClick = { onMotif(motif) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            SectionHeader(stringResource(R.string.profile_details))
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = state.name,
                    onValueChange = onNameChange,
                    label = { Text(stringResource(R.string.profile_name)) },
                    singleLine = true,
                    isError = state.nameError != null,
                    supportingText = state.nameError?.let { { Text(it) } },
                    colors = solidFieldColors(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = state.upiId,
                    onValueChange = onUpiChange,
                    label = { Text(stringResource(R.string.profile_upi)) },
                    singleLine = true,
                    isError = state.upiError != null,
                    supportingText = { Text(state.upiError ?: stringResource(R.string.profile_upi_help)) },
                    colors = solidFieldColors(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            SectionHeader(stringResource(R.string.profile_theme))
            val themes = listOf(
                ThemeMode.SYSTEM to stringResource(R.string.theme_system),
                ThemeMode.LIGHT to stringResource(R.string.theme_light),
                ThemeMode.DARK to stringResource(R.string.theme_dark),
            )
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                themes.forEachIndexed { i, (mode, label) ->
                    SegmentedButton(
                        selected = state.theme == mode,
                        onClick = { onTheme(mode) },
                        shape = SegmentedButtonDefaults.itemShape(i, themes.size),
                        colors = SegmentedButtonDefaults.colors(inactiveContainerColor = MaterialTheme.colorScheme.surface),
                    ) { Text(label) }
                }
            }

            Column(
                Modifier.padding(horizontal = 16.dp, vertical = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Button(
                    onClick = onSave,
                    enabled = state.canSave,
                    // Solid when disabled too, so the ground pattern never shows through.
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    Text(stringResource(R.string.profile_save))
                }
                OutlinedButton(onClick = onSignOut, colors = solidOutlinedButtonColors(), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    Text(stringResource(R.string.profile_sign_out))
                }
            }
        }
    }
}

@Composable
private fun ColourSwatch(colour: AvatarColour, selected: Boolean, onClick: () -> Unit) {
    val paint = Xpense.colors.paint(com.example.xpensesplitter.ui.theme.PaintName.valueOf(colour.name))
    val label = stringResource(colourName(colour))
    val ring = MaterialTheme.colorScheme.onSurface
    Box(
        Modifier
            .size(52.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(40.dp)
                .then(if (selected) Modifier.border(3.dp, ring, CircleShape).padding(5.dp) else Modifier)
                .background(paint.board, CircleShape)
                .border(1.dp, paint.accent, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) Icon(Icons.Outlined.Check, contentDescription = null, tint = paint.ink, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun MotifOption(avatar: Avatar, name: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val label = stringResource(motifName(avatar.motif))
    Column(
        modifier
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics(mergeDescendants = true) { }
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val ring = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent
        Box(Modifier.border(3.dp, ring, CircleShape).padding(5.dp)) {
            PaintedAvatar(avatar, name, 56.dp)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

private fun colourName(c: AvatarColour) = when (c) {
    AvatarColour.MARIGOLD -> R.string.colour_marigold
    AvatarColour.PEACOCK -> R.string.colour_peacock
    AvatarColour.RANI -> R.string.colour_rani
    AvatarColour.LEAF -> R.string.colour_leaf
    AvatarColour.SKY -> R.string.colour_sky
    AvatarColour.BRICK -> R.string.colour_brick
}

private fun motifName(m: AvatarMotif) = when (m) {
    AvatarMotif.INITIAL -> R.string.motif_initial
    AvatarMotif.FLOWER -> R.string.motif_flower
    AvatarMotif.SUN -> R.string.motif_sun
    AvatarMotif.STAR -> R.string.motif_star
    AvatarMotif.PAISLEY -> R.string.motif_paisley
    AvatarMotif.MOON -> R.string.motif_moon
}
