package com.streambd.iptv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.streambd.iptv.ui.theme.GlassBorderBrush
import com.streambd.iptv.ui.theme.GlassFillBright
import com.streambd.iptv.ui.theme.GlassFillMedium
import com.streambd.iptv.ui.theme.GlassFillSubtle
import com.streambd.iptv.ui.theme.GraphiteHairline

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
    val scheme = MaterialTheme.colorScheme
    val compact = rememberIsCompactLayout()

    FocusSurface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .semantics { this.selected = selected },
        shape = MaterialTheme.shapes.medium,
        containerColor = if (selected) GlassFillMedium else GlassFillSubtle,
        focusedContainerColor = Color.White,
        specularBorder = selected,
        focusScale = 1f,
        role = Role.RadioButton,
        focusRequester = focusRequester,
        contentAlignment = Alignment.CenterStart,
        propagateMinConstraints = true
    ) { focused ->
        val fg = if (focused) scheme.onPrimary else Color.White
        val subFg = if (focused) scheme.onPrimary.copy(alpha = 0.72f) else scheme.onSurfaceVariant

        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 12.dp else 14.dp,
                vertical = if (compact) 9.dp else 12.dp
            ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = fg,
                    style = if (compact) MaterialTheme.typography.bodyMedium
                    else MaterialTheme.typography.bodyLarge,
                    fontWeight = if (selected || focused) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = subFg,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (!badge.isNullOrBlank()) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = badge,
                    color = fg,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (focused) scheme.onPrimary.copy(alpha = 0.12f)
                            else GlassFillBright
                        )
                        .border(0.6.dp, GlassBorderBrush, RoundedCornerShape(50))
                        .padding(horizontal = 8.dp, vertical = 2.5.dp)
                )
            }

            Spacer(Modifier.width(10.dp))
            RadioButton(
                selected = selected,
                onClick = null,
                colors = RadioButtonDefaults.colors(
                    selectedColor = fg,
                    unselectedColor = subFg
                )
            )
        }
    }
}

@Composable
fun PremiumButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    focusRequester: FocusRequester? = null
) {
    val compact = rememberIsCompactLayout()
    AppButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        style = if (primary) AppButtonStyle.Primary else AppButtonStyle.Secondary,
        size = if (compact) AppButtonSize.Compact else AppButtonSize.Regular,
        focusRequester = focusRequester
    )
}

@Composable
fun TvFocusableItem(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    content: @Composable RowScope.() -> Unit
) {
    FocusSurface(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        containerColor = Color.Transparent,
        focusedContainerColor = GlassFillBright,
        focusScale = 1f,
        focusRequester = focusRequester,
        contentAlignment = Alignment.CenterStart,
        propagateMinConstraints = true
    ) { _ ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )
    }
}

@Composable
fun DialogTabRow(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val compact = rememberIsCompactLayout()

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            labels.forEachIndexed { index, label ->
                val selected = index == selectedIndex
                FocusSurface(
                    onClick = { onSelect(index) },
                    modifier = Modifier
                        .weight(1f)
                        .semantics { this.selected = selected },
                    shape = RoundedCornerShape(50),
                    containerColor = if (selected) Color.White else GlassFillSubtle,
                    focusedContainerColor = Color.White,
                    specularBorder = !selected,
                    showRing = false,
                    focusScale = 1f,
                    role = Role.Tab
                ) { focused ->
                    val fg = if (selected || focused) scheme.onPrimary else scheme.onSurfaceVariant
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = if (compact) 7.dp else 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = fg,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected || focused) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = GraphiteHairline)
    }
}
