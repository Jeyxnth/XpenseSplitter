package com.example.xpensesplitter.ui.invite

import com.example.xpensesplitter.ui.components.LocalAppSnackbar
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.xpensesplitter.R
import com.example.xpensesplitter.ui.components.Board
import com.example.xpensesplitter.ui.components.PlaqueButton
import com.example.xpensesplitter.ui.components.ShadedText
import com.example.xpensesplitter.ui.components.StatusBarIconsFor
import com.example.xpensesplitter.ui.components.rememberQrBitmap
import com.example.xpensesplitter.ui.components.screenGround
import com.example.xpensesplitter.ui.components.solidFieldColors
import com.example.xpensesplitter.ui.components.solidOutlinedButtonColors
import com.example.xpensesplitter.ui.theme.Xpense
import com.example.xpensesplitter.ui.theme.paintNameFor
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BlackBar(title: Int, onBack: () -> Unit) {
    val bar = Xpense.colors.bar
    StatusBarIconsFor(bar.board)
    TopAppBar(
        title = { Text(stringResource(title)) },
        navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back)) } },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = bar.board,
            titleContentColor = bar.ink,
            navigationIconContentColor = bar.ink,
        ),
    )
}

// ---------------------------------------------------------------- Invite

@Composable
fun InviteRoute(groupId: String, onBack: () -> Unit) {
    val vm = hiltViewModel<InviteViewModel, InviteViewModel.Factory>(creationCallback = { it.create(groupId) })
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = LocalAppSnackbar.current
    val copied = stringResource(R.string.invite_copied)
    InviteScreen(
        groupId = groupId,
        state = state,
        snackbar = snackbar,
        onBack = onBack,
        onShare = { ui -> context.shareInvite(ui) },
        onCopy = { ui ->
            context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(ui.groupName, ui.code))
            // Android 13+ shows its own "copied" confirmation.
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) scope.launch { snackbar.showSnackbar(copied) }
        },
    )
}

private fun Context.shareInvite(ui: InviteUi) {
    val text = getString(R.string.invite_share_text, ui.groupName, ui.pretty)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    startActivity(Intent.createChooser(send, getString(R.string.invite_share_title)))
}

@Composable
fun InviteScreen(
    groupId: String,
    state: InviteUi?,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onShare: (InviteUi) -> Unit,
    onCopy: (InviteUi) -> Unit,
) {
    val paint = Xpense.colors.paint(paintNameFor(groupId))
    Scaffold(
        modifier = Modifier.screenGround(),
        containerColor = Color.Transparent,
        topBar = { BlackBar(R.string.invite_title, onBack) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        val ui = state ?: return@Scaffold
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Board(paint) {
                Text(stringResource(R.string.invite_board_label, ui.groupName), style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(8.dp))
                ShadedText(
                    ui.pretty,
                    Xpense.type.boardFigureSmall,
                    paint,
                    // Read the code out character by character.
                    modifier = Modifier.semantics { contentDescription = ui.code.toCharArray().joinToString(" ") },
                )
            }
            Spacer(Modifier.height(24.dp))
            val qr = rememberQrBitmap(ui.link)
            run {
                Image(
                    bitmap = qr,
                    contentDescription = stringResource(R.string.invite_qr_desc, ui.groupName),
                    // Hard pixel edges: smoothing a scaled-up QR makes it harder to scan.
                    filterQuality = FilterQuality.None,
                    modifier = Modifier
                        .size(240.dp)
                        .background(Color.White, RoundedCornerShape(16.dp))
                        .padding(12.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.invite_qr_help),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 32.dp),
            )
            Spacer(Modifier.height(24.dp))
            Column(Modifier.padding(horizontal = 16.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                PlaqueButton(stringResource(R.string.invite_share), Icons.Outlined.Share, Xpense.colors.home, onClick = { onShare(ui) })
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { onCopy(ui) },
                    colors = solidOutlinedButtonColors(),
                    modifier = Modifier.heightIn(min = 52.dp),
                ) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.invite_copy))
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

// ---------------------------------------------------------------- Join

@Composable
fun JoinRoute(initialCode: String?, onBack: () -> Unit, onJoined: (String) -> Unit) {
    val vm = hiltViewModel<JoinViewModel, JoinViewModel.Factory>(
        key = "join-$initialCode",
        creationCallback = { it.create(initialCode) },
    )
    val context = LocalContext.current
    LaunchedEffect(vm) { vm.joined.collect(onJoined) }
    JoinScreen(
        vm = vm,
        onBack = onBack,
        onScan = {
            // Google's scanner runs in Play services: no camera permission for this app.
            val options = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
            GmsBarcodeScanning.getClient(context, options).startScan()
                .addOnSuccessListener { code -> code.rawValue?.let(vm::onScanned) }
        },
    )
}

@Composable
private fun JoinScreen(vm: JoinViewModel, onBack: () -> Unit, onScan: () -> Unit) {
    Scaffold(
        modifier = Modifier.screenGround(),
        containerColor = Color.Transparent,
        topBar = { BlackBar(R.string.join_title, onBack) },
        snackbarHost = { SnackbarHost(LocalAppSnackbar.current) },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()).navigationBarsPadding(),
        ) {
            Text(stringResource(R.string.join_body), style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = vm.codeText,
                onValueChange = vm::onCode,
                label = { Text(stringResource(R.string.join_code)) },
                placeholder = { Text("ABCD-EFGH") },
                singleLine = true,
                textStyle = Xpense.type.amountEntry,
                isError = vm.problem == JoinProblem.CODE_INVALID || vm.problem == JoinProblem.NOT_FOUND,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { vm.lookUp() }),
                colors = solidFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = onScan,
                colors = solidOutlinedButtonColors(),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) {
                Icon(Icons.Outlined.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.join_scan))
            }
            vm.problem?.let {
                Spacer(Modifier.height(12.dp))
                Text(
                    stringResource(
                        when (it) {
                            JoinProblem.CODE_INVALID -> R.string.join_err_code
                            JoinProblem.NOT_FOUND -> R.string.join_err_not_found
                            JoinProblem.OFFLINE -> R.string.join_err_offline
                            JoinProblem.OTHER -> R.string.join_err_other
                        },
                    ),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            if (vm.busy && vm.preview == null) {
                Spacer(Modifier.height(24.dp))
                CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
            }
            vm.preview?.let { p ->
                Spacer(Modifier.height(24.dp))
                val paint = Xpense.colors.paint(paintNameFor(p.groupId))
                Board(paint, modifier = Modifier.semantics(mergeDescendants = true) {}) {
                    Text(stringResource(R.string.join_preview_label), style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                    ShadedText(p.groupName, Xpense.type.boardTitle, paint, modifier = Modifier.semantics { heading() })
                }
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = vm::join,
                    enabled = !vm.busy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) {
                    if (vm.busy) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Outlined.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.join_button, p.groupName))
                    }
                }
                Text(
                    stringResource(R.string.join_privacy),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}
