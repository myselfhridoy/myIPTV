package com.streambd.iptv.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.theme.AppTheme

/**
 * Signature Material 3 Expressive Grouped Container shape (Android 16 style):
 *  • Single item  → 24dp all corners
 *  • First item   → 24dp top, 6dp bottom
 *  • Middle items → 6dp all corners
 *  • Last item    → 6dp top, 24dp bottom
 */
fun expressiveGroupShape(
    index: Int,
    count: Int,
    outer: Dp = 22.dp,
    inner: Dp = 6.dp
): RoundedCornerShape = when {
    count <= 1 -> RoundedCornerShape(outer)
    index == 0 -> RoundedCornerShape(
        topStart = outer, topEnd = outer,
        bottomStart = inner, bottomEnd = inner
    )
    index == count - 1 -> RoundedCornerShape(
        topStart = inner, topEnd = inner,
        bottomStart = outer, bottomEnd = outer
    )
    else -> RoundedCornerShape(inner)
}

/**
 * Signature Material 3 Expressive Connected Button Group item shape:
 * Outer endpoints have full pill radii; internal seams have tight 6dp radii,
 * and an active/selected item morphs smoothly into a full rounded pill!
 */
@Composable
fun expressiveSegmentShape(
    index: Int,
    count: Int,
    selected: Boolean,
    outerRadius: Dp = 22.dp,
    innerRadius: Dp = 6.dp
): RoundedCornerShape {
    val reduceMotion = LocalDeviceProfile.current.reduceMotion
    val spec = if (reduceMotion) snap<Dp>() else spring(dampingRatio = 0.72f, stiffness = 460f)

    val startTarget = if (selected || index == 0) outerRadius else innerRadius
    val endTarget = if (selected || index == count - 1) outerRadius else innerRadius

    val start by animateDpAsState(startTarget, spec, label = "segStart")
    val end by animateDpAsState(endTarget, spec, label = "segEnd")

    return RoundedCornerShape(
        topStart = start, bottomStart = start,
        topEnd = end, bottomEnd = end
    )
}

@Immutable
data class M3GroupAction(
    val id: String,
    val label: String,
    val icon: ImageVector? = null,
    val selected: Boolean = false,
    val onClick: () -> Unit
)

/**
 * Material 3 Expressive Connected Button Group (full-width or wrap-content).
 * Used for filter segments, portrait player actions (`Sources | Quality | Fullscreen`),
 * and fullscreen cinema quick-action strips.
 */
