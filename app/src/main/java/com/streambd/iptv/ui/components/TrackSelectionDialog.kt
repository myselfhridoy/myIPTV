package com.streambd.iptv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.theme.PlayzNavInactive
import com.streambd.iptv.ui.theme.PlayzPrimary
import com.streambd.iptv.ui.theme.PlayzSurface
import com.streambd.iptv.ui.theme.PlayzTextPrimary
import com.streambd.iptv.ui.theme.PlayzTextSecondary
import kotlinx.coroutines.delay
import java.util.Locale

private data class TrackOption(
    val group: Tracks.Group,
    val index: Int,
    val title: String,
    val subtitle: String?,
    val selected: Boolean
)

/**
 * Exact PlayZ TV Track Selection Dialog (Screenshot 4):
 *  • `#17212B` dark dialog (`4dp` crisp corners) with `#121A27` header tab strip (`VIDEO | AUDIO | TEXT`)
 *  • Active tab in crisp `#3A5BFE` Royal Blue
 *  • `None` / `Auto` radio buttons + individual track checkboxes (`FocusSurface` for full Android TV D-pad support!)
 *  • Bottom-right crisp white `CANCEL` & `OK` buttons
 */
@Composable
fun TrackSelectionDialog(
    player: Player,
    onDismiss: () -> Unit
) {
    val isTv = LocalDeviceProfile.current.isTv
    var tracks by remember { mutableStateOf(player.currentTracks) }
    var params by remember { mutableStateOf(player.trackSelectionParameters) }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onTracksChanged(newTracks: Tracks) { tracks = newTracks }
            override fun onTrackSelectionParametersChanged(p: TrackSelectionParameters) {
                params = p
            }
        }
        tracks = player.currentTracks
        params = player.trackSelectionParameters
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    val availableTabs = listOf(C.TRACK_TYPE_VIDEO, C.TRACK_TYPE_AUDIO, C.TRACK_TYPE_TEXT)
        .filter { type -> tracks.groups.any { it.type == type } }

    var selectedTab by remember { mutableStateOf(C.TRACK_TYPE_VIDEO) }
    val activeTab = if (selectedTab in availableTabs) selectedTab else availableTabs.firstOrNull()

    val options = remember(tracks, params, activeTab) {
        if (activeTab == null) emptyList() else buildOptions(activeTab, tracks, params)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .widthIn(max = 340.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(4.dp),
            color = PlayzSurface,
            shadowElevation = 20.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (activeTab == null) {
                    Text(
                        text = "No tracks available yet. Try again once playback starts.",
                        color = PlayzTextSecondary,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(22.dp)
                    )
                } else {
                    // Exact PlayZ Top Tab Strip: VIDEO | AUDIO | TEXT
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF121A27))
                            .padding(vertical = 10.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        availableTabs.forEach { type ->
                            val isTabSelected = type == activeTab
                            val tabLabel = when (type) {
                                C.TRACK_TYPE_VIDEO -> "VIDEO"
                                C.TRACK_TYPE_AUDIO -> "AUDIO"
                                else -> "TEXT"
                            }
                            FocusSurface(
                                onClick = { selectedTab = type },
                                shape = RoundedCornerShape(6.dp),
                                containerColor = Color.Transparent,
                                focusedContainerColor = PlayzPrimary,
                                showRing = false,
                                focusScale = 1f
                            ) { focused ->
                                Text(
                                    text = tabLabel,
                                    color = when {
                                        focused -> Color.White
                                        isTabSelected -> PlayzPrimary
                                        else -> PlayzNavInactive
                                    },
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.7.sp,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    val isDisabled = activeTab in params.disabledTrackTypes
                    val isAuto = !isDisabled && params.overrides.values.none { it.type == activeTab }
                    val listState = rememberLazyListState()
                    val listFocus = remember { FocusRequester() }

                    LaunchedEffect(activeTab, isTv, options.size) {
                        // Dialogs are created in their own window; the row often
                        // attaches a few frames late, so the old one-shot
                        // request (inside runCatching) simply did nothing and
                        // the dialog was undriveable by remote.
                        if (isTv) listFocus.awaitFocus()
                    }

                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = rememberDialogListMaxHeight(280.dp))
                            .padding(vertical = 6.dp)
                    ) {
                        item(key = "none_$activeTab") {
                            PlayzTrackRadioRow(
                                label = "None",
                                selected = isDisabled,
                                useCheckbox = false,
                                onClick = {
                                    player.trackSelectionParameters = player.trackSelectionParameters
                                        .buildUpon()
                                        .clearOverridesOfType(activeTab)
                                        .setTrackTypeDisabled(activeTab, true)
                                        .build()
                                    onDismiss()
                                }
                            )
                        }

                        item(key = "auto_$activeTab") {
                            PlayzTrackRadioRow(
                                label = "Auto",
                                selected = isAuto,
                                useCheckbox = false,
                                focusRequester = if (isTv) listFocus else null,
                                onClick = {
                                    player.trackSelectionParameters = player.trackSelectionParameters
                                        .buildUpon()
                                        .clearOverridesOfType(activeTab)
                                        .setTrackTypeDisabled(activeTab, false)
                                        .build()
                                    onDismiss()
                                }
                            )
                        }

                        itemsIndexed(options, key = { i, _ -> "${activeTab}_$i" }) { _, option ->
                            PlayzTrackRadioRow(
                                label = option.title,
                                selected = option.selected,
                                useCheckbox = true,
                                onClick = {
                                    player.trackSelectionParameters = player.trackSelectionParameters
                                        .buildUpon()
                                        .setTrackTypeDisabled(activeTab, false)
                                        .setOverrideForType(
                                            TrackSelectionOverride(option.group.mediaTrackGroup, option.index)
                                        )
                                        .build()
                                    onDismiss()
                                }
                            )
                        }
                    }
                }

                // Bottom-right `CANCEL`  `OK`
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    FocusSurface(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(6.dp),
                        containerColor = Color.Transparent,
                        focusedContainerColor = PlayzPrimary,
                        showRing = false,
                        focusScale = 1f
                    ) { _ ->
                        Text(
                            text = "CANCEL",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    FocusSurface(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(6.dp),
                        containerColor = Color.Transparent,
                        focusedContainerColor = PlayzPrimary,
                        showRing = false,
                        focusScale = 1f
                    ) { _ ->
                        Text(
                            text = "OK",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayzTrackRadioRow(
    label: String,
    selected: Boolean,
    useCheckbox: Boolean,
    onClick: () -> Unit,
    focusRequester: FocusRequester? = null
) {
    FocusSurface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(0.dp),
        containerColor = Color.Transparent,
        focusedContainerColor = PlayzPrimary.copy(alpha = 0.28f),
        showRing = false,
        focusScale = 1f,
        focusRequester = focusRequester,
        contentAlignment = Alignment.CenterStart,
        propagateMinConstraints = true
    ) { _ ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 12.dp, top = 3.dp, bottom = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = PlayzTextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (useCheckbox) {
                Checkbox(
                    checked = selected,
                    onCheckedChange = null,
                    colors = CheckboxDefaults.colors(
                        checkedColor = PlayzPrimary,
                        checkmarkColor = Color.White,
                        uncheckedColor = Color.White.copy(alpha = 0.8f)
                    )
                )
            } else {
                RadioButton(
                    selected = selected,
                    onClick = null,
                    colors = RadioButtonDefaults.colors(
                        selectedColor = PlayzPrimary,
                        unselectedColor = Color.White.copy(alpha = 0.8f)
                    )
                )
            }
        }
    }
}

private fun buildOptions(type: Int, tracks: Tracks, params: TrackSelectionParameters): List<TrackOption> {
    val typeDisabled = type in params.disabledTrackTypes
    val raw = mutableListOf<TrackOption>()

    tracks.groups.filter { it.type == type }.forEach { group ->
        val override = params.overrides[group.mediaTrackGroup]
        for (i in 0 until group.length) {
            if (!group.isTrackSupported(i, true)) continue
            val selected = if (type == C.TRACK_TYPE_TEXT) {
                !typeDisabled && group.isTrackSelected(i)
            } else {
                !typeDisabled && override?.trackIndices?.contains(i) == true
            }
            raw += describe(group, i, type, selected)
        }
    }

    val counts = raw.groupingBy { it.title }.eachCount()
    val seen = mutableMapOf<String, Int>()
    return raw.map { option ->
        if ((counts[option.title] ?: 0) > 1) {
            val n = (seen[option.title] ?: 0) + 1
            seen[option.title] = n
            option.copy(title = "${option.title} $n")
        } else option
    }
}

private fun describe(group: Tracks.Group, index: Int, type: Int, selected: Boolean): TrackOption {
    val format = group.getTrackFormat(index)
    val language = languageName(format)
    val label = format.label?.takeIf { it.isNotBlank() }
    return when (type) {
        C.TRACK_TYPE_VIDEO -> {
            val hasSize = format.width > 0 && format.height > 0
            val bitrate = format.bitrate.takeIf { it > 0 }
                ?.let { String.format(Locale.US, "%.2f Mbps", it / 1_000_000.0) }
            val title = buildString {
                if (hasSize) append("${format.width} × ${format.height}") else append("Video")
                if (bitrate != null) append(", $bitrate")
            }
            TrackOption(group, index, title = title, subtitle = null, selected = selected)
        }
        C.TRACK_TYPE_AUDIO -> {
            val title = listOfNotNull(
                language ?: label ?: "Audio",
                codecName(format.sampleMimeType)
            ).joinToString(", ")
            TrackOption(group, index, title = title, subtitle = null, selected = selected)
        }
        else -> {
            val title = language ?: label ?: "Subtitle"
            TrackOption(group, index, title = title, subtitle = null, selected = selected)
        }
    }
}

private fun languageName(format: Format): String? {
    val lang = format.language
    if (lang.isNullOrBlank() || lang == C.LANGUAGE_UNDETERMINED) return null
    val normalized = when (lang.lowercase()) {
        "eng" -> "en"
        "ben" -> "bn"
        "hin" -> "hi"
        "ara" -> "ar"
        "spa" -> "es"
        "fra", "fre" -> "fr"
        "deu", "ger" -> "de"
        "jpn" -> "ja"
        "kor" -> "ko"
        "zho", "chi" -> "zh"
        else -> lang
    }
    val name = Locale.forLanguageTag(normalized).getDisplayLanguage(Locale.getDefault())
    return name.takeIf { it.isNotBlank() } ?: lang
}

private fun codecName(mime: String?): String? = when (mime) {
    MimeTypes.VIDEO_H264 -> "H.264"
    MimeTypes.VIDEO_H265 -> "HEVC"
    MimeTypes.VIDEO_AV1 -> "AV1"
    MimeTypes.VIDEO_VP9 -> "VP9"
    MimeTypes.AUDIO_AAC -> "AAC"
    MimeTypes.AUDIO_AC3 -> "AC3"
    MimeTypes.AUDIO_E_AC3 -> "E-AC3"
    MimeTypes.AUDIO_MPEG -> "MP3"
    MimeTypes.AUDIO_OPUS -> "Opus"
    else -> null
}
