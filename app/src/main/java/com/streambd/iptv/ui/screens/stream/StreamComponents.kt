package com.streambd.iptv.ui.screens.stream

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.streambd.iptv.ui.components.AppIconButton
import com.streambd.iptv.ui.components.AppTextField
import com.streambd.iptv.ui.theme.PlayzTextSecondary

/**
 * Exact PlayZ TV Network Stream Input Field (Screenshot 20):
 * Outlined input with crisp white trailing Paste button + Clear button when filled.
 */
@Composable
fun StreamTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    AppTextField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        modifier = modifier.fillMaxWidth(),
        trailingIcon = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (value.isNotEmpty()) {
                    AppIconButton(
                        icon = Icons.Default.Clear,
                        contentDescription = "Clear $label",
                        onClick = { onValueChange("") },
                        tint = PlayzTextSecondary,
                        modifier = Modifier.size(36.dp)
                    )
                }
                AppIconButton(
                    icon = Icons.Default.ContentPaste,
                    contentDescription = "Paste $label",
                    onClick = {
                        val clip = readClipboardText(context)
                        if (!clip.isNullOrBlank()) onValueChange(clip)
                    },
                    tint = Color.White,
                    modifier = Modifier.size(40.dp)
                )
            }
        }
    )
}
