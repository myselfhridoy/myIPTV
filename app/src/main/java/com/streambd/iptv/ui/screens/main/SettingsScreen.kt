package com.streambd.iptv.ui.screens.main

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.outlined.ExitToApp
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Copyright
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StayCurrentPortrait
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.streambd.iptv.BuildConfig
import com.streambd.iptv.data.models.TmdbMedia
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.components.PosterCard
import com.streambd.iptv.ui.components.ScreenHeader
import com.streambd.iptv.utils.MyListStore
import com.streambd.iptv.ui.components.FocusSurface
import com.streambd.iptv.ui.components.PremiumButton
import com.streambd.iptv.ui.components.PremiumDialogScaffold
import com.streambd.iptv.ui.components.initialFocus
import com.streambd.iptv.ui.navigation.AppMenuItem
import com.streambd.iptv.ui.theme.AppTheme
import com.streambd.iptv.ui.theme.PlayzAppGlassBrush
import com.streambd.iptv.ui.theme.PlayzCardBg
import com.streambd.iptv.ui.theme.PlayzCardStroke
import com.streambd.iptv.ui.theme.PlayzLiveRed
import com.streambd.iptv.ui.theme.PlayzPrimary
import com.streambd.iptv.ui.theme.PlayzTabActiveGlow
import com.streambd.iptv.ui.theme.PlayzTextPrimary
import com.streambd.iptv.ui.theme.PlayzTextSecondary
import com.streambd.iptv.ui.viewmodels.AddonSyncState

private const val ADMIN_PIN = "1624"

private val SettingCardShape = RoundedCornerShape(4.dp)

/**
 * More tab, restructured:
 *  • Two-line header (More + version subtitle + search)
 *  • Profile header block, then the real My List poster rail
 *    (persisted via MyListStore; honest empty text when empty)
 *  • Settings as a grouped 2-column tile grid; switches, Sync Addons,
 *    the plain Update App row, Exit and the hidden admin footer keep
 *    their exact callbacks/behaviour.
 *  • TV: two-pane — profile/My List left, settings grid right.
 */
