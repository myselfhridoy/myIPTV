package com.streambd.iptv.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.streambd.iptv.ui.theme.GlassFillSubtle
import com.streambd.iptv.ui.theme.GlassOverlayDark

@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    singleLine: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Default,
    onDone: (() -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    tvTwoStep: Boolean = true
) {
    val scheme = MaterialTheme.colorScheme
    val isTv = rememberIsTv()
    var editingOnTv by remember { mutableStateOf(false) }

    if (isTv && tvTwoStep && !editingOnTv) {
        FocusSurface(
            onClick = { editingOnTv = true },
            modifier = modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            containerColor = GlassFillSubtle,
            focusedContainerColor = scheme.surfaceVariant,
            specularBorder = true,
            focusScale = 1f,
            contentAlignment = Alignment.CenterStart,
            propagateMinConstraints = true
        ) { _ ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = label,
                        color = scheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = value.ifEmpty { placeholder ?: "Press OK to enter" },
                        color = if (value.isNotEmpty()) Color.White else scheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = if (singleLine) 1 else 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (trailingIcon != null) trailingIcon()
            }
        }
        return
    }

    val fieldFocus = remember { FocusRequester() }
    var hadFocus by remember { mutableStateOf(false) }
    if (isTv && editingOnTv) {
        LaunchedEffect(Unit) { runCatching { fieldFocus.requestFocus() } }
    }

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it, color = scheme.onSurfaceVariant) } },
        trailingIcon = trailingIcon,
        singleLine = singleLine,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.White),
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType,
            imeAction = if (isTv && imeAction == ImeAction.Default) ImeAction.Done else imeAction
        ),
        keyboardActions = KeyboardActions(
            onDone = {
                editingOnTv = false
                onDone?.invoke()
            }
        ),
        shape = MaterialTheme.shapes.medium,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Color.White,
            unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
            focusedLabelColor = Color.White,
            unfocusedLabelColor = scheme.onSurfaceVariant,
            focusedContainerColor = GlassOverlayDark,
            unfocusedContainerColor = GlassFillSubtle,
            cursorColor = Color.White,
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White
        ),
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isTv && editingOnTv) Modifier
                    .focusRequester(fieldFocus)
                    .onFocusChanged {
                        if (it.isFocused) hadFocus = true
                        else if (hadFocus) editingOnTv = false
                    }
                else Modifier
            )
    )
}
