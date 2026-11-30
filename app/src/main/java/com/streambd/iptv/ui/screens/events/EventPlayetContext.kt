package com.streambd.iptv.ui.screens.events

import com.streambd.iptv.data.models.SportzfyEvent
import com.streambd.iptv.ui.viewmodels.LiveEventsViewModel
import com.streambd.iptv.ui.viewmodels.MainViewModel
import com.streambd.iptv.ui.viewmodels.PlayerListContext
import com.streambd.iptv.ui.viewmodels.PlayerListEntry

private fun SportzfyEvent.keyOf(): String =
    id?.takeIf { it.isNotBlank() } ?: "${team_a_name}|${team_b_name}|${starts_at}"

private fun SportzfyEvent.titleOf(): String =
    listOfNotNull(team_a_name, team_b_name)
        .filter { it.isNotBlank() }
        .joinToString(" vs ")
        .ifBlank { league ?: sport ?: "Event" }

/**
 * Builds the player's below-video list context from the Live Events feed
 * with full team logos, names, sport, league, and start time so the portrait
 * event player renders PlayZ TV's exact Screenshot 4 layout.
 */
internal fun buildEventPlayerContext(
    events: List<SportzfyEvent>,
    currentEventId: String?,
    eventsViewModel: LiveEventsViewModel,
    mainViewModel: MainViewModel
): PlayerListContext {
    val byKey = events.associateBy { it.keyOf() }
    val entries = events.map { ev ->
        PlayerListEntry(
            key = ev.keyOf(),
            title = ev.titleOf(),
            subtitle = listOfNotNull(
                ev.league?.takeIf { it.isNotBlank() },
                ev.sport?.takeIf { it.isNotBlank() }
            ).joinToString(" · ").takeIf { it.isNotBlank() },
            imageUrl = ev.league_icon ?: ev.team_a_logo,
            live = ev.is_live == 1,
            isEvent = true,
            sport = ev.sport,
            league = ev.league ?: ev.round,
            leagueIcon = ev.league_icon,
            teamAName = ev.team_a_name,
            teamALogo = ev.team_a_logo,
            teamBName = ev.team_b_name,
            teamBLogo = ev.team_b_logo,
            startsAt = ev.starts_at
        )
    }
    return PlayerListContext(
        heading = "Live Events",
        entries = entries,
        currentKey = currentEventId,
        onSelect = { entry ->
            val ev = byKey[entry.key] ?: return@PlayerListContext
            eventsViewModel.fetchStreamsAsync(ev.id ?: "") { streams ->
                val first = streams.firstOrNull() ?: return@fetchStreamsAsync
                val channel = buildEventChannel(ev, first, streams)
                mainViewModel.setCurrentPlaylist(listOf(channel))
                mainViewModel.selectChannel(channel)
                mainViewModel.setPlayerListContext(
                    buildEventPlayerContext(events, ev.id, eventsViewModel, mainViewModel)
                )
            }
        }
    )
}
