package com.example.xpensesplitter.ui.settle

import com.example.xpensesplitter.domain.GroupShare
import com.example.xpensesplitter.domain.PersonBalance
import com.example.xpensesplitter.domain.Reminders
import com.example.xpensesplitter.ui.components.sendReminder
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.xpensesplitter.R
import com.example.xpensesplitter.domain.Money
import com.example.xpensesplitter.ui.components.Board
import com.example.xpensesplitter.ui.components.OfflineBar
import com.example.xpensesplitter.ui.components.PaintedAvatar
import com.example.xpensesplitter.ui.components.PlaqueButton
import com.example.xpensesplitter.ui.components.SectionHeader
import com.example.xpensesplitter.ui.components.ShadedText
import com.example.xpensesplitter.ui.components.StatusBarIconsFor
import com.example.xpensesplitter.ui.components.rememberQrBitmap
import com.example.xpensesplitter.ui.components.screenGround
import com.example.xpensesplitter.ui.components.solidFieldColors
import com.example.xpensesplitter.ui.components.solidOutlinedButtonColors
import com.example.xpensesplitter.ui.theme.PaintName
import com.example.xpensesplitter.ui.theme.Xpense
import com.example.xpensesplitter.ui.theme.paintNameFor
import kotlinx.coroutines.launch

/**
 * Wires the Settle up screen to its ViewModel and to the phone: opening UPI apps,
 * the clipboard, and asking "did it go through?" when the user comes back.
 */