@Composable
fun M3ConnectedButtonGroup(
    actions: List<M3GroupAction>,
    modifier: Modifier = Modifier,
    equalWeights: Boolean = true,
    darkSurface: Boolean = false,
    itemHeight: Dp = 42.dp
) {
    val scheme = MaterialTheme.colorScheme
    val reduceMotion = LocalDeviceProfile.current.reduceMotion
    val colorSpec = if (reduceMotion) snap<Color>() else spring(stiffness = 460f)

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        actions.forEachIndexed { index, action ->
            val shape = expressiveSegmentShape(
                index = index,
                count = actions.size,
                selected = action.selected
            )

            val restingBgTarget = when {
                darkSurface && action.selected -> scheme.primaryContainer
                darkSurface -> Color(0xCC262933)
                action.selected -> scheme.secondaryContainer
                else -> scheme.surfaceContainerHigh
            }
            val restingFgTarget = when {
                darkSurface && action.selected -> scheme.onPrimaryContainer
                darkSurface -> Color(0xFFF2F3F9)
                action.selected -> scheme.onSecondaryContainer
                else -> scheme.onSurface
            }

            val bg by animateColorAsState(restingBgTarget, colorSpec, label = "grpBg")
            val fg by animateColorAsState(restingFgTarget, colorSpec, label = "grpFg")

            val itemMod = if (equalWeights) {
                Modifier.weight(1f).height(itemHeight)
            } else {
                Modifier.height(itemHeight)
            }

            FocusSurface(
                onClick = action.onClick,
                modifier = itemMod,
                shape = shape,
                containerColor = bg,
                focusedContainerColor = if (darkSurface) Color.White else scheme.primary,
                focusScale = 1.02f
            ) { focused ->
                val contentColor = when {
                    focused && darkSurface -> Color(0xFF111318)
                    focused -> scheme.onPrimary
                    else -> fg
                }
                Row(
                    modifier = Modifier.padding(horizontal = if (equalWeights) 10.dp else 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (action.icon != null) {
                        Icon(
                            imageVector = action.icon,
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        text = action.label,
                        color = contentColor,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (action.selected || focused) FontWeight.Bold else FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Genuine Material 3 Pill Search Bar (56dp `surfaceContainerHigh`, rounded 28dp)
 * with integrated leading navigation/menu icon and inline search input.
 * Replaces old boxy top bars across main tabs.
 */
@Composable
fun M3PillSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    leadingDescription: String = "Menu",
    onLeadingClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    onSearch: (() -> Unit)? = null,
    onFocusChanged: ((Boolean) -> Unit)? = null,
    readOnlyClick: (() -> Unit)? = null,
    applyStatusBarsPadding: Boolean = true
) {
    val scheme = MaterialTheme.colorScheme
    val d = AppTheme.dimens
    val pillShape = RoundedCornerShape(28.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(if (applyStatusBarsPadding) Modifier.statusBarsPadding() else Modifier)
            .padding(horizontal = d.screenPaddingH, vertical = 10.dp)
    ) {
        if (readOnlyClick != null) {
            FocusSurface(
                onClick = readOnlyClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = pillShape,
                containerColor = scheme.surfaceContainerHigh,
                focusedContainerColor = scheme.surfaceContainerHighest,
                focusScale = 1.01f,
                contentAlignment = Alignment.CenterStart,
                propagateMinConstraints = true
            ) { _ ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (leadingIcon != null && onLeadingClick != null) {
                        M3TonalIconButton(
                            icon = leadingIcon,
                            contentDescription = leadingDescription,
                            onClick = onLeadingClick,
                            containerColor = Color.Transparent,
                            size = 40.dp
                        )
                    } else {
                        Spacer(Modifier.width(10.dp))
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                    }
                    Text(
                        text = placeholder,
                        color = scheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = if (leadingIcon != null) 8.dp else 0.dp)
                    )
                    if (trailing != null) {
                        trailing()
                    } else if (leadingIcon != null) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(end = 10.dp)
                                .size(20.dp)
                        )
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(pillShape)
                    .background(scheme.surfaceContainerHigh)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (leadingIcon != null && onLeadingClick != null) {
                    M3TonalIconButton(
                        icon = leadingIcon,
                        contentDescription = leadingDescription,
                        onClick = onLeadingClick,
                        containerColor = Color.Transparent,
                        size = 40.dp
                    )
                    Spacer(Modifier.width(4.dp))
                } else {
                    Spacer(Modifier.width(10.dp))
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                }

                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
                    cursorBrush = SolidColor(scheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearch?.invoke() }),
                    modifier = Modifier
                        .weight(1f)
                        .onFocusChanged { onFocusChanged?.invoke(it.isFocused) },
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (query.isEmpty()) {
                                Text(
                                    text = placeholder,
                                    color = scheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            inner()
                        }
                    }
                )

                if (query.isNotEmpty()) {
                    M3TonalIconButton(
                        icon = Icons.Default.Close,
                        contentDescription = "Clear search",
                        onClick = { onQueryChange("") },
                        containerColor = Color.Transparent,
                        size = 40.dp
                    )
                } else if (trailing != null) {
                    trailing()
                } else if (leadingIcon != null) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier
                            .padding(end = 10.dp)
                            .size(20.dp)
                    )
                }
            }
        }
    }
}

/**
 * Clean Material 3 Tonal Icon Button (no fake border, no specular glow).
 */
@Composable
fun M3TonalIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    iconSize: Dp = 20.dp,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    focusRequester: FocusRequester? = null
) {
    val scheme = MaterialTheme.colorScheme
    FocusSurface(
        onClick = onClick,
        modifier = modifier.size(size),
        shape = CircleShape,
        containerColor = containerColor,
        focusedContainerColor = scheme.primary,
        focusScale = 1.06f,
        focusRequester = focusRequester
    ) { focused ->
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (focused) scheme.onPrimary else contentColor,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Clean Material 3 Tonal Label (ZERO blinking dots, ZERO glowing borders).
 */
@Composable
fun M3TonalLabel(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(containerColor)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = contentColor,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}
