package com.streambd.iptv.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ExitToApp
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Podcasts
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Copyright
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Podcasts
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StayCurrentPortrait
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * 5-tab bottom navigation (Cinema + Glass redesign):
 *  0. Home (hero + rails + live events)  1. Categories (Live TV)
 *  2. Movies (VOD)  3. Stream  4. Settings
 * Tab 0 keeps the "events" analytics key from the previous design.
 */
enum class MainTab(
    val key: String,
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    Events("events", "Home", Icons.Filled.Home, Icons.Outlined.Home),
    LiveTv("live_tv", "Categories", Icons.Filled.LiveTv, Icons.Outlined.LiveTv),
    Media("media", "Movies", Icons.Filled.Movie, Icons.Outlined.Movie),
    Stream("stream", "Stream", Icons.Filled.PlayCircle, Icons.Outlined.PlayCircle),
    Settings("settings", "Settings", Icons.Filled.Settings, Icons.Outlined.Settings);

    companion object {
        fun fromIndex(index: Int): MainTab = entries.getOrElse(index) { Events }
    }
}

/** Grouping used by the TV drawer's section labels. */
enum class MenuSection { Library, Settings, About, Session }

enum class AppMenuItem(
    val key: String,
    val label: String,
    val icon: ImageVector,
    val section: MenuSection,
    val danger: Boolean = false
) {
    Playlists("playlists", "Playlists", Icons.Outlined.Folder, MenuSection.Library),
    CheckUpdate("check_update", "Update App", Icons.Filled.Refresh, MenuSection.Settings),
    More("more", "More", Icons.Outlined.MoreVert, MenuSection.Settings),
    TvMode("tv_mode", "TV Mode", Icons.Outlined.LiveTv, MenuSection.Settings),
    PortraitPlayer("portrait_player", "Portrait Player", Icons.Outlined.StayCurrentPortrait, MenuSection.Settings),
    Notice("notice", "Notice", Icons.Outlined.Notifications, MenuSection.About),
    JoinUs("join_us", "Join Channel", Icons.Outlined.Group, MenuSection.About),
    Copyright("copyright", "Copyright Information", Icons.Outlined.Copyright, MenuSection.About),
    Share("share", "Share With Friends", Icons.Outlined.Share, MenuSection.About),
    Exit("exit", "Exit Application", Icons.AutoMirrored.Outlined.ExitToApp, MenuSection.Session, danger = true);

    companion object {
        val PhoneDrawer = listOf(TvMode, PortraitPlayer, Playlists, Notice, JoinUs, Copyright, Share, CheckUpdate, Exit)
        val MoreDialog = listOf(TvMode, Notice, JoinUs, Copyright, Share)
        val TvDrawer = listOf(Playlists, Exit)
    }
}
