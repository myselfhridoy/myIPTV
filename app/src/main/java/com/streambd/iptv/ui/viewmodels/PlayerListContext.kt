package com.streambd.iptv.ui.viewmodels

/**
 * One item shown in the portrait player's below-video pane and fullscreen drawer.
 * For regular live channels, `isEvent = false` (renders PlayZ 4-column circular-logo grid).
 * For live sports events, `isEvent = true` with team/league fields populated
 * (renders PlayZ Screenshot 4 match header strip + PlayZ Match Cards).
 */
data class PlayerListEntry(
    val key: String,
    val title: String,
    val subtitle: String? = null,
    val imageUrl: String? = null,
    val live: Boolean = false,
    val isEvent: Boolean = false,
    val sport: String? = null,
    val league: String? = null,
    val leagueIcon: String? = null,
    val teamAName: String? = null,
    val teamALogo: String? = null,
    val teamBName: String? = null,
    val teamBLogo: String? = null,
    val startsAt: String? = null
)

data class PlayerListContext(
    val heading: String,
    val entries: List<PlayerListEntry>,
    val currentKey: String?,
    val onSelect: (PlayerListEntry) -> Unit
)
