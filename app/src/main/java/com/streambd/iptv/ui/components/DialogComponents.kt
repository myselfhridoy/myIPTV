package com.streambd.iptv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.streambd.iptv.ui.theme.PlayzCardBg
import com.streambd.iptv.ui.theme.PlayzCardStroke
import com.streambd.iptv.ui.theme.PlayzPrimary
import com.streambd.iptv.ui.theme.PlayzTabActiveGlow
import com.streambd.iptv.ui.theme.PlayzTextPrimary
import com.streambd.iptv.ui.theme.PlayzTextSecondary
import com.streambd.iptv.ui.theme.PlayzToolbar

/** Tight dialog density on phones (narrow or short landscape); roomy on tablets & TVs. */
@Composable
fun rememberIsCompactLayout(): Boolean {
    val config = LocalConfiguration.current
    return config.screenWidthDp < 600 || config.screenHeightDp < 480
}

/** Dialog lists never take more than half the screen (and never more than [max]). */
@Composable
fun rememberDialogListMaxHeight(max: Dp): Dp {
    val screenHeight = LocalConfiguration.current.screenHeightDp
    return (screenHeight * 0.5f).dp.coerceIn(140.dp, max)
}

/** Gap between rows in a dialog list. */
@Composable
fun rememberDialogRowGap(): Dp = if (rememberIsCompactLayout()) 4.dp else 6.dp

/** PlayZ TV focusable list item inside dialogs & menus. */
@Composable
fun TvFocusableItem(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    shape: Shape = RoundedCornerShape(10.dp),
    restBackground: Color = Color.Transparent,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 11.dp),
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Start,
    content: @Composable RowScope.() -> Unit
) {
    FocusSurface(
        onClick = onClick,
        modifier = modifier,
        shape = shape,
        containerColor = restBackground,
        focusedContainerColor = PlayzTabActiveGlow,
        ringColor = PlayzPrimary,
        focusScale = 1.0f,
        focusRequester = focusRequester,
        contentAlignment = Alignment.CenterStart,
        propagateMinConstraints = true
    ) { _ ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            horizontalArrangement = horizontalArrangement,
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )
    }
}

/** PlayZ TV selectable dialog option row (`#121A27` + `#3A5BFE` active border). */
@Composable
fun PremiumOptionRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    badge: String? = null,
    focusRequester: FocusRequester? = null
) {
    val isCompact = rememberIsCompactLayout()

    FocusSurface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .semantics { this.selected = selected },
        shape = RoundedCornerShape(10.dp),
        containerColor = if (selected) PlayzTabActiveGlow else PlayzCardBg,
        focusedContainerColor = PlayzPrimary,
        restingBorderColor = if (selected) PlayzPrimary else PlayzCardStroke,
        ringColor = PlayzPrimary,
        focusScale = 1.0f,
        focusRequester = focusRequester,
        contentAlignment = Alignment.CenterStart,
        propagateMinConstraints = true
    ) { focused ->
        val fg = if (focused) Color.White else PlayzTextPrimary
        val sub = if (focused) Color.White.copy(alpha = 0.85f) else PlayzTextSecondary

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = if (isCompact) 10.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = fg,
                    style = if (isCompact) MaterialTheme.typography.bodyMedium
                    else MaterialTheme.typography.bodyLarge,
                    fontWeight = if (selected || focused) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = sub,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (!badge.isNullOrBlank()) {
                Spacer(Modifier.width(8.dp))
                PremiumBadge(text = badge)
            }
            if (selected) {
                Spacer(Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(if (focused) Color.White else PlayzPrimary)
                )
            }
        }
    }
}

@Composable
fun PremiumBadge(text: String, modifier: Modifier = Modifier) {
    M3TonalLabel(
        text = text,
        containerColor = PlayzTabActiveGlow,
        contentColor = PlayzPrimary,
        modifier = modifier
    )
}

/** PlayZ TV tab strip for dialogs (Video / Audio / Subtitles). */
@Composable
fun DialogTabRow(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val actions = labels.mapIndexed { index, label ->
        M3GroupAction(
            id = "tab_$index",
            label = label,
            selected = index == selectedIndex,
            onClick = { onSelect(index) }
        )
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        M3ConnectedButtonGroup(
            actions = actions,
            equalWeights = true,
            itemHeight = 38.dp,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** PlayZ TV pill dialog tab. */
@Composable
fun PremiumDialogTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FocusSurface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(50),
        containerColor = if (selected) PlayzTabActiveGlow else PlayzToolbar,
        focusedContainerColor = PlayzPrimary,
        restingBorderColor = if (selected) PlayzPrimary else PlayzCardStroke,
        ringColor = PlayzPrimary,
        focusScale = 1.0f
    ) { focused ->
        val fg = when {
            focused -> Color.White
            selected -> Color.White
            else -> PlayzTextSecondary
        }
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = fg,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

/** PlayZ TV dialog action button. */
@Composable
fun PremiumButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    focusRequester: FocusRequester? = null
) {
    AppButton(
        text = text,
        onClick = onClick,
        style = if (primary) AppButtonStyle.Primary else AppButtonStyle.Secondary,
        size = AppButtonSize.Compact,
        focusRequester = focusRequester,
        modifier = modifier
    )
}
