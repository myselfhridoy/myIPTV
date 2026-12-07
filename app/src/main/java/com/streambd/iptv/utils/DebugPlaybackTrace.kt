package com.streambd.iptv.utils

import android.util.Log
import com.streambd.iptv.BuildConfig
import java.util.concurrent.atomic.AtomicInteger

/**
 * Debug-build-only playback diagnostics for scoped WebView sessions.
 *
 * The API intentionally accepts only an enum and integers: never pass URLs,
 * domains, headers, cookies, error messages, track labels, or other page data.
 * A numeric ID is local to this app process and is not a persistent identifier.
 * These events describe observations, not proof of audible output or a visible
 * frame. Remove this temporary helper and its call sites after diagnosis.
 */
internal object DebugPlaybackTrace {
    private const val TAG = "StreamBDTrace"
    private val sniffCounter = AtomicInteger(0)
    private val verifyCounter = AtomicInteger(0)
    private val navigationCounter = AtomicInteger(0)
    private val vodScreenCounter = AtomicInteger(0)
    private val vodWebBranchCounter = AtomicInteger(0)
    private val vodStreamKeyCounter = AtomicInteger(0)

    enum class Event {
        NAV_OBSERVER_ENTER,
        NAV_OBSERVER_LEAVE,
        NAV_DESTINATION,
        VOD_SCREEN_ENTER,
        VOD_SCREEN_LEAVE,
        VOD_SELECTION,
        VOD_CONFIGURATION,
        VOD_WEB_BRANCH_ENTER,
        VOD_WEB_BRANCH_LEAVE,
        VOD_KEYS_ENTER,
        VOD_KEYS_LEAVE,
        VOD_RESOLVE_CONTEXT,
        VOD_BACK_HANDLER,
        VOD_EXIT_REQUESTED,
        VOD_FINISH_EXIT,
        VOD_RESOLVE_BEGIN,
        VOD_TOKEN_RESULT,
        VOD_RESOLVE_NO_RESULT,
        VOD_RESOLVE_STALE,
        VOD_RESOLVE_CANCELLED,
        VOD_RESOLVE_FAILED,
        VOD_ALREADY_PLAYING,
        VOD_PREPARE_RETURNED,
        VOD_RETRY,
        VOD_VERIFY_REQUESTED,
        VOD_STATE,
        VOD_IS_PLAYING,
        VOD_VOLUME,
        VOD_MUTE_BUTTON,
        VOD_TRACK_GROUPS,
        VOD_FIRST_FRAME,
        VOD_PLAYER_ERROR,
        VERIFY_OPEN,
        VERIFY_CANCEL,
        VERIFY_DISMISS,
        VERIFY_RETRY,
        VERIFY_PAGE_STARTED,
        VERIFY_PAGE_FINISHED,
        VERIFY_MAIN_LOAD_ERROR,
        VERIFY_SSL_ERROR,
        VERIFY_DISPOSE,
        VERIFY_DESTROY_RETURNED,
        VERIFY_DESTROY_FAILED,
        SNIFF_BEGIN,
        SNIFF_ATTACHED,
        SNIFF_AUDIO_POLICY,
        SNIFF_PAGE_STARTED,
        SNIFF_PAGE_FINISHED,
        SNIFF_MAIN_LOAD_ERROR,
        SNIFF_MAIN_HTTP_ERROR,
        SNIFF_SSL_ERROR,
        SNIFF_HLS_REQUEST,
        SNIFF_HLS_SCOPE_REJECTED,
        SNIFF_HLS_HANDOFF,
        SNIFF_REQUEST_CANDIDATE,
        SNIFF_JS_CANDIDATE,
        SNIFF_CANCEL_REQUESTED,
        SNIFF_TIMEOUT,
        SNIFF_CLEANUP,
        SNIFF_DESTROY_RETURNED,
        SNIFF_DESTROY_FAILED
    }

    fun newVerificationId(): Int = if (BuildConfig.DEBUG) verifyCounter.incrementAndGet() else 0

    // Process-local serials, not hashes of stream, route or user data.
    fun newNavigationId(): Int = if (BuildConfig.DEBUG) navigationCounter.incrementAndGet() else 0
    fun newVodScreenId(): Int = if (BuildConfig.DEBUG) vodScreenCounter.incrementAndGet() else 0
    fun newVodWebBranchId(): Int = if (BuildConfig.DEBUG) vodWebBranchCounter.incrementAndGet() else 0
    fun newVodStreamKeyId(): Int = if (BuildConfig.DEBUG) vodStreamKeyCounter.incrementAndGet() else 0

    fun beginSniffer(scopedWebSession: Boolean): Int {
        if (!BuildConfig.DEBUG || !scopedWebSession) return 0
        val id = sniffCounter.incrementAndGet()
        emit(Event.SNIFF_BEGIN, id)
        return id
    }

    /** Four numeric slots keep the output structured and exclude page strings. */
    fun emit(event: Event, id: Int = 0, a: Int = -1, b: Int = -1, c: Int = -1, d: Int = -1) {
        if (!BuildConfig.DEBUG) return
        // Sniffer ID zero denotes an unscoped/disabled trace.
        if (event.name.startsWith("SNIFF_") && id == 0) return
        try {
            Log.i(TAG, "event=${event.name} id=$id a=$a b=$b c=$c d=$d")
        } catch (_: Exception) {
            // Diagnostics must never prevent playback or cleanup.
        }
    }
}
