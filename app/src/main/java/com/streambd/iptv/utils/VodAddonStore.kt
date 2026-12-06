package com.streambd.iptv.utils

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.streambd.iptv.data.models.Addon
import java.io.IOException
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

/** A safe, user-facing sync error. Never include the registry URL or credentials. */
internal class AddonSyncException(message: String, cause: Throwable? = null) : Exception(message, cause)

internal data class VodAddonSnapshot(val addons: List<Addon>, val generation: Long)

/**
 * Stores the VOD registry and downloaded scripts. Registry reads/writes are
 * serialized; a successful explicit sync advances the script generation.
 * Script downloads started before that sync may finish, but cannot be cached
 * or delivered as if they belonged to the new generation.
 *
 * Registry merging is deliberately additive for backward compatibility: an
 * incoming ID replaces that saved entry (including enabled), while saved IDs
 * absent from the registry are retained. No other preferences are touched.
 */
internal class VodAddonStore(
    private val readSavedJson: () -> String?,
    private val writeSavedJson: (String) -> Boolean,
    private val fetchRegistry: suspend () -> String,
    private val fetchScript: suspend (Addon) -> String,
    private val onAutomaticLoadError: (Exception) -> Unit = {}
) {
    private data class CachedScript(val url: String, val code: String)

    private val gson = Gson()
    private val registryMutex = Mutex()
    private val stateLock = Any()
    private var generation = 0L
    private var current: VodAddonSnapshot? = null
    private val scripts = mutableMapOf<String, CachedScript>()

    /** Prefer the saved list on startup; fetch the registry only if it is empty. */
    suspend fun snapshot(): VodAddonSnapshot {
        synchronized(stateLock) { current?.let { return it } }
        return registryMutex.withLock {
            synchronized(stateLock) { current }?.let { return@withLock it }
            val saved = readSaved()
            if (saved.isNotEmpty()) return@withLock publish(saved, invalidateScripts = false)

            try {
                val registry = parseAddons(fetchRegistry(), "Addon registry")
                val merged = merge(saved, registry)
                persistIfChanged(saved, merged)
                publish(merged, invalidateScripts = false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Keep the old startup behavior (an empty list if offline), but
                // a manual sync can retry and reports its failure to the user.
                onAutomaticLoadError(e)
                publish(saved, invalidateScripts = false)
            }
        }
    }

    /** Fetch and validate first; only a successful sync replaces state/caches. */
    suspend fun sync(): VodAddonSnapshot = registryMutex.withLock {
        val saved = readSaved()
        val registry = parseAddons(fetchRegistry(), "Addon registry")
        val merged = merge(saved, registry)
        persistIfChanged(saved, merged)
        publish(merged, invalidateScripts = true)
    }

    /** Returns null if a sync has superseded this lookup. */
    suspend fun scriptFor(snapshot: VodAddonSnapshot, addon: Addon): String? {
        synchronized(stateLock) {
            if (!isCurrentLocked(snapshot)) return null
            scripts[addon.id]?.takeIf { it.url == addon.url }?.let { return it.code }
        }

        val code = fetchScript(addon)
        if (code.isBlank()) throw IOException("Addon script was empty")
        return synchronized(stateLock) {
            if (!isCurrentLocked(snapshot)) null
            else {
                scripts[addon.id] = CachedScript(addon.url, code)
                code
            }
        }
    }

    fun isCurrent(snapshot: VodAddonSnapshot): Boolean =
        synchronized(stateLock) { isCurrentLocked(snapshot) }

    private fun isCurrentLocked(snapshot: VodAddonSnapshot): Boolean =
        current?.generation == snapshot.generation && generation == snapshot.generation

    private fun publish(addons: List<Addon>, invalidateScripts: Boolean): VodAddonSnapshot =
        synchronized(stateLock) {
            if (invalidateScripts) {
                generation++
                scripts.clear()
            }
            VodAddonSnapshot(addons.toList(), generation).also { current = it }
        }

    private fun readSaved(): List<Addon> {
        val json = try {
            readSavedJson()
        } catch (e: Exception) {
            throw AddonSyncException("Could not read the saved addon list.", e)
        } ?: return emptyList()
        return parseAddons(json, "Saved addon list")
    }

    private fun persistIfChanged(before: List<Addon>, after: List<Addon>) {
        if (before == after) return
        val saved = try {
            writeSavedJson(gson.toJson(after))
        } catch (e: Exception) {
            throw AddonSyncException("Could not save the addon list. Please retry.", e)
        }
        if (!saved) throw AddonSyncException("Could not save the addon list. Please retry.")
    }

    private fun merge(saved: List<Addon>, registry: List<Addon>): List<Addon> {
        val updates = registry.associateBy { it.id }
        val savedIds = saved.mapTo(mutableSetOf()) { it.id }
        return saved.map { updates[it.id] ?: it } + registry.filterNot { it.id in savedIds }
    }

    private fun parseAddons(json: String, label: String): List<Addon> {
        try {
            val root = JsonParser.parseString(json)
            require(root.isJsonArray)
            val seenIds = mutableSetOf<String>()
            return root.asJsonArray.map { element ->
                require(element.isJsonObject)
                val obj = element.asJsonObject
                val id = obj.requiredString("id")
                val name = obj.requiredString("name")
                val url = obj.requiredString("url")
                require(seenIds.add(id))
                require(url.toHttpUrlOrNull() != null)
                val enabledElement = obj.get("enabled")
                val enabled = when {
                    enabledElement == null || enabledElement.isJsonNull -> true
                    enabledElement.isJsonPrimitive && enabledElement.asJsonPrimitive.isBoolean ->
                        enabledElement.asBoolean
                    // Gson's previous Boolean adapter also accepted string booleans.
                    enabledElement.isJsonPrimitive && enabledElement.asJsonPrimitive.isString &&
                        enabledElement.asString.equals("true", ignoreCase = true) -> true
                    enabledElement.isJsonPrimitive && enabledElement.asJsonPrimitive.isString &&
                        enabledElement.asString.equals("false", ignoreCase = true) -> false
                    else -> throw IllegalArgumentException("Invalid enabled value")
                }
                Addon(id = id, name = name, url = url, enabled = enabled)
            }
        } catch (e: Exception) {
            throw AddonSyncException("$label is invalid. Check its JSON and addon fields.", e)
        }
    }

    private fun JsonObject.requiredString(key: String): String {
        val value = get(key)
        require(value != null && value.isJsonPrimitive && value.asJsonPrimitive.isString)
        return value.asString.trim().also { require(it.isNotEmpty()) }
    }
}

/** Uses the same DNS-guarded client as VOD addons, with no-cache requests. */
internal class VodAddonHttp(
    private val client: OkHttpClient,
    private val registryUrl: () -> String
) {
    suspend fun fetchRegistry(): String {
        try {
            val url = registryUrl().trim()
            if (url.toHttpUrlOrNull() == null) {
                throw AddonSyncException("The addon registry URL is missing or invalid.")
            }
            val request = Request.Builder().url(url).header("Cache-Control", "no-cache").build()
            return client.newCall(request).awaitAddonResponse().use { response ->
                if (!response.isSuccessful) {
                    throw AddonSyncException("The addon registry returned HTTP ${response.code}.")
                }
                response.body?.string() ?: throw AddonSyncException("The addon registry response was empty.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: AddonSyncException) {
            throw e
        } catch (e: Exception) {
            throw AddonSyncException("Could not reach the addon registry. Check your connection and retry.", e)
        }
    }

    suspend fun fetchScript(addon: Addon): String {
        val request = Request.Builder().url(addon.url).header("Cache-Control", "no-cache").build()
        return client.newCall(request).awaitAddonResponse().use { response ->
            if (!response.isSuccessful) throw IOException("Addon script returned HTTP ${response.code}")
            response.body?.string() ?: throw IOException("Addon script response was empty")
        }
    }
}

/** Close a response if cancellation wins the callback/dispatch race. */
@OptIn(ExperimentalCoroutinesApi::class)
private suspend fun Call.awaitAddonResponse(): Response = suspendCancellableCoroutine { continuation ->
    continuation.invokeOnCancellation { cancel() }
    enqueue(object : Callback {
        override fun onFailure(call: Call, e: IOException) {
            continuation.resumeWithException(e)
        }

        override fun onResponse(call: Call, response: Response) {
            continuation.resume(response) { response.close() }
        }
    })
}
