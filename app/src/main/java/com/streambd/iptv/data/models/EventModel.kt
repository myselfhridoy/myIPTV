package com.streambd.iptv.data.models

import androidx.compose.runtime.Immutable
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Immutable
@Serializable
data class SportzfyApiResponse(
    val ok: Boolean? = null,
    val source: String? = null,
    val count: Int? = null,
    val events: List<SportzfyEvent> = emptyList()
)

@Immutable
@Serializable
data class SportzfyEvent(
    @SerialName("_kind") val kind: String? = null,
    val id: String? = null,
    val parent: String? = null,
    val enc_parent: String? = null,
    val sport: String? = null,
    val league: String? = null,
    val round: String? = null,
    val team_a_name: String? = null,
    val team_a_logo: String? = null,
    val team_b_name: String? = null,
    val team_b_logo: String? = null,
    val starts_at: String? = null,
    val is_live: Int? = 0,
    val league_icon: String? = null,
    val priority: Int? = 0
)

@Immutable
@Serializable
data class SportzfyStreamResponse(
    val ok: Boolean? = null,
    val source: String? = null,
    val parent: String? = null,
    val event: SportzfyEvent? = null,
    val streams: List<SportzfyStream> = emptyList()
)

@Immutable
@Serializable
data class SportzfyStream(
    val id: String? = null,
    val label: String? = null,
    val stream_type: String? = null, // "dash", "hls", "embed"
    val stream_url: String? = null,
    val drm_kid: String? = null,
    val drm_key: String? = null,
    val sort_order: Int? = 0
)
