package com.streambd.iptv.ui.screens.main

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ExitToApp
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.outlined.Copyright
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.streambd.iptv.ui.components.PremiumButton
import com.streambd.iptv.ui.components.PremiumDialogScaffold
import com.streambd.iptv.ui.components.TvFocusableItem
import com.streambd.iptv.ui.navigation.AppMenuItem
import com.streambd.iptv.ui.theme.PlayzLiveRed
import com.streambd.iptv.ui.theme.PlayzPrimary
import com.streambd.iptv.ui.theme.PlayzTextPrimary
import com.streambd.iptv.ui.theme.PlayzTextSecondary
import com.streambd.iptv.ui.viewmodels.MainViewModel
import com.streambd.iptv.ui.viewmodels.PlaylistViewModel
import com.streambd.iptv.utils.AnalyticsLogger

/** Exact PlayZ TV Screenshot 1 Alert Dialog Style (`1.5dp #3A5BFE` border + circular icon + blue text actions). */
@Composable
fun ExitDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    PremiumDialogScaffold(
        title = "Exit Application",
        subtitle = "Are you sure you want to close StreamBD?",
        icon = Icons.AutoMirrored.Outlined.ExitToApp,
        iconBgColor = PlayzLiveRed,
        outlined = true,
        onDismiss = onDismiss,
        hasBody = false,
        actions = {
            PremiumButton("CANCEL", onDismiss)
            PremiumButton("EXIT", onConfirm, primary = true)
        }
    )
}

@Composable
fun CopyrightDialog(onDismiss: () -> Unit) {
    PremiumDialogScaffold(
        title = "Copyright Information",
        icon = Icons.Outlined.Copyright,
        iconBgColor = PlayzPrimary,
        outlined = true,
        onDismiss = onDismiss,
        contentMaxHeight = 340.dp,
        actions = {
            PremiumButton("OK", onDismiss, primary = true)
        }
    ) {
        Text(
            text = "We do not host, manage, or upload any of the channels " +
                "or video content provided in this application. All streams and " +
                "multimedia content are aggregated from publicly available free " +
                "sources on the internet.\n\n" +
                "This app acts purely as a streaming platform. If you believe any " +
                "content infringes upon your copyright, please contact the original " +
                "content hosts directly.\n\n" +
                "© 2026 StreamBD. All rights reserved.",
            color = Color(0xFFEDF2F7),
            fontSize = 14.sp,
            lineHeight = 21.sp
        )
    }
}

@Composable
fun MoreDialog(
    items: List<AppMenuItem>,
    labelOf: (AppMenuItem) -> String,
    onItemClick: (AppMenuItem) -> Unit,
    onDismiss: () -> Unit
) {
    PremiumDialogScaffold(
        title = "More Options",
        outlined = false,
        scrollContent = false,
        onDismiss = onDismiss,
        maxWidth = 360.dp
    ) {
        Column(modifier = Modifier.padding(bottom = 10.dp)) {
            items.forEach { item ->
                TvFocusableItem(
                    onClick = { onItemClick(item) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(21.dp)
                    )
                    Spacer(Modifier.width(14.dp))
                    Text(
                        text = labelOf(item),
                        color = PlayzTextPrimary,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Normal
                    )
                }
            }
        }
    }
}

@Composable
fun TvModeConfigDialog(
    mainViewModel: MainViewModel,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val appContext = LocalContext.current.applicationContext
    val categories by mainViewModel.liveCategories.collectAsStateWithLifecycle()

    val playlistVmFactory = remember {
        viewModelFactory {
            initializer {
                PlaylistViewModel(appContext)
            }
        }
    }
    val playlistViewModel: PlaylistViewModel = viewModel(factory = playlistVmFactory)
    val userPlaylists by playlistViewModel.playlists.collectAsStateWithLifecycle()

    var selectedCategories by remember { mutableStateOf(mainViewModel.tvModePlaylists.value) }
    var includeEvents by remember {
        mutableStateOf(
            appContext.getSharedPreferences("tv_mode_prefs", Context.MODE_PRIVATE)
                .getBoolean("tv_mode_include_events", true)
        )
    }

    PremiumDialogScaffold(
        title = "TV Mode Configuration",
        subtitle = "Select playlists to include in TV Mode",
        icon = Icons.Filled.LiveTv,
        iconBgColor = PlayzPrimary,
        outlined = true,
        onDismiss = onDismiss,
        contentMaxHeight = 360.dp,
        actions = {
            PremiumButton("CANCEL", onDismiss)
            PremiumButton("SAVE & RESTART", {
                AnalyticsLogger.logSettingsChanged(
                    context = appContext,
                    key = "tv_mode",
                    value = "on"
                )
                mainViewModel.saveTvModeConfig(true, selectedCategories, includeEvents)
                onConfirm()
            }, primary = true)
        }
    ) {
        Column {
            CheckRow(
                label = "Live Events (Default)",
                checked = includeEvents,
                onToggle = { includeEvents = !includeEvents }
            )

            categories.forEach { category ->
                val isChecked = selectedCategories.contains(category.name)
                CheckRow(
                    label = category.name,
                    checked = isChecked,
                    onToggle = {
                        selectedCategories = if (isChecked) selectedCategories - category.name
                        else selectedCategories + category.name
                    }
                )
            }

            if (userPlaylists.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "USER PLAYLISTS",
                    color = PlayzTextSecondary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                )
                userPlaylists.forEach { playlist ->
                    val isChecked = selectedCategories.contains(playlist.title)
                    CheckRow(
                        label = playlist.title,
                        checked = isChecked,
                        onToggle = {
                            selectedCategories = if (isChecked) selectedCategories - playlist.title
                            else selectedCategories + playlist.title
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun CheckRow(
    label: String,
    checked: Boolean,
    onToggle: () -> Unit
) {
    TvFocusableItem(
        onClick = onToggle,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 6.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = null,
            colors = CheckboxDefaults.colors(
                checkedColor = PlayzPrimary,
                checkmarkColor = Color.White,
                uncheckedColor = Color.White.copy(alpha = 0.78f)
            )
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = label,
            color = PlayzTextPrimary,
            fontSize = 14.5.sp
        )
    }
}