@Composable
fun SettingsScreen(
    isTvModeEnabled: Boolean,
    isPortraitPlayerEnabled: Boolean,
    hasUpdateAvailable: Boolean = false,
    addonSyncState: AddonSyncState,
    onSyncAddons: () -> Unit,
    onOpenNetworkStream: () -> Unit,
    onMenuItem: (AppMenuItem) -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenMedia: (TmdbMedia) -> Unit = {},
    onOpenSearch: () -> Unit = {}
) {
    val d = AppTheme.dimens
    var tapCount by remember { mutableIntStateOf(0) }
    var lastTapMs by remember { mutableLongStateOf(0L) }
    var showAdminPinDialog by remember { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val isTv = LocalDeviceProfile.current.isTv
    val myList by MyListStore.items.collectAsStateWithLifecycle()
    LaunchedEffect(context) { MyListStore.ensureLoaded(context) }

    // Profile block + real My List rail (shared by mobile and TV pane).
    val profileContent: @Composable () -> Unit = {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(SettingCardShape)
                    .background(PlayzCardBg)
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(CircleShape)
                        .background(PlayzLiveRed),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "S",
                        color = Color.White,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "StreamBD IPTV",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Version ${BuildConfig.VERSION_NAME} · Live TV · Movies · Sports",
                        color = PlayzTextSecondary,
                        fontSize = 12.5.sp
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            Text(
                text = "My List",
                color = PlayzTextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 2.dp, bottom = 10.dp)
            )
            if (myList.isEmpty()) {
                Text(
                    text = "Titles you add with + My List will appear here.",
                    color = PlayzTextSecondary,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(start = 2.dp, bottom = 4.dp)
                )
            } else if (isTv) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .focusGroup(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    myList.forEach { media ->
                        PosterCard(
                            title = media.displayTitle,
                            imageUrl = media.posterUrlCompact.ifEmpty { media.posterUrl },
                            modifier = Modifier.width(120.dp),
                            onClick = { onOpenMedia(media) }
                        )
                    }
                }
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(items = myList, key = { "${it.id}_${it.isMovie}" }) { media ->
                        PosterCard(
                            title = media.displayTitle,
                            imageUrl = media.posterUrlCompact.ifEmpty { media.posterUrl },
                            modifier = Modifier.width(104.dp),
                            onClick = { onOpenMedia(media) }
                        )
                    }
                }
            }
        }
    }

    // Settings as a grouped 2-column tile grid (switches keep callbacks).
    fun LazyListScope.settingsItems() {
        item(key = "hdr_general") { SettingsSectionHeader("GENERAL") }
        item(key = "row_general") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SettingTile(
                    icon = Icons.Filled.PlayCircleOutline,
                    title = "Network Stream",
                    onClick = onOpenNetworkStream,
                    modifier = Modifier.weight(1f).initialFocus()
                )
                SettingTile(
                    icon = Icons.Filled.PlaylistAdd,
                    title = "Playlists",
                    onClick = { onMenuItem(AppMenuItem.Playlists) },
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(10.dp))
        }
        item(key = "set_sync_addons") {
            SyncAddonsCard(state = addonSyncState, onClick = onSyncAddons)
            Spacer(Modifier.height(10.dp))
        }
        item(key = "row_switches") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SettingSwitchTile(
                    icon = Icons.Outlined.StayCurrentPortrait,
                    title = "Portrait Playback",
                    subtitle = "Channels below video",
                    checked = isPortraitPlayerEnabled,
                    onCheckedChange = { onMenuItem(AppMenuItem.PortraitPlayer) },
                    modifier = Modifier.weight(1f)
                )
                SettingSwitchTile(
                    icon = Icons.Filled.LiveTv,
                    title = "TV Mode",
                    subtitle = "Fullscreen live on open",
                    checked = isTvModeEnabled,
                    onCheckedChange = { onMenuItem(AppMenuItem.TvMode) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item(key = "hdr_community") {
            Spacer(Modifier.height(10.dp))
            SettingsSectionHeader("COMMUNITY")
        }
        item(key = "row_community") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SettingTile(
                    icon = Icons.AutoMirrored.Filled.Send,
                    title = "Join Channel",
                    onClick = { onMenuItem(AppMenuItem.JoinUs) },
                    modifier = Modifier.weight(1f)
                )
                SettingTile(
                    icon = Icons.Outlined.Notifications,
                    title = "Notice & Updates",
                    onClick = { onMenuItem(AppMenuItem.Notice) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item(key = "hdr_app") {
            Spacer(Modifier.height(10.dp))
            SettingsSectionHeader("APP")
        }
        item(key = "row_app") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SettingTile(
                    icon = Icons.Outlined.Copyright,
                    title = "Copyright",
                    subtitle = "Information",
                    onClick = { onMenuItem(AppMenuItem.Copyright) },
                    modifier = Modifier.weight(1f)
                )
                SettingTile(
                    icon = Icons.Outlined.Share,
                    title = "Share",
                    subtitle = "With friends",
                    onClick = { onMenuItem(AppMenuItem.Share) },
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(10.dp))
        }
        // Update App row: plain like the other rows; highlighted teal-blue + "New" ONLY when update exists!
        item(key = "set_update") {
            val cardBg = if (hasUpdateAvailable) Color(0xFF0E2B3A) else Color.Transparent
            val cardBorder = if (hasUpdateAvailable) Color(0xFF28859A) else Color.Transparent
            val accentColor = if (hasUpdateAvailable) PlayzPrimary else PlayzTextPrimary
            val iconTint = if (hasUpdateAvailable) PlayzPrimary else Color(0xFFB3B3B3)
            val chevronTint = if (hasUpdateAvailable) PlayzPrimary else PlayzTextSecondary

            FocusSurface(
                onClick = { onMenuItem(AppMenuItem.CheckUpdate) },
                modifier = Modifier.fillMaxWidth(),
                shape = SettingCardShape,
                containerColor = cardBg,
                focusedContainerColor = if (hasUpdateAvailable) Color(0xFF154354) else PlayzTabActiveGlow,
                restingBorderColor = cardBorder,
                ringColor = PlayzPrimary,
                focusScale = 1f,
                contentAlignment = Alignment.CenterStart,
                propagateMinConstraints = true
            ) { _ ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.width(16.dp))
                    Text(
                        text = "Update App",
                        color = accentColor,
                        fontSize = 15.sp,
                        fontWeight = if (hasUpdateAvailable) FontWeight.SemiBold else FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    if (hasUpdateAvailable) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(100.dp))
                                .background(Color(0xFF154354))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "New",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                    } else {
                        Text(
                            text = "v${BuildConfig.VERSION_NAME}",
                            color = PlayzTextSecondary,
                            fontSize = 12.sp
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = chevronTint,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // Signature PlayZ Standalone Red Exit Card (Screenshot 13)
        item(key = "set_exit") {
            Spacer(Modifier.height(4.dp))
            FocusSurface(
                onClick = { onMenuItem(AppMenuItem.Exit) },
                modifier = Modifier.fillMaxWidth(),
                shape = SettingCardShape,
                containerColor = Color.Transparent,
                focusedContainerColor = PlayzLiveRed.copy(alpha = 0.22f),
                restingBorderColor = Color.Transparent,
                ringColor = PlayzLiveRed,
                focusScale = 1f,
                contentAlignment = Alignment.CenterStart,
                propagateMinConstraints = true
            ) { _ ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ExitToApp,
                        contentDescription = null,
                        tint = PlayzLiveRed,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(16.dp))
                    Text(
                        text = "Exit Application",
                        color = PlayzLiveRed,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Hidden 10-tap Admin PIN trigger on version footer (PIN: 1624)
        item(key = "version_footer") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 8.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        val now = System.currentTimeMillis()
                        tapCount = if (now - lastTapMs < 2000L) tapCount + 1 else 1
                        lastTapMs = now
                        if (tapCount >= 10) {
                            tapCount = 0
                            pinInput = ""
                            pinError = false
                            showAdminPinDialog = true
                        }
                    }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "StreamBD • v${BuildConfig.VERSION_NAME}",
                    color = PlayzTextSecondary.copy(alpha = 0.7f),
                    fontSize = 12.sp
                )
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PlayzAppGlassBrush)
    ) {
        ScreenHeader(
            title = "More",
            subtitle = "StreamBD · v${BuildConfig.VERSION_NAME}",
            onSearch = onOpenSearch
        )

        if (isTv) {
            // TV two-pane: profile + My List left, settings grid right.
            Row(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .weight(0.38f)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 34.dp, end = 12.dp, top = 12.dp, bottom = 36.dp)
                ) {
                    profileContent()
                }
                LazyColumn(
                    modifier = Modifier
                        .weight(0.62f)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        end = 34.dp,
                        top = 12.dp,
                        bottom = 36.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    settingsItems()
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 14.dp,
                    end = 14.dp,
                    top = 8.dp,
                    bottom = d.bottomBarClearance
                ),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                item(key = "profile_block") {
                    profileContent()
                    Spacer(Modifier.height(18.dp))
                }
                settingsItems()
            }
        }
    }


    if (showAdminPinDialog) {
        val verifyPin: () -> Unit = {
            if (pinInput.trim() == ADMIN_PIN) {
                showAdminPinDialog = false
                pinInput = ""
                pinError = false
                onOpenAdmin()
            } else {
                pinError = true
                pinInput = ""
            }
        }

        PremiumDialogScaffold(
            title = "Admin Access",
            subtitle = "Enter the 4-digit PIN to open Admin Converter.",
            icon = Icons.Filled.Lock,
            iconBgColor = PlayzPrimary,
            outlined = true,
            maxWidth = 340.dp,
            onDismiss = {
                showAdminPinDialog = false
                pinInput = ""
                pinError = false
            },
            actions = {
                PremiumButton("CANCEL", {
                    showAdminPinDialog = false
                    pinInput = ""
                    pinError = false
                })
                PremiumButton("UNLOCK", verifyPin, primary = true)
            }
        ) {
            OutlinedTextField(
                value = pinInput,
                onValueChange = { raw ->
                    val digits = raw.filter { it.isDigit() }.take(4)
                    pinInput = digits
                    if (pinError) pinError = false
                },
                label = { Text("Enter PIN") },
                singleLine = true,
                isError = pinError,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.NumberPassword,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { verifyPin() }),
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = PlayzTextPrimary,
                    focusedContainerColor = PlayzCardBg,
                    unfocusedContainerColor = PlayzCardBg,
                    focusedBorderColor = PlayzPrimary,
                    unfocusedBorderColor = PlayzCardStroke,
                    errorBorderColor = PlayzLiveRed,
                    focusedLabelColor = PlayzPrimary,
                    unfocusedLabelColor = PlayzTextSecondary,
                    cursorColor = PlayzPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .initialFocus(tvOnly = false)
            )
            if (pinError) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Incorrect PIN. Please try again.",
                    color = PlayzLiveRed,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        text = title,
        color = PlayzTextSecondary,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.6.sp,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 2.dp)
    )
}

