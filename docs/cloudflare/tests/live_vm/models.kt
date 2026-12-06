package com.streambd.iptv.data.models
data class Channel(val name: String, val url: String, val sources: Map<String, String> = emptyMap(), val tokenUrl: String? = null, val tokenId: Int? = null, val drm: String? = null)
