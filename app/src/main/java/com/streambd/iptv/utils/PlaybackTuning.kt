package com.streambd.iptv.utils

import android.app.ActivityManager
import android.content.Context
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy.LoadErrorInfo
import java.io.IOException

/**
 * Single source of truth for every ExoPlayer tuning number in the app.
 *
 * Phase 2 rationale
 * -----------------
 * Media3 1.2.x fixes the [androidx.media3.exoplayer.LoadControl] at
 * `ExoPlayer.Builder` time (`ExoPlayer` only exposes `getTrackSelector()`,
 * there is no `setLoadControl`), so the engine runs with ONE buffer profile
 * for both Live TV and VOD. That profile is therefore deliberately tuned
 * live-first, because Live is what users feel:
 *
 *  - `bufferForPlaybackMs = 700`  → playback starts as soon as ~one HLS
 *    segment is buffered instead of waiting 1.5 s (TV) / 3 s (TV, old code).
 *  - `minBufferMs = 4 s`          → what the loader must guarantee before it
 *    may stop downloading. Kept well above the playback threshold so a
 *    short network hiccup does not immediately stall.
 *  - `maxBufferMs = 20–40 s`      → the loader keeps pulling whenever the
 *    bandwidth estimate says it is cheap, so VOD still builds a forward
 *    buffer and scrubbing stays responsive.
 *  - `backBuffer = 8–20 s`        → instant rewind on VOD and on a live
 *    timeshift window, without holding the whole stream in RAM.
 *
 * The old profile started playback at 1.5 s / 3 s and needed 8 s of media
 * before the loader considered itself satisfied, which is measurable on a
 * cold channel zap on a weak box.
 */
@UnstableApi
object PlaybackTuning {

    // ── Live edge ────────────────────────────────────────────────────────
    /**
     * How far behind the live edge the player parks itself.
     *
     * The old hard-coded value was 20 s with a 0.97–1.03 catch-up window; on
     * a 6 s-segment HLS channel that meant the user watched a stream that
     * sat ~3 segments behind live and needed minutes of 1.03x speed to
     * crawl back — in practice it never caught up, so "LIVE" was never live.
     *
     * 7 s is roughly one segment of drift on a 6 s-segment channel; on the
     * 8–12 s-segment portals Media3 snaps it back to the nearest segment
     * start, which lands ~one segment behind the edge — deliberately stable
     * rather than chasing the edge.
     */
    // ── measured on a real MAC portal (line.tvdsz.cc, stream 1311899) ──────
    // Playlist: #EXT-X-TARGETDURATION 12–13 s, 6 segments (~60 s window),
    // bitrate 4.3–4.9 Mbps, segments 4.2–7.3 MB, playlist fetch ≤1.1 s.
    // Delivery probe over 6 consecutive segments:
    //   25–33 Mbps for 4 of them, but 1.35 and 2.54 Mbps for the other 2
    //   (0.32x and 0.56x of real time — physically undownloadable in time).
    // A 3-minute playback simulation with a 7 s target (= one segment of
    // cushion) stalled 20.5 s of 180 s (11.4 %); the buffer hit 0 s.
    //
    // Therefore the live offset must leave room for MORE than one segment of
    // cushion on this class of portal, otherwise every slow origin segment
    // turns into a visible buffer wheel. 20 s ≈ 2 segments: playback consumes
    // segments that have already settled on the origin (which are the fast
    // ones) and keeps a 1.5–2 segment runway.
    //
    // Cost: "LIVE" is ~15–25 s behind the edge, which is exactly where
    // TiviMate / OTT Navigator / ExoPlayer's own default (3× target duration)
    // sit. To trade stability for liveness set this to 7_000–10_000.
    private const val LIVE_TARGET_OFFSET_MS = 20_000L
    private const val LIVE_MIN_OFFSET_MS = 8_000L
    private const val LIVE_MAX_OFFSET_MS = 40_000L