@Composable
private fun SyncAddonsCard(state: AddonSyncState, onClick: () -> Unit) {
    val syncing = state is AddonSyncState.Syncing
    val subtitle = when (state) {
        AddonSyncState.Idle -> "Refresh the VOD addon list and scripts"
        AddonSyncState.Syncing -> "Refreshing the VOD addon registry…"
        is AddonSyncState.Success ->
            "Registry synced: ${state.total} addons (${state.enabled} enabled). Scripts reload with the next source search."
        is AddonSyncState.Failure -> "Sync failed: ${state.message}"
    }
    FocusSurface(
        onClick = onClick,
        enabled = !syncing,
        role = Role.Button,
        modifier = Modifier.fillMaxWidth(),
        shape = SettingCardShape,
        containerColor = Color.Transparent,
        focusedContainerColor = PlayzTabActiveGlow,
        restingBorderColor = Color.Transparent,
        ringColor = PlayzPrimary,
        focusScale = 1f,
        contentAlignment = Alignment.CenterStart,
        propagateMinConstraints = true
    ) { _ ->
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.Refresh,
                contentDescription = null,
                tint = PlayzPrimary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Sync Addons",
                    color = PlayzTextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = subtitle,
                    color = if (state is AddonSyncState.Failure) PlayzLiveRed else PlayzTextSecondary,
                    fontSize = 12.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
            }
            if (syncing) {
                Spacer(Modifier.width(12.dp))
                CircularProgressIndicator(
                    color = PlayzPrimary,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(20.dp).semantics { contentDescription = "Syncing addons" }
                )
            }
        }
    }
}

