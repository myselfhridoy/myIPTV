package com.streambd.iptv.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.streambd.iptv.ui.theme.AppTheme
import com.streambd.iptv.ui.theme.GlassOverlayDark
import com.streambd.iptv.ui.theme.GlassOverlaySoft

private val SearchPillShape = RoundedCornerShape(50)

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun AppSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    onFocusChanged: (Boolean) -> Unit = {},
    autoFocus: Boolean = true,
    onSearch: (() -> Unit)? = null
) {
    val scheme = MaterialTheme.colorScheme
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val ownRequester = remember { FocusRequester() }
    val requester = focusRequester ?: ownRequester

    LaunchedEffect(autoFocus) {
        if (autoFocus) {
            withFrameNanos { }
            runCatching { requester.requestFocus() }
        }
    }

    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = {
            Text(
                text = placeholder,
                color = scheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.8f),
                modifier = Modifier.size(20.dp)
            )
        },
        trailingIcon = {
            AppIconButton(
                icon = Icons.Default.Close,
                contentDescription = if (query.isEmpty()) "Close search" else "Clear search",
                onClick = { if (query.isNotEmpty()) onQueryChange("") else onClose() },
                tint = scheme.onSurfaceVariant
            )
        },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color.White),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = {
            keyboard?.hide()
            if (onSearch != null) onSearch()
            else focusManager.moveFocus(FocusDirection.Down)
        }),
        shape = SearchPillShape,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Color.White,
            unfocusedBorderColor = Color.White.copy(alpha = 0.22f),
            focusedContainerColor = GlassOverlayDark,
            unfocusedContainerColor = GlassOverlaySoft,
            cursorColor = Color.White,
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White
        ),
        modifier = modifier
            .focusRequester(requester)
            .onFocusChanged { onFocusChanged(it.isFocused) }
    )
}

@Composable
fun SearchHeader(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    onFocusChanged: (Boolean) -> Unit = {},
    autoFocus: Boolean = true,
    onSearch: (() -> Unit)? = null
) {
    val d = AppTheme.dimens
    Column(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = d.topBarHeight)
                .padding(horizontal = d.screenPaddingH, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppSearchField(
                query = query,
                onQueryChange = onQueryChange,
                placeholder = placeholder,
                onClose = onClose,
                focusRequester = focusRequester,
                onFocusChanged = onFocusChanged,
                autoFocus = autoFocus,
                onSearch = onSearch,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * Edge-to-edge Liquid Glass top header with seamless inline search pill.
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
    navigationDescription: String? = null,
    onNavigationClick: (() -> Unit)? = null,
    keepNavigationWhileSearching: Boolean = false,
    showSearchButton: Boolean = true,
    onSearchFieldFocusChanged: (Boolean) -> Unit = {}
) {
    val d = AppTheme.dimens
    val showNav = navigationIcon != null && onNavigationClick != null &&
        (!searchActive || keepNavigationWhileSearching)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .heightIn(min = d.topBarHeight)
            .padding(horizontal = d.screenPaddingH, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showNav) {
            GlassCircleButton(
                icon = navigationIcon!!,
                contentDescription = navigationDescription ?: "",
                onClick = onNavigationClick!!,
                containerColor = GlassOverlaySoft
            )
            Spacer(Modifier.width(12.dp))
        }

        if (searchActive) {
            AppSearchField(
                query = query,
                onQueryChange = onQueryChange,
                placeholder = searchPlaceholder,
                onClose = {
                    onQueryChange("")
                    onSearchActiveChange(false)
                },
                onFocusChanged = onSearchFieldFocusChanged,
                modifier = Modifier.weight(1f)
            )
        } else {
            Text(
                text = title,
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() }
            )
            if (showSearchButton) {
                GlassPillButton(
                    label = "Search",
                    icon = Icons.Default.Search,
                    onClick = { onSearchActiveChange(true) }
                )
            }
        }
    }
}
