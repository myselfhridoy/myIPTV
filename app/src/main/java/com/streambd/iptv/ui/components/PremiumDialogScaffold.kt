package com.streambd.iptv.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.streambd.iptv.ui.theme.PlayzPrimary
import com.streambd.iptv.ui.theme.PlayzSurface
import com.streambd.iptv.ui.theme.PlayzTextPrimary

/**
 * Exact PlayZ TV Dialog Scaffold (Screenshots 1, 2, 3, 5):
 *  • `outlined = true` (Alert / Update / Confirm / Info — Screenshot 1):
 *      `#17212B` surface, `14.dp` corners, crisp `1.5.dp` `#3A5BFE` Royal Electric Blue border,
 *      optional circular leading icon beside `20.sp` white title, bright `#EDF2F7` body text,
 *      and generous spacing above uppercase `#3A5BFE` action buttons.
 *  • `outlined = false` (List Picker / Form — Screenshots 2 & 5):
 *      `#17212B` surface, `6.dp` clean Material alert corners, no blue border, tall bare rows.
 */
@Composable
fun PremiumDialogScaffold(
    title: String,
    onDismiss: () -> Unit,
    subtitle: String? = null,
    maxWidth: Dp = 380.dp,
    contentMaxHeight: Dp = 420.dp,
    scrollContent: Boolean = true,
    hasBody: Boolean = true,
    outlined: Boolean = true,
    icon: ImageVector? = null,
    iconBgColor: Color = PlayzPrimary,
    actions: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit = {}
) {
    val dialogShape = if (outlined) RoundedCornerShape(14.dp) else RoundedCornerShape(6.dp)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .padding(horizontal = 24.dp, vertical = 20.dp)
                .widthIn(max = maxWidth)
                .fillMaxWidth(),
            shape = dialogShape,
            color = PlayzSurface,
            border = if (outlined) BorderStroke(1.5.dp, PlayzPrimary) else null,
            shadowElevation = 20.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header: optional circular icon + bold white PlayZ title
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = 22.dp,
                            end = 22.dp,
                            top = 20.dp,
                            bottom = if (hasBody || !subtitle.isNullOrBlank()) 8.dp else 16.dp
                        )
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (icon != null) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(iconBgColor),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                        }
                        Text(
                            text = title,
                            color = PlayzTextPrimary,
                            fontSize = 19.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (!subtitle.isNullOrBlank()) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = subtitle,
                            color = Color(0xFFEDF2F7),
                            fontSize = 14.5.sp,
                            lineHeight = 21.sp,
                            maxLines = 5,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (hasBody) {
                    if (scrollContent) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = contentMaxHeight)
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 22.dp, vertical = 6.dp),
                            content = content
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = contentMaxHeight),
                            content = content
                        )
                    }
                }

                if (actions != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                        content = actions
                    )
                }
            }
        }
    }
}
