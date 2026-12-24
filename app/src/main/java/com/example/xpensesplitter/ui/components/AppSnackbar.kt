package com.example.xpensesplitter.ui.components

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * The one snackbar host for the signed-in app. Messages are shown on whichever screen is on top,
 * so a message set as a screen closes (Saved, Deleted with Undo, a failed write) is still seen.
 */
val LocalAppSnackbar = staticCompositionLocalOf { SnackbarHostState() }
