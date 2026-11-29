package com.streambd.iptv.data.models

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Immutable
@Serializable
data class DrmConfig(
    val type: String? = null,
    val licenseServer: String? = null,
    val rawKeyPair: String? = null
)
