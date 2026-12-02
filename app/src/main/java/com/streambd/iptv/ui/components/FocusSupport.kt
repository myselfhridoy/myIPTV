package com.streambd.iptv.ui.components

import androidx.compose.foundation.focusGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile

/**
 * True on Android TV / set-top boxes. Reads the app-wide DeviceProfile that
 * StreamBDPlayerTheme installs, so there is ONE answer to "is this a TV?".
 */
@Composable
fun rememberIsTv(): Boolean = LocalDeviceProfile.current.isTv

/**
 * Requests focus, retrying on every frame until the node is actually attached.
 *
 * `FocusRequester.requestFocus()` throws `IllegalStateException` while the
 * node is not attached yet. Inside an `AnimatedVisibility`, a dialog, or a
 * lazy list that is still measuring, "not attached yet" can last well past a
 * fixed `delay(100)` — and a single fire-and-forget `runCatching { … }` then
 * loses the focus silently, leaving a TV screen where the D-pad does nothing.
 * That is exactly how the player's channel drawer and the channel grids used
 * to fail on slow boxes.
 *
 * @return true as soon as focus was granted, false after [maxFrames] frames.
 */
suspend fun FocusRequester.awaitFocus(maxFrames: Int = 60): Boolean {
    repeat(maxFrames) {
        if (runCatching { requestFocus() }.isSuccess) return true
        withFrameNanos { }
    }
    return false
}

/**
 * AUTO FOCUS
 * ----------
 * Puts D-pad focus on this element as soon as it exists.
 *
 * • Runs on TV only by default — a phone never needs a focus ring.
 * • Retries frame by frame (see [awaitFocus]) instead of a one-shot request,
 *   so it survives slow first composition and lazy lists that attach late.
 * • [key] re-runs the request when its value changes — pass the item count (or
 *   any id) when the element appears only after data arrives, e.g.
 *   `Modifier.initialFocus(key = channels.size)`.
 * • Apply it BEFORE any clickable/focusable in the chain
 *   (components in this package already do that for you).
 *
 *     AppButton("Retry", onClick, Modifier.initialFocus())
 */
fun Modifier.initialFocus(
    enabled: Boolean = true,
    tvOnly: Boolean = true,
    key: Any? = null
): Modifier = composed {
    val isTv = rememberIsTv()
    val requester = remember { FocusRequester() }
    val shouldRequest by rememberUpdatedState(enabled && (isTv || !tvOnly))

    LaunchedEffect(shouldRequest, key) {
        if (shouldRequest) requester.awaitFocus()
    }
    this.focusRequester(requester)
}

/**
 * Marks a row / column / grid as one focus group.
 *
 * (It used to also call `focusRestorer()`. On Compose 1.6 that modifier loses
 * focus on Android TV when the remembered item has left a lazy list — the
 * focus ring "disappeared" until OK was pressed. Plain directional search
 * works reliably, so restoring is no longer attempted. The function name is
 * kept so existing call sites need no change.)
 */
fun Modifier.restoreFocus(): Modifier = this.focusGroup()
