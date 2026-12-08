@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.taqwim.ummalqura.ui

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

// Pager neighbours remain composed; only the active page may display a dialog.
internal val LocalPageActive = staticCompositionLocalOf { true }

@Composable
internal fun AppDialog(onDismissRequest: () -> Unit, properties: DialogProperties = DialogProperties(), content: @Composable () -> Unit) {
    if (LocalPageActive.current) Dialog(onDismissRequest, properties, content)
}

@Composable
internal fun AppAlertDialog(
    onDismissRequest: () -> Unit, confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier, dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null, title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null, shape: Shape = AlertDialogDefaults.shape,
    containerColor: Color = AlertDialogDefaults.containerColor,
    iconContentColor: Color = AlertDialogDefaults.iconContentColor,
    titleContentColor: Color = AlertDialogDefaults.titleContentColor,
    textContentColor: Color = AlertDialogDefaults.textContentColor,
    tonalElevation: Dp = AlertDialogDefaults.TonalElevation,
    properties: DialogProperties = DialogProperties(),
) {
    if (LocalPageActive.current) AlertDialog(
        onDismissRequest, confirmButton, modifier, dismissButton, icon, title, text,
        shape, containerColor, iconContentColor, titleContentColor, textContentColor,
        tonalElevation, properties,
    )
}