@Composable
fun SettleUpRoute(
    groupId: String,
    otherUid: String,
    onBack: () -> Unit,
    onRecorded: (SettleEvent.Recorded) -> Unit,
) {
    val vm = hiltViewModel<SettleUpViewModel, SettleUpViewModel.Factory>(
        creationCallback = { it.create(groupId, otherUid) },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val copied = stringResource(R.string.settle_copied)
    val chooserTitle = stringResource(R.string.settle_chooser)
    val remindTitle = stringResource(R.string.remind_chooser)
    val payApps = remember { context.payApps() }

    // Ask only after the UPI app actually took over the screen (our activity stopped), so
    // backing out of the app picker doesn't raise the question.
    var awaitingUpi by rememberSaveable { mutableStateOf(false) }
    var leftForUpi by rememberSaveable { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val currentAwaiting by rememberUpdatedState(awaitingUpi)
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> if (currentAwaiting) leftForUpi = true
                Lifecycle.Event.ON_RESUME -> if (currentAwaiting) {
                    awaitingUpi = false
                    if (leftForUpi) vm.onReturnedFromUpi()
                    leftForUpi = false
                }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(vm) {
        vm.events.collect {
            if (it is SettleEvent.Recorded) {
                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                onRecorded(it)
            }
        }
    }

    SettleUpScreen(
        state = vm.amountField?.let { state.copy(amountText = it) } ?: state,
        snackbar = snackbar,
        payApps = payApps,
        onBack = onBack,
        onAmountChange = vm::onAmountChange,
        onPay = { otherApp ->
            val link = state.upiLink
            if (vm.validate() && link != null) {
                awaitingUpi = true
                leftForUpi = false
                // Google Pay first; any UPI app when it isn't installed or the person asks for another.
                val intent = if (payApps.googlePay && !otherApp) googlePayIntent(link) else upiChooserIntent(link, chooserTitle)
                context.startActivity(intent)
            }
        },
        onOpenGooglePay = {
            val intent = context.googlePayHomeIntent()
            if (vm.validate() && intent != null) {
                awaitingUpi = true
                leftForUpi = false
                context.startActivity(intent)
            }
        },
        onCopyUpi = { id ->
            val clipboard = context.getSystemService(ClipboardManager::class.java)
            clipboard.setPrimaryClip(ClipData.newPlainText("UPI ID", id))
            // Android 13+ shows its own copied confirmation.
            if (Build.VERSION.SDK_INT < 33) scope.launch { snackbar.showSnackbar(copied) }
        },
        onShowQr = vm::validate,
        onRemind = {
            val owed = state.remainingPaise
            val person = PersonBalance(state.otherUid, state.otherName, state.otherAvatar, null, owed, listOf(GroupShare(state.groupId, state.groupName, owed)))
            sendReminder(context, Reminders.message(state.otherName, person, state.myUpiId), remindTitle)
        },
        onRecordOtherWay = vm::onRecordOtherWay,
        onConfirm = vm::onConfirm,
        onDismissConfirm = vm::onDismissConfirm,
    )
}

/**
 * Settle up between me and one other person. When I pay and they have a UPI ID, "Pay with
 * UPI" opens any UPI app with the payee and amount filled in. Nothing is recorded until the
 * user confirms the payment went through.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettleUpScreen(
    state: SettleUpUiState,
    snackbar: SnackbarHostState,
    payApps: PayApps,
    onBack: () -> Unit,
    onAmountChange: (String) -> Unit,
    /** Opens the payment link: in Google Pay, or with [otherApp] in any UPI app the person picks. */
    onPay: (otherApp: Boolean) -> Unit,
    /** Opens Google Pay's home screen, when the other person has no UPI ID. */
    onOpenGooglePay: () -> Unit,
    onCopyUpi: (String) -> Unit,
    /** Returns false when the amount is not valid yet, so the QR isn't shown. */
    onShowQr: () -> Boolean,
    onRemind: () -> Unit,
    onRecordOtherWay: () -> Unit,
    onConfirm: () -> Unit,
    onDismissConfirm: () -> Unit,
    initialShowQr: Boolean = false,
) {
    val paint = Xpense.colors.paint(paintNameFor(state.groupId))
    val bar = Xpense.colors.bar
    StatusBarIconsFor(bar.board)
    var showQr by rememberSaveable { mutableStateOf(initialShowQr) }
    val iPay = state.direction == SettleDirection.I_PAY

    Scaffold(
        modifier = Modifier.screenGround(),
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            Column {
                TopAppBar(
                    title = { Text(stringResource(R.string.settle_title)) },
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
        if (state.loading) return@Scaffold
        if (state.unavailable) {
            Text(
                stringResource(R.string.settle_unavailable),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(padding).padding(24.dp),
            )
            return@Scaffold
        }
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding(),
        ) {
            SettleBoard(state, paint)

            Column(Modifier.padding(horizontal = 16.dp)) {
                Spacer(Modifier.height(20.dp))
                AmountField(state, onAmountChange)
                if (state.pendingPaise > 0) {
                    Spacer(Modifier.height(12.dp))
                    Note(stringResource(R.string.settle_pending_note, Money.format(state.pendingPaise), state.otherName))
                }
                Spacer(Modifier.height(20.dp))

                val upiId = state.payeeUpiId
                when {
                    !iPay -> {
                        Text(stringResource(R.string.settle_received_help), style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = onRecordOtherWay, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                            Text(stringResource(R.string.settle_record_received, state.otherName))
                        }
                        if (state.remainingPaise > 0) {
                            Spacer(Modifier.height(12.dp))
                            OutlinedButton(
                                onClick = onRemind,
                                colors = solidOutlinedButtonColors(),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            ) { Text(stringResource(R.string.remind_whatsapp)) }
                        }
                    }
                    upiId == null -> {
                        if (payApps.googlePay) {
                            PlaqueButton(
                                text = stringResource(R.string.settle_open_gpay),
                                icon = Icons.Outlined.Send,
                                paint = null,
                                onClick = onOpenGooglePay,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                stringResource(R.string.settle_open_gpay_help, state.otherName),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            Note(stringResource(R.string.settle_no_upi_id, state.otherName))
                        }
                    }
                    else -> {
                        if (payApps.anyUpi) {
                            PlaqueButton(
                                text = stringResource(if (payApps.googlePay) R.string.settle_pay_gpay else R.string.settle_pay_upi),
                                icon = Icons.Outlined.Send,
                                paint = null,
                                onClick = { onPay(false) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                stringResource(if (payApps.googlePay) R.string.settle_pay_gpay_help else R.string.settle_pay_help, state.otherName),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (payApps.googlePay && payApps.otherUpi) {
                                TextButton(onClick = { onPay(true) }, modifier = Modifier.heightIn(min = 48.dp)) {
                                    Text(stringResource(R.string.settle_pay_other_app))
                                }
                            }
                        } else {
                            Note(stringResource(R.string.settle_no_upi_app, state.otherName))
                        }
                        Spacer(Modifier.height(16.dp))
                        // Side by side while both labels fit on one line; stacked at large text sizes.
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            maxItemsInEachRow = if (LocalDensity.current.fontScale > 1.3f) 1 else 2,
                        ) {
                            OutlinedButton(
                                onClick = { onCopyUpi(upiId) },
                                colors = solidOutlinedButtonColors(),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            ) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.settle_copy_upi))
                            }
                            OutlinedButton(
                                onClick = { if (onShowQr()) showQr = true },
                                colors = solidOutlinedButtonColors(),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            ) {
                                Icon(Icons.Outlined.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.settle_show_qr))
                            }
                        }
                    }
                }

                if (iPay) {
                    SectionHeader(stringResource(R.string.settle_other_way_header), Modifier.padding(top = 16.dp).offset(x = (-16).dp))
                    Text(
                        stringResource(R.string.settle_other_way_help),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = onRecordOtherWay,
                        colors = solidOutlinedButtonColors(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) { Text(stringResource(R.string.settle_record_paid)) }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    val link = state.upiLink
    if (showQr && link != null) {
        QrDialog(link, state, onDismiss = { showQr = false })
    }
    state.confirm?.let { kind ->
        ConfirmDialog(kind, state, onConfirm, onDismissConfirm)
    }
}

@Composable
private fun SettleBoard(state: SettleUpUiState, paint: com.example.xpensesplitter.ui.theme.Paint) {
    val iPay = state.direction == SettleDirection.I_PAY
    val sentence = if (iPay) stringResource(R.string.settle_you_pay, state.otherName)
    else stringResource(R.string.settle_they_pay, state.otherName)
    val amount = Money.format(state.boardPaise)
    val spoken = if (state.boardPaise > 0) "$sentence $amount" else sentence
    Board(paint) {
        Column(Modifier.clearAndSetSemantics { contentDescription = spoken; heading() }) {
            Text(state.groupName, style = MaterialTheme.typography.bodyMedium, color = paint.ink.copy(alpha = 0.8f))
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                PaintedAvatar(state.otherAvatar, state.otherName, 40.dp, Modifier.border(2.dp, paint.ink, CircleShape))
                Spacer(Modifier.width(12.dp))
                Text(sentence, style = MaterialTheme.typography.bodyLarge)
            }
            if (state.boardPaise > 0) {
                ShadedText(amount, Xpense.type.boardFigure, paint, Modifier.padding(top = 8.dp))
            } else {
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.settle_nothing_owed), style = MaterialTheme.typography.bodyLarge)
            }
            state.payeeUpiId?.let {
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.settle_to_upi, it), style = MaterialTheme.typography.bodyMedium, color = paint.ink.copy(alpha = 0.8f))
            }
        }
    }
}