/** Plain settings row icon (approved design: no coloured tiles). */
@Composable
private fun SettingIconTile(icon: ImageVector) {
    Icon(
        imageVector = icon,
        contentDescription = null,
        tint = Color(0xFFB3B3B3),
        modifier = Modifier.size(24.dp)
    )
}

/** One tile in the 2-column settings grid: icon, title, optional subtitle. */
@Composable
private fun SettingTile(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null
) {
    FocusSurface(
        onClick = onClick,
        modifier = modifier.height(104.dp),
        shape = SettingCardShape,
        containerColor = PlayzCardBg,
        focusedContainerColor = PlayzTabActiveGlow,
        restingBorderColor = PlayzCardStroke,
        ringColor = Color.White,
        contentAlignment = Alignment.TopStart,
        propagateMinConstraints = true
    ) { _ ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SettingIconTile(icon = icon)
                Spacer(Modifier.weight(1f))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = PlayzTextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = title,
                color = PlayzTextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = PlayzTextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** Switch tile in the 2-column grid; whole tile toggles, switch shows state. */
@Composable
private fun SettingSwitchTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    FocusSurface(
        onClick = { onCheckedChange(!checked) },
        modifier = modifier.height(118.dp),
        shape = SettingCardShape,
        containerColor = PlayzCardBg,
        focusedContainerColor = PlayzTabActiveGlow,
        restingBorderColor = PlayzCardStroke,
        ringColor = Color.White,
        contentAlignment = Alignment.TopStart,
        propagateMinConstraints = true
    ) { _ ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SettingIconTile(icon = icon)
                Spacer(Modifier.weight(1f))
                Switch(
                    checked = checked,
                    onCheckedChange = onCheckedChange,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = PlayzPrimary,
                        uncheckedThumbColor = Color.White,
                        uncheckedTrackColor = Color(0xFF475569),
                        uncheckedBorderColor = Color.Transparent
                    )
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = title,
                color = PlayzTextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = PlayzTextSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
