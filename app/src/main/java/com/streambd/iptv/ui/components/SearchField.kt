package com.streambd.iptv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.streambd.iptv.ui.theme.AppTheme
import com.streambd.iptv.ui.theme.PlayzCardBg
import com.streambd.iptv.ui.theme.PlayzCardStroke
import com.streambd.iptv.ui.theme.PlayzPrimary
import com.streambd.iptv.ui.theme.PlayzTextSecondary
import com.streambd.iptv.ui.theme.PlayzToolbar
import kotlinx.coroutines.delay

/**
 * PlayZ TV Midnight Outlined Search Input (`#121A27` fill, `#33FFFFFF` border, `#3A5BFE` focus).
 */
@Composable
fun AppSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    onSearch: (() -> Unit)? = null,
    autoFocus: Boolean = false,
    onFocusChanged: ((Boolean) -> Unit)? = null
) {
    val requester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val fieldShape = RoundedCornerShape(10.dp)

    if (autoFocus) {
        // Retried every frame until the field is attached: the search bar is
        // often swapped in with an animation, and the old fixed delay(80) +
        // one-shot request left the field unfocused on slower TV boxes — the
        // remote then did nothing until the user pressed OK blindly.
        LaunchedEffect(Unit) { requester.awaitFocus() }
    }

    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier
            .fillMaxWidth()
            .focusRequester(requester)
            .onFocusChanged { onFocusChanged?.invoke(it.isFocused) }
            // A single-line field has nothing useful on UP/DOWN, so send those
            // to the results below it — otherwise the D-pad gets stuck in the
            // text field and the grid is unreachable on a remote.
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionDown -> {
                        focusManager.moveFocus(FocusDirection.Down)
                        true
                    }
                    Key.DirectionUp -> {
                        focusManager.moveFocus(FocusDirection.Up)
                        true
                    }
                    else -> false
                }
            },
        singleLine = true,
        shape = fieldShape,
        placeholder = {
            Text(
                text = placeholder,
                color = PlayzTextSecondary,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = PlayzTextSecondary,
                modifier = Modifier.size(19.dp)
            )
        },
        trailingIcon = if (query.isNotEmpty()) {
            {
                M3TonalIconButton(
                    icon = Icons.Default.Close,
                    contentDescription = "Clear search",
                    onClick = { onQueryChange("") },
                    containerColor = Color.Transparent,
                    contentColor = Color.White,
                    size = 34.dp,
                    iconSize = 18.dp
                )
            }
        } else null,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch?.invoke() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            focusedContainerColor = PlayzCardBg,
            unfocusedContainerColor = PlayzCardBg,
            focusedBorderColor = PlayzPrimary,
            unfocusedBorderColor = PlayzCardStroke,
            cursorColor = PlayzPrimary
        )
    )
}

/** PlayZ TV dedicated search header bar (`#1E2638`). */
@Composable
fun SearchHeader(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    onSearch: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(PlayzToolbar)
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // FocusSurface-backed (not a bare clickable Box): on a TV the button
        // must show a focus ring, otherwise the remote moves an invisible
        // cursor and the user cannot tell where they are.
        M3TonalIconButton(
            icon = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "Close search",
            onClick = onClose,
            size = 40.dp,
            iconSize = 22.dp,
            containerColor = Color.Transparent,
            contentColor = Color.White
        )
        Spacer(Modifier.width(8.dp))
        Box(modifier = Modifier.weight(1f)) {
            AppSearchField(
                query = query,
                onQueryChange = onQueryChange,
                placeholder = placeholder,
                onSearch = onSearch,
                autoFocus = true
            )
        }
    }
}

/**
 * Exact PlayZ TV Top Toolbar (`#1E2638`) with inline Search toggle.
 */
@Composable
fun SearchableTopBar(
    title: String,
    searchActive: Boolean,
    onSearchActiveChange: (Boolean) -> Unit,
    query: String,
    onQueryChange: (String) -> Unit,
    searchPlaceholder: String,
    modifier: Modifier = Modifier,
    navigationIcon: ImageVector? = null,
    navigationDescription: String = "",
    onNavigationClick: (() -> Unit)? = null,
    keepNavigationWhileSearching: Boolean = false,
    onSearchFieldFocusChanged: ((Boolean) -> Unit)? = null,
    onRefresh: (() -> Unit)? = null
) {
    val d = AppTheme.dimens
    // Focus target after the search field closes, so the remote never ends up
    // on "nothing focused".
    val searchToggleRequester = remember { FocusRequester() }
    val wasSearchActive = remember { mutableStateOf(searchActive) }

    LaunchedEffect(searchActive) {
        if (wasSearchActive.value && !searchActive) {
            searchToggleRequester.awaitFocus(maxFrames = 12)
        }
        wasSearchActive.value = searchActive
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(PlayzToolbar)
            .statusBarsPadding()
            .heightIn(min = d.topBarHeight)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (navigationIcon != null && onNavigationClick != null &&
            (!searchActive || keepNavigationWhileSearching)
        ) {
            M3TonalIconButton(
                icon = navigationIcon,
                contentDescription = navigationDescription,
                onClick = onNavigationClick,
                size = 40.dp,
                iconSize = 22.dp,
                containerColor = Color.Transparent,
                contentColor = Color.White
            )
            Spacer(Modifier.width(8.dp))
        }

        if (searchActive) {
            Box(modifier = Modifier.weight(1f)) {
                AppSearchField(
                    query = query,
                    onQueryChange = onQueryChange,
                    placeholder = searchPlaceholder,
                    autoFocus = true,
                    onFocusChanged = onSearchFieldFocusChanged
                )
            }
            if (!keepNavigationWhileSearching) {
                Spacer(Modifier.width(6.dp))
                M3TonalIconButton(
                    icon = Icons.Default.Close,
                    contentDescription = "Close search",
                    onClick = {
                        onQueryChange("")
                        onSearchActiveChange(false)
                    },
                    size = 40.dp,
                    iconSize = 22.dp,
                    containerColor = Color.Transparent,
                    contentColor = Color.White
                )
            }
        } else {
            Text(
                text = title,
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() }
            )
            if (onRefresh != null) {
                M3TonalIconButton(
                    icon = Icons.Default.Refresh,
                    contentDescription = "Refresh",
                    onClick = onRefresh,
                    size = 40.dp,
                    iconSize = 22.dp,
                    containerColor = Color.Transparent,
                    contentColor = Color.White
                )
            }
            M3TonalIconButton(
                icon = Icons.Default.Search,
                contentDescription = "Search",
                onClick = { onSearchActiveChange(true) },
                size = 40.dp,
                iconSize = 22.dp,
                containerColor = Color.Transparent,
                contentColor = Color.White,
                focusRequester = searchToggleRequester
            )
        }
    }
}
