package com.streambd.iptv.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.streambd.iptv.ui.theme.PlayzPrimary
import com.streambd.iptv.ui.theme.PlayzSurface
import com.streambd.iptv.ui.theme.PlayzTextPrimary
import com.streambd.iptv.ui.theme.PlayzTextSecondary
import kotlinx.coroutines.delay

/**
 * Exact PlayZ TV `"Multiple links available"` Server Picker Dialog (Screenshot 3):
 *  • Clean `#17212B` dialog card, crisp bold white heading
 *  • Generously spaced pure-text server rows (`WILLOW - AQ`, `SONYLIV PPV ENG AQ`, ...)
 */
@Composable
fun SourceSelectionDialog(
    sources: Map<String, String>,
    currentSourceUrl: String,
    onSourceSelected: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val items = remember(sources) {
        sources.entries.map { it.key to it.value }
    }
    val selectedIndex = remember(items, currentSourceUrl) {
        items.indexOfFirst { it.second == currentSourceUrl }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            shape = RoundedCornerShape(8.dp),
            color = PlayzSurface,
            shadowElevation = 18.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Multiple links available",
                    color = PlayzTextPrimary,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 22.dp, bottom = 10.dp)
                )

                if (items.isEmpty()) {
                    Text(
                        text = "This channel has no additional sources.",
                        color = PlayzTextSecondary,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp)
                    )
                } else {
                    val listFocus = remember { FocusRequester() }
                    LaunchedEffect(items) {
                        delay(60)
                        runCatching { listFocus.requestFocus() }
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = rememberDialogListMaxHeight(420.dp))
                            .padding(bottom = 14.dp)
                    ) {
                        itemsIndexed(
                            items = items,
                            key = { index, item -> "$index|${item.first}" }
                        ) { index, (name, url) ->
                            val isSelected = url == currentSourceUrl
                            val fallbackFocusIndex = if (selectedIndex >= 0) selectedIndex else 0
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(
                                        if (index == fallbackFocusIndex) Modifier.focusRequester(listFocus)
                                        else Modifier
                                    )
                                    .clickable {
                                        onSourceSelected(name, url)
                                        onDismiss()
                                    }
                                    .padding(horizontal = 24.dp, vertical = 15.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = name.ifBlank { "Server ${index + 1}" },
                                    color = if (isSelected) PlayzPrimary else PlayzTextPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isSelected) {
                                    Spacer(Modifier.width(10.dp))
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        tint = PlayzPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
