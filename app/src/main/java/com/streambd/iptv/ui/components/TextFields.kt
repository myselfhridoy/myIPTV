package com.streambd.iptv.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.streambd.iptv.ui.theme.PlayzCardBg
import com.streambd.iptv.ui.theme.PlayzCardStroke
import com.streambd.iptv.ui.theme.PlayzPrimary
import com.streambd.iptv.ui.theme.PlayzTextPrimary
import com.streambd.iptv.ui.theme.PlayzTextSecondary
import com.streambd.iptv.ui.theme.PlayzToolbar

/**
 * Exact PlayZ TV Outlined TextInputLayout (`fragment_ns.xml`):
 *  • `#121A27` dark-navy fill, `#33FFFFFF` resting border, `#3A5BFE` focused border
 */
@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else 4,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    onDone: (() -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    tvButtonMode: Boolean = true
) {
    if (tvButtonMode && rememberIsTv()) {
        TvTextField(
            value = value,
            onValueChange = onValueChange,
            label = label,
            modifier = modifier,
            keyboardType = keyboardType,
            imeAction = imeAction,
            onDone = onDone,
            trailingIcon = trailingIcon
        )
        return
    }

    val focusManager = LocalFocusManager.current

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
        placeholder = placeholder?.let {
            { Text(it, color = PlayzTextSecondary) }
        },
        singleLine = singleLine,
        maxLines = maxLines,
        trailingIcon = trailingIcon,
        shape = RoundedCornerShape(10.dp),
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType,
            imeAction = imeAction
        ),
        keyboardActions = KeyboardActions(
            onDone = {
                if (onDone != null) onDone() else focusManager.clearFocus()
            }
        ),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Color.White,
            unfocusedTextColor = PlayzTextPrimary,
            focusedContainerColor = PlayzCardBg,
            unfocusedContainerColor = PlayzCardBg,
            focusedBorderColor = PlayzPrimary,
            unfocusedBorderColor = PlayzCardStroke,
            focusedLabelColor = PlayzPrimary,
            unfocusedLabelColor = PlayzTextSecondary,
            cursorColor = PlayzPrimary
        ),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
private fun TvTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier,
    keyboardType: KeyboardType,
    imeAction: ImeAction,
    onDone: (() -> Unit)?,
    trailingIcon: (@Composable () -> Unit)?
) {
    var isEditing by remember { mutableStateOf(false) }
    val editFocusRequester = remember { FocusRequester() }

    if (isEditing) {
        var hadFocus by remember { mutableStateOf(false) }
        AppTextField(
            value = value,
            onValueChange = onValueChange,
            label = label,
            keyboardType = keyboardType,
            imeAction = imeAction,
            onDone = onDone,
            trailingIcon = trailingIcon,
            tvButtonMode = false,
            modifier = modifier
                .fillMaxWidth()
                .focusRequester(editFocusRequester)
                .onFocusChanged { state ->
                    if (state.isFocused) {
                        hadFocus = true
                    } else if (hadFocus) {
                        hadFocus = false
                        isEditing = false
                    }
                }
        )
        LaunchedEffect(Unit) {
            runCatching { editFocusRequester.requestFocus() }
        }
    } else {
        FocusSurface(
            onClick = { isEditing = true },
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            containerColor = PlayzCardBg,
            focusedContainerColor = PlayzToolbar,
            restingBorderColor = PlayzCardStroke,
            ringColor = PlayzPrimary,
            focusScale = 1f,
            contentAlignment = Alignment.CenterStart,
            propagateMinConstraints = true
        ) { _ ->
            Row(
                modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 9.dp, bottom = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (value.isEmpty()) {
                        Text(
                            text = label,
                            color = PlayzTextSecondary,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    } else {
                        Text(
                            text = label,
                            color = PlayzPrimary,
                            style = MaterialTheme.typography.labelSmall
                        )
                        Text(
                            text = value,
                            color = PlayzTextPrimary,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                trailingIcon?.invoke()
            }
        }
    }
}