@Composable
private fun AmountField(state: SettleUpUiState, onAmountChange: (String) -> Unit) {
    val owed = Money.format(state.owedPaise)
    val help = when {
        state.owedPaise == 0L -> null
        state.direction == SettleDirection.I_PAY -> stringResource(R.string.settle_owe_total, state.otherName, owed)
        else -> stringResource(R.string.settle_owed_total, state.otherName, owed)
    }
    val error = when (state.amountError) {
        AmountError.EMPTY -> stringResource(R.string.settle_amount_empty)
        AmountError.ZERO -> stringResource(R.string.settle_amount_zero)
        AmountError.INVALID -> stringResource(R.string.settle_amount_invalid)
        null -> null
    }
    OutlinedTextField(
        value = state.amountText,
        onValueChange = onAmountChange,
        label = { Text(stringResource(R.string.settle_amount_label)) },
        prefix = { Text("₹ ") },
        singleLine = true,
        isError = error != null,
        supportingText = (error ?: help)?.let { { Text(it) } },
        textStyle = Xpense.type.amountRow.copy(fontSize = MaterialTheme.typography.titleLarge.fontSize),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(),
        colors = solidFieldColors(),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** A calm explanation in a solid panel: no warning colours, nothing to feel bad about. */
@Composable
private fun Note(text: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(12.dp))
            .padding(16.dp),
    ) {
        Icon(Icons.Outlined.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun QrDialog(link: String, state: SettleUpUiState, onDismiss: () -> Unit) {
    val amount = Money.format(state.amountPaise ?: 0)
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(24.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                stringResource(R.string.settle_qr_title, state.otherName, amount),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(Modifier.height(16.dp))
            Image(
                bitmap = rememberQrBitmap(link),
                contentDescription = stringResource(R.string.cd_settle_qr, state.otherName, amount),
                filterQuality = FilterQuality.None,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(240.dp)
                    .background(Color.White, RoundedCornerShape(8.dp)),
            )
            Spacer(Modifier.height(12.dp))
            state.payeeUpiId?.let { Text(it, style = Xpense.type.amountRow) }
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.settle_qr_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text(stringResource(R.string.settle_close)) }
        }
    }
}

@Composable
private fun ConfirmDialog(kind: ConfirmKind, state: SettleUpUiState, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val amount = Money.format(state.amountPaise ?: 0)
    val (title, body, yes) = when (kind) {
        ConfirmKind.AFTER_UPI -> Triple(
            stringResource(R.string.settle_confirm_upi_title),
            stringResource(R.string.settle_confirm_upi_body, state.otherName, amount) + "\n\n" +
                stringResource(R.string.settle_confirm_waits, state.otherName),
            stringResource(R.string.settle_confirm_yes_paid),
        )
        ConfirmKind.PAID_OTHER_WAY -> Triple(
            stringResource(R.string.settle_confirm_title),
            stringResource(R.string.settle_confirm_paid_body, state.otherName, amount) + " " +
                stringResource(R.string.settle_confirm_waits, state.otherName),
            stringResource(R.string.settle_confirm_record),
        )
        ConfirmKind.RECEIVED -> Triple(
            stringResource(R.string.settle_confirm_title),
            stringResource(R.string.settle_confirm_received_body, state.otherName, amount),
            stringResource(R.string.settle_confirm_record),
        )
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(yes) } },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(if (kind == ConfirmKind.AFTER_UPI) R.string.settle_confirm_not_yet else R.string.settle_cancel))
            }
        },
    )
}