    /**
     * Live catch-up speed range — deliberately 1.0x/1.0x (disabled).
     *
     * Media3 snaps the live start position to a SEGMENT BOUNDARY
     * (`HlsMediaSource.getLiveWindowDefaultStartPositionUs` →
     * `findClosestPrecedingSegment`). On a real MAC portal the measured
     * playlist is `#EXT-X-TARGETDURATION:12` with 8–12 s segments, so the
     * snapped start lands up to one full segment behind our 7 s target.
     *
     * With 0.97–1.05 enabled the player then treats that as "I am behind
     * live" and runs at 1.05x for minutes after every single channel change,
     * constantly driving AudioTrack playback-params changes (audible pitch/
     * resampler work, and a known glitch source on cheap SoCs). Nothing about
     * that is what a user wants when they press a channel.
     *
     * With 1.0/1.0 the player simply plays at natural speed one segment
     * behind the edge — the same place TiviMate / OTT Navigator sit. Falling
     * out of the live window is still handled: Media3 raises
     * BehindLiveWindowException and LivePlayerScreen re-seeks to the default
     * position.
     *
     * To re-enable catch-up: set LIVE_MIN_SPEED = 0.97f, LIVE_MAX_SPEED = 1.05f.
     */
    private const val LIVE_MIN_SPEED = 1.0f
    private const val LIVE_MAX_SPEED = 1.0f

    // ── Buffer ───────────────────────────────────────────────────────────
    private const val BUFFER_FOR_PLAYBACK_MS = 700
    private const val BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS = 2_000
    // Start latency is governed by BUFFER_FOR_PLAYBACK_MS, NOT by this value;
    // minBufferMs is how much media the loader must keep ready before it may
    // idle. Sized from the measurement above: the origin sometimes serves a
    // segment 5–8x slower than real time, so the loader must already hold
    // 1.5–2 segments before that happens. 15 s ≈ two 8–13 s segments.
    // Costs nothing at start (first frame still arrives after 700 ms of media).
    private const val MIN_BUFFER_MS = 15_000
    private const val LOW_RAM_MIN_BUFFER_MS = 10_000
    private const val LOW_RAM_MAX_BUFFER_MS = 20_000
    private const val MAX_BUFFER_MS = 30_000
    private const val HIGH_MEM_MAX_BUFFER_MS = 40_000
    private const val BACK_BUFFER_MS = 20_000
    private const val LOW_RAM_BACK_BUFFER_MS = 8_000
    private const val LOW_RAM_TARGET_BUFFER_BYTES = 24 * 1024 * 1024

    @Volatile private var cachedLiveConfiguration: MediaItem.LiveConfiguration? = null

    /** Live-edge policy attached to every Live TV media item. */
    fun liveConfiguration(): MediaItem.LiveConfiguration =
        cachedLiveConfiguration ?: synchronized(this) {
            cachedLiveConfiguration ?: MediaItem.LiveConfiguration.Builder()
                .setTargetOffsetMs(LIVE_TARGET_OFFSET_MS)
                .setMinOffsetMs(LIVE_MIN_OFFSET_MS)
                .setMaxOffsetMs(LIVE_MAX_OFFSET_MS)
                .setMinPlaybackSpeed(LIVE_MIN_SPEED)
                .setMaxPlaybackSpeed(LIVE_MAX_SPEED)
                .build()
                .also { cachedLiveConfiguration = it }
        }

