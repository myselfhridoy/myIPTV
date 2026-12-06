package com.streambd.iptv.data.catalog
import android.content.Context
import com.streambd.iptv.data.models.TmdbMedia
object CatalogManager {
    data class CatalogRow(val key: String, val items: List<TmdbMedia>)
    suspend fun loadCatalogRows(context: Context): List<CatalogRow> = emptyList()
    fun markLoaded() {}
}
object ProviderCatalogManager {
    data class ProviderDef(val id: String, val comingSoon: Boolean = false)
    var more = true
    var starts = 0
    var continues = 0
    var onStart: suspend (ProviderDef, (List<CatalogManager.CatalogRow>) -> Unit) -> List<CatalogManager.CatalogRow> = { _, _ -> emptyList() }
    var onContinue: suspend (ProviderDef, (List<CatalogManager.CatalogRow>) -> Unit) -> List<CatalogManager.CatalogRow> = { _, _ -> emptyList() }
    fun hasMore(id: String) = more
    suspend fun startSession(context: Context, provider: ProviderDef, onRows: (List<CatalogManager.CatalogRow>) -> Unit): List<CatalogManager.CatalogRow> { starts++; return onStart(provider, onRows) }
    suspend fun continueSession(context: Context, provider: ProviderDef, onRows: (List<CatalogManager.CatalogRow>) -> Unit): List<CatalogManager.CatalogRow> { continues++; return onContinue(provider, onRows) }
}
