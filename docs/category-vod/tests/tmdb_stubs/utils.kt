package com.streambd.iptv.utils
import android.content.Context
object RemoteConfigManager { fun getTmdbApiKey() = "key" }
object AnalyticsLogger { fun logSearchPerformed(context: Context, query: String, resultCount: Int) {} }