    /**
     * Buffer profile shared by Live and VOD (see class docs). Sized from the
     * device's memory class so low-RAM TV boxes do not spend their heap on
     * video buffers.
     */
    fun buildLoadControl(context: Context): DefaultLoadControl {
        val activityManager = context.getSystemService(ActivityManager::class.java)
        val heapMb = activityManager?.memoryClass ?: 256
        val lowRam = activityManager?.isLowRamDevice == true || heapMb < 128

        val minBufferMs = if (lowRam) LOW_RAM_MIN_BUFFER_MS else MIN_BUFFER_MS
        val maxBufferMs = when {
            lowRam -> LOW_RAM_MAX_BUFFER_MS
            heapMb < 256 -> MAX_BUFFER_MS
            else -> HIGH_MEM_MAX_BUFFER_MS
        }
        val backBufferMs = if (lowRam) LOW_RAM_BACK_BUFFER_MS else BACK_BUFFER_MS

        return DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                minBufferMs,
                maxBufferMs,
                BUFFER_FOR_PLAYBACK_MS,
                BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS
            )
            .setBackBuffer(backBufferMs, /* retainBackBufferFromKeyframe = */ true)
            .setTargetBufferBytes(if (lowRam) LOW_RAM_TARGET_BUFFER_BYTES else C.LENGTH_UNSET)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()
    }

    /**
     * Adaptive track selection tuned for IPTV instead of leaving every
     * adaptiveness flag at its (VOD-oriented) default.
     *
     * Audio: switching between AAC/AC-3 variants and between 44.1/48 kHz
     * variants is cheap — it does not re-create a video decoder — so both are
     * enabled, which lets the selector drop to a lower-bitrate audio track
     * when the network dips instead of stalling the whole buffer.
     *
     * Video mixed-MIME adaptiveness stays OFF on purpose: switching between
     * H.264 and HEVC inside one master playlist forces a video decoder
     * re-initialisation, which on Amlogic/Realtek boxes shows up as a visible
     * black flash. Same reasoning for non-seamless adaptiveness.
     *
     * Tunneling is disabled: several Android TV SoCs advertise tunneling but
     * then fail to output audio on live HLS.
     */
    fun buildTrackSelector(context: Context): DefaultTrackSelector =
        DefaultTrackSelector(context).apply {
            parameters = buildUponParameters()
                .setAllowVideoMixedMimeTypeAdaptiveness(false)
                .setAllowVideoNonSeamlessAdaptiveness(false)
                .setAllowAudioMixedMimeTypeAdaptiveness(true)
                .setAllowAudioMixedSampleRateAdaptiveness(true)
                .setTunnelingEnabled(false)
                .build()
        }

    /**
     * Renderers.
     *
     * - `setEnableAudioTrackPlaybackParams(true)` is required for the live
     *   catch-up speed range to be applied *without* chipmunk pitch on
     *   phones (the old code only enabled it on TV).
     * - `forceEnableMediaCodecAsynchronousQueueing()` is enabled on every
     *   device (minSdk 24 supports it): it only takes effect on codecs that
     *   advertise async mode support and removes a main-thread round trip per
     *   frame submit on those.
     * - Decoder fallback stays on: some 1080p HEVC IPTV streams only decode
     *   with the software Google decoder on older boxes.
     */
    fun buildRenderersFactory(context: Context): DefaultRenderersFactory =
        DefaultRenderersFactory(context)
            .setEnableDecoderFallback(true)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
            .setEnableAudioTrackPlaybackParams(true)
            .forceEnableMediaCodecAsynchronousQueueing()

    /**
     * Live-channel error policy: fail fast, fail over.
     *
     * Every retry is dead air. A 4xx from a CDN (expired token, geo block,
     * deleted channel) never fixes itself, so the error is made fatal
     * immediately and `LivePlayerScreen` moves to the next source in the
     * channel instead of burning ~1.5 s on two doomed retries.
     *
     * Transient failures (DNS, timeout, 5xx) still get two fast retries
     * (400 ms, 900 ms), which covers a real CDN hiccup without holding the
     * user on a frozen frame for long.
     */
    fun buildLiveLoadErrorPolicy(): LoadErrorHandlingPolicy =
        object : DefaultLoadErrorHandlingPolicy() {

            override fun getRetryDelayMsFor(
                loadErrorInfo: LoadErrorInfo
            ): Long {
                // 4xx never recovers — fail over to the next source instantly.
                if (isPermanentFailure(loadErrorInfo.exception)) return C.TIME_UNSET
                // Transient failures: two fast attempts (400 ms / 900 ms ≈
                // 1.3 s worst case) before handing over. Three attempts total
                // is the sweet spot for flaky portal CDNs — a single hiccup
                // recovers, a genuinely dead URL does not hold the user on a
                // frozen frame for the ~1.5 s a fifth retry would cost.
                if (loadErrorInfo.errorCount > 2) return C.TIME_UNSET
                return if (loadErrorInfo.errorCount == 1) 400L else 900L
            }

            override fun getMinimumLoadableRetryCount(dataType: Int): Int = 3
        }

    /**
     * VOD policy: unchanged from before (two short retries, 500 ms / 1 s).
     *
     * A movie has no failover ladder behind it, so retrying the same URL is
     * strictly better than failing fast — unlike Live, where a second wasted
     * retry means a second of frozen picture before the next source is tried.
     */
    fun buildVodLoadErrorPolicy(): LoadErrorHandlingPolicy =
        object : DefaultLoadErrorHandlingPolicy() {

            override fun getRetryDelayMsFor(
                loadErrorInfo: LoadErrorInfo
            ): Long {
                val defaultDelay = super.getRetryDelayMsFor(loadErrorInfo)
                if (defaultDelay == C.TIME_UNSET) return C.TIME_UNSET
                return if (loadErrorInfo.errorCount <= 2) {
                    500L * (1 shl (loadErrorInfo.errorCount - 1).coerceIn(0, 1))
                } else {
                    defaultDelay
                }
            }

            override fun getMinimumLoadableRetryCount(dataType: Int): Int = 2
        }

    private fun isPermanentFailure(error: IOException): Boolean =
        // 403 (expired token) / 404 (removed channel) / 410 never recover by
        // retrying the same URL. DNS and socket timeouts are transient.
        error is HttpDataSource.InvalidResponseCodeException && error.responseCode in 400..499
}
