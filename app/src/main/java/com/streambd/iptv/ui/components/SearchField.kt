package com.streambd.iptv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.clip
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
import com.streambd.iptv.ui.theme.FlixooBlack
import com.streambd.iptv.ui.theme.FlixooDivider
import com.streambd.iptv.ui.theme.FlixooGlass20
import com.streambd.iptv.ui.theme.FlixooPrimary
import kotlinx.coroutines.delay

/**
 * Exact Flixoo `CustomModifiedTextField` Search Input:
 *  • `6.dp` crisp corners, `#000000` fill
 *  • `white 30%` resting border, `#D50055` focused border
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
    val fieldShape = RoundedCornerShape(6.dp)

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
        shape = fieldShape,
        placeholder = {
            Text(
                text = placeholder,
                color = Color.White.copy(alpha = 0.50f),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.72f),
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
            focusedContainerColor = FlixooBlack,
            unfocusedContainerColor = FlixooBlack,
            focusedBorderColor = FlixooPrimary,
            unfocusedBorderColor = Color.White.copy(alpha = 0.30f),
            cursorColor = FlixooPrimary
        )
    )
}

/** Dedicated Flixoo search screen top bar. */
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
            .background(FlixooBlack)
            .statusBarsPadding()
            .padding(horizontal = d.screenPaddingH, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        M3TonalIconButton(
            icon = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "Close search",
            onClick = onClose,
            containerColor = FlixooGlass20,
            contentColor = Color.White,
            size = 40.dp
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
 * Exact Flixoo Top Bar with inline search toggle (`tv_channels_view_all_screen.dart`):
 *  • Left translucent pill (`white 20%`) with back icon + title
 *  • Right circular translucent search icon (`38.dp`) that swaps into Flixoo bordered search field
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

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(FlixooBlack)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = d.topBarHeight)
                .padding(horizontal = d.screenPaddingH, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (searchActive) {
                if (navigationIcon != null && onNavigationClick != null && keepNavigationWhileSearching) {
                    M3TonalIconButton(
                        icon = navigationIcon,
                        contentDescription = navigationDescription,
                        onClick = onNavigationClick,
                        containerColor = FlixooGlass20,
                        contentColor = Color.White,
                        size = 38.dp
                    )
                    Spacer(Modifier.width(10.dp))
                }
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
                        containerColor = FlixooGlass20,
                        contentColor = Color.White,
                        size = 38.dp
                    )
                }
            } else {
                if (navigationIcon != null && onNavigationClick != null) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(100.dp))
                            .background(FlixooGlass20)
                            .clickable(onClick = onNavigationClick)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = navigationIcon,
                            contentDescription = navigationDescription,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = title,
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.semantics { heading() }
                        )
                    }
                    Spacer(Modifier.weight(1f))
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
                }

                Spacer(Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(FlixooGlass20)
                        .clickable { onSearchActiveChange(true) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
        HorizontalDivider(
            color = FlixooDivider,
            thickness = 0.8.dp,
            modifier = Modifier.padding(horizontal = d.screenPaddingH)
        )
    }
}
