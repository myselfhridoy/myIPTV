package com.streambd.iptv.ui.components

import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.streambd.iptv.ui.theme.AppTheme
import kotlinx.coroutines.delay

/** Material 3 pill search text field. */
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
    val scheme = MaterialTheme.colorScheme
    val requester = remember { FocusRequester() }
    val pillShape = RoundedCornerShape(28.dp)

    if (autoFocus) {
        LaunchedEffect(Unit) {
            delay(80)
            runCatching { requester.requestFocus() }
        }
    }

    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier
            .fillMaxWidth()
            .focusRequester(requester)
            .onFocusChanged { onFocusChanged?.invoke(it.isFocused) },
        singleLine = true,
        shape = pillShape,
        placeholder = {
            Text(
                text = placeholder,
                color = scheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        },
        trailingIcon = if (query.isNotEmpty()) {
            {
                M3TonalIconButton(
                    icon = Icons.Default.Close,
                    contentDescription = "Clear search",
                    onClick = { onQueryChange("") },
                    containerColor = Color.Transparent,
                    size = 36.dp,
                    iconSize = 18.dp
                )
            }
        } else null,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch?.invoke() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = scheme.onSurface,
            unfocusedTextColor = scheme.onSurface,
            focusedContainerColor = scheme.surfaceContainerHigh,
            unfocusedContainerColor = scheme.surfaceContainerHigh,
            focusedBorderColor = scheme.primary,
            unfocusedBorderColor = Color.Transparent,
            cursorColor = scheme.primary
        )
    )
}

/** Dedicated M3 search screen top bar. */
@Composable
fun SearchHeader(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    onSearch: (() -> Unit)? = null
) {
    val d = AppTheme.dimens
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = d.screenPaddingH, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        M3TonalIconButton(
            icon = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "Close search",
            onClick = onClose,
            size = 44.dp
        )
        Spacer(Modifier.width(10.dp))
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
 * Material 3 Top Bar with expanding pill Search Bar (used on sub-screens like
 * category channels & playlist channels).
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
    onSearchFieldFocusChanged: ((Boolean) -> Unit)? = null
) {
    val d = AppTheme.dimens
    val scheme = MaterialTheme.colorScheme

    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .heightIn(min = d.topBarHeight)
            .padding(horizontal = d.screenPaddingH, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (navigationIcon != null && onNavigationClick != null &&
            (!searchActive || keepNavigationWhileSearching)
        ) {
            M3TonalIconButton(
                icon = navigationIcon,
                contentDescription = navigationDescription,
                onClick = onNavigationClick,
                size = 42.dp
            )
            Spacer(Modifier.width(12.dp))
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
                Spacer(Modifier.width(8.dp))
                M3TonalIconButton(
                    icon = Icons.Default.Close,
                    contentDescription = "Close search",
                    onClick = {
                        onQueryChange("")
                        onSearchActiveChange(false)
                    },
                    size = 42.dp
                )
            }
        } else {
            Text(
                text = title,
                color = scheme.onBackground,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() }
            )
            Spacer(Modifier.width(10.dp))
            M3TonalIconButton(
                icon = Icons.Default.Search,
                contentDescription = "Search",
                onClick = { onSearchActiveChange(true) },
                size = 42.dp
            )
        }
    }
}
