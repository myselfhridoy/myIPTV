package com.streambd.iptv.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.streambd.iptv.ui.theme.PlayzPrimary
import com.streambd.iptv.ui.theme.PlayzSurface
import com.streambd.iptv.ui.theme.PlayzTextPrimary

/**
 * Exact PlayZ TV `"Multiple links available"` Picker Dialog (Screenshot 2):
 *  • `#17212B` dark slate surface, crisp `6dp` corners, no blue border
 *  • Bold white `19sp` title + tall bare `FocusSurface` text rows (full Android TV D-pad support!)
 */
@Composable
fun SourceSelectionDialog(
    sources: Map<String, String>,
    currentSourceUrl: String,
    onSourceSelected: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val entries = remember(sources) { sources.entries.toList() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .padding(horizontal = 24.dp, vertical = 20.dp)
                .widthIn(max = 340.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(6.dp),
            color = PlayzSurface,
            shadowElevation = 20.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Multiple links available",
                    color = PlayzTextPrimary,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 22.dp, bottom = 10.dp)
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = rememberDialogListMaxHeight(460.dp))
                        .padding(bottom = 14.dp)
                ) {
                    itemsIndexed(
                        items = entries,
                        key = { index, entry -> "src_${index}_${entry.key}_${entry.value}" }
                    ) { index, (label, url) ->
                        val isSelected = url == currentSourceUrl
                        FocusSurface(
                            onClick = {
                                onSourceSelected(label, url)
                                onDismiss()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (isSelected || index == 0) Modifier.initialFocus() else Modifier),
                            shape = RoundedCornerShape(0.dp),
                            containerColor = Color.Transparent,
                            focusedContainerColor = PlayzPrimary,
                            showRing = false,
                            focusScale = 1f,
                            contentAlignment = Alignment.CenterStart,
                            propagateMinConstraints = true
                        ) { focused ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 15.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = label,
                                    color = when {
                                        focused -> Color.White
                                        isSelected -> PlayzPrimary
                                        else -> PlayzTextPrimary
                                    },
                                    fontSize = 16.sp,
                                    fontWeight = if (isSelected || focused) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isSelected) {
                                    Spacer(Modifier.width(10.dp))
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = "Active",
                                        tint = if (focused) Color.White else PlayzPrimary,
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
