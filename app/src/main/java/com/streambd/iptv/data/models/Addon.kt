package com.streambd.iptv.data.models

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Immutable
@Serializable
data class Addon(
    val id: String,
    val name: String,
    val url: String,
    val enabled: Boolean = true
)

@Immutable
@Serializable
data class StreamSource(
    val url: String,
    val quality: String = "HD",
    val provider: String,
    val type: String? = null,
    val headers: Map<String, String>? = null,
    val subtitles: List<Subtitle>? = null,
    val drm: DrmConfig? = null,
    val tokenUrl: String? = null,
    val tokenMatch: String? = null,
    val tokenReplace: String? = null,
    val tokenId: Int? = null
)

@Immutable
@Serializable
data class Subtitle(
    val language: String,
    val url: String,
    val label: String? = null
)
