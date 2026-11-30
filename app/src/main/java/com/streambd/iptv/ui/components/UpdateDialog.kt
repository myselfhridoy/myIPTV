package com.streambd.iptv.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.streambd.iptv.ui.theme.PlayzPrimary
import com.streambd.iptv.ui.theme.PlayzTextPrimary
import com.streambd.iptv.utils.GitHubRelease

/** Exact PlayZ TV Screenshot 1 Update Dialog (`#17212B`, `1.5dp #3A5BFE` border, circular icon, blue text actions). */
@Composable
fun UpdateDialog(
    release: GitHubRelease,
    onDismiss: () -> Unit,
    onUpdate: () -> Unit
) {
    val cleanVersion = release.tag_name.removePrefix("v")

    PremiumDialogScaffold(
        title = "Update Available",
        subtitle = "StreamBD v$cleanVersion is ready to download.",
        icon = Icons.Filled.Refresh,
        iconBgColor = PlayzPrimary,
        outlined = true,
        onDismiss = onDismiss,
        scrollContent = true,
        contentMaxHeight = 320.dp,
        actions = {
            PremiumButton("LATER", onDismiss)
            PremiumButton(
                text = "UPDATE",
                onClick = onUpdate,
                primary = true,
                modifier = Modifier.initialFocus()
            )
        }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (release.name.isNotBlank()) {
                Text(
                    text = release.name,
                    color = PlayzTextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))
            }
            Text(
                text = release.body.ifBlank { "Bug fixes, UI improvements, and performance upgrades." },
                color = Color(0xFFEDF2F7),
                fontSize = 14.sp,
                lineHeight = 20.sp
            )
        }
    }
}
