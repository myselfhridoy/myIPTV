package com.streambd.iptv.ui.screens.main

import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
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
import com.streambd.iptv.ui.theme.PlayzToolbar
import com.streambd.iptv.ui.viewmodels.AddonSyncState

private const val ADMIN_PIN = "1624"

private val SettingCardBorder = Color(0xFF263349)
private val SettingCardShape = RoundedCornerShape(14.dp)

/**
 * Exact PlayZ TV Settings Tab (`fragment_settings.xml` — Screenshots 12 & 13):
 *  • Flat `#1E2638` top toolbar (`Settings`)
 *  • Uppercase section eyebrows (`GENERAL`, `COMMUNITY`, `APP`)
 *  • Rounded `#121A27` bordered pill cards with icons, chevrons & `#3A5BFE` switches (TV D-pad ready)
 *  • Highlighted teal-blue `Update App` card with version badge + standalone red `Exit Application` card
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
    onOpenAdmin: () -> Unit
) {
    val d = AppTheme.dimens
    var tapCount by remember { mutableIntStateOf(0) }
    var lastTapMs by remember { mutableLongStateOf(0L) }
    var showAdminPinDialog by remember { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PlayzAppGlassBrush)
    ) {
        // PlayZ Flat `#1E2638` Top Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PlayzToolbar)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Settings",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 14.dp,
                end = 14.dp,
                top = 12.dp,
                bottom = d.bottomBarClearance
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "profile_card") {
                // App profile header: red avatar tile + name + version.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color(0x14FFFFFF))
                        .border(1.dp, Color(0x2EFFFFFF), RoundedCornerShape(24.dp))
                        .padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(PlayzLiveRed),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "S",
                            color = Color.White,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(
                            text = "StreamBD IPTV",
                            color = Color.White,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Version ${BuildConfig.VERSION_NAME} · Live TV · Movies · Sports",
                            color = PlayzTextSecondary,
                            fontSize = 12.5.sp
                        )
                    }
                }
            }

            item(key = "hdr_general") {
                SettingsSectionHeader("GENERAL")
            }

            item(key = "set_stream") {
                PlayzSettingNavCard(
                    icon = Icons.Filled.PlayCircleOutline,
                    title = "Network Stream",
                    onClick = onOpenNetworkStream,
                    modifier = Modifier.initialFocus()
                )
            }

            item(key = "set_playlists") {
                PlayzSettingNavCard(
                    icon = Icons.Filled.PlaylistAdd,
                    title = "Playlists",
                    onClick = { onMenuItem(AppMenuItem.Playlists) }
                )
            }

            item(key = "set_sync_addons") {
                SyncAddonsCard(state = addonSyncState, onClick = onSyncAddons)
            }

            item(key = "set_portrait") {
                PlayzSettingSwitchCard(
                    icon = Icons.Outlined.StayCurrentPortrait,
                    title = "Portrait Playback",
                    subtitle = "Show channels & servers below video in portrait",
                    checked = isPortraitPlayerEnabled,
                    onCheckedChange = { onMenuItem(AppMenuItem.PortraitPlayer) }
                )
            }

            item(key = "set_tvmode") {
                PlayzSettingSwitchCard(
                    icon = Icons.Filled.LiveTv,
                    title = "TV Mode",
                    subtitle = "Open directly into fullscreen live channel playback",
                    checked = isTvModeEnabled,
                    onCheckedChange = { onMenuItem(AppMenuItem.TvMode) }
                )
            }

            item(key = "hdr_community") {
                Spacer(Modifier.height(4.dp))
                SettingsSectionHeader("COMMUNITY")
            }

            item(key = "set_telegram") {
                PlayzSettingNavCard(
                    icon = Icons.AutoMirrored.Filled.Send,
                    iconTint = Color(0xFF29B6F6),
                    title = "Join Channel",
                    onClick = { onMenuItem(AppMenuItem.JoinUs) }
                )
            }

            item(key = "set_notice") {
                PlayzSettingNavCard(
                    icon = Icons.Outlined.Notifications,
                    title = "Notice & Updates",
                    onClick = { onMenuItem(AppMenuItem.Notice) }
                )
            }

            item(key = "hdr_app") {
                Spacer(Modifier.height(4.dp))
                SettingsSectionHeader("APP")
            }

            item(key = "set_copyright") {
                PlayzSettingNavCard(
                    icon = Icons.Outlined.Copyright,
                    title = "Copyright Information",
                    onClick = { onMenuItem(AppMenuItem.Copyright) }
                )
            }

            item(key = "set_share") {
                PlayzSettingNavCard(
                    icon = Icons.Outlined.Share,
                    title = "Share With Friends",
                    onClick = { onMenuItem(AppMenuItem.Share) }
                )
            }

            // PlayZ Update App Card: normal dark card normally; highlighted teal-blue + "New" ONLY when update exists!
            item(key = "set_update") {
                val cardBg = if (hasUpdateAvailable) Color(0xFF0E2B3A) else PlayzCardBg
                val cardBorder = if (hasUpdateAvailable) Color(0xFF28859A) else SettingCardBorder
                val accentColor = if (hasUpdateAvailable) PlayzPrimary else PlayzTextPrimary
                val iconTint = if (hasUpdateAvailable) PlayzPrimary else Color(0xFFB0BEC5)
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
                            modifier = Modifier.size(22.dp)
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
                    containerColor = PlayzCardBg,
                    focusedContainerColor = PlayzLiveRed.copy(alpha = 0.22f),
                    restingBorderColor = SettingCardBorder,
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
        containerColor = PlayzCardBg,
        focusedContainerColor = PlayzTabActiveGlow,
        restingBorderColor = SettingCardBorder,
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

/** iOS-style colored icon tile for settings rows. */
@Composable
private fun SettingIconTile(icon: ImageVector, title: String, tint: Color = Color.White) {
    val palette = listOf(
        Color(0xFF3A5BFE), Color(0xFF00B48C), Color(0xFFFF9628),
        Color(0xFFA050FF), Color(0xFFFFC828), Color(0xFF28AAE6),
        Color(0xFFE50914), Color(0xFF00897B)
    )
    val bg = palette[(title.hashCode() and 0x7FFFFFFF) % palette.size]
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(21.dp)
        )
    }
}

@Composable
private fun PlayzSettingNavCard(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconTint: Color = Color(0xFFE8EAF0)
) {
    FocusSurface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = SettingCardShape,
        containerColor = PlayzCardBg,
        focusedContainerColor = PlayzTabActiveGlow,
        restingBorderColor = SettingCardBorder,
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
            SettingIconTile(icon = icon, title = title)
            Spacer(Modifier.width(16.dp))
            Text(
                text = title,
                color = PlayzTextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = PlayzTextSecondary,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun PlayzSettingSwitchCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    FocusSurface(
        onClick = { onCheckedChange(!checked) },
        modifier = Modifier.fillMaxWidth(),
        shape = SettingCardShape,
        containerColor = PlayzCardBg,
        focusedContainerColor = PlayzTabActiveGlow,
        restingBorderColor = SettingCardBorder,
        ringColor = PlayzPrimary,
        focusScale = 1f,
        contentAlignment = Alignment.CenterStart,
        propagateMinConstraints = true
    ) { _ ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SettingIconTile(icon = icon, title = title)
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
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
            Spacer(Modifier.width(12.dp))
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
    }
}
