package com.streambd.iptv.utils

import android.net.Uri
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.hls.playlist.DefaultHlsPlaylistParserFactory
import androidx.media3.exoplayer.hls.playlist.HlsMediaPlaylist
import androidx.media3.exoplayer.hls.playlist.HlsMultivariantPlaylist
import androidx.media3.exoplayer.hls.playlist.HlsPlaylist
import androidx.media3.exoplayer.hls.playlist.HlsPlaylistParserFactory
import androidx.media3.exoplayer.upstream.ParsingLoadable

/**
 * Keeps a token-redirecting HLS stream alive by making the player re-request
 * the **original** address instead of the short-lived URL it was redirected to.
 *
 * ── The failure this fixes ─────────────────────────────────────────────
 * Stalker/MAC portals answer
 *
 *   http://main.light-ott.net:80/play/live.php?mac=…&stream=809386&extension=m3u8
 *     302 ─► http://192.142.27.29/live/play/<token>/809386    (media playlist)
 *
 * and the token in that URL is valid for a handful of seconds: after it
 * expires the same URL answers `HTTP 509`. A live HLS player reloads the media
 * playlist every `#EXT-X-TARGETDURATION / 2`, and Media3 reloads whatever URI
 * the playlist was *finally* loaded from — so from the second reload onwards it
 * asks a dead URL, the buffer runs dry and the channel appears to "play for a
 * while and then stop" (Logcat: `ERROR_CODE_IO_BAD_HTTP_STATUS`,
 * `Response code: 509`).
 *
 * ── Why this works ─────────────────────────────────────────────────────
 * Verified against media3 1.2.1 sources:
 *   • `ParsingLoadable.load()` hands the parser `dataSource.getUri()`, i.e. the
 *     **post-redirect** URI, so a redirect is detectable here.
 *   • `DefaultHlsPlaylistTracker` loads the initial manifest with
 *     `createPlaylistParser()` and every later media-playlist load with
 *     `createPlaylistParser(multivariant, previous)` — this class only rewrites
 *     the former, so there is no loop.
 *
 * When a redirect happened and the answer was a media playlist, the playlist is
 * re-expressed as a single-variant multivariant playlist that points back at the
 * original URI. The tracker then tracks that URI, and every refresh re-issues
 * the request to `live.php`, which mints a brand-new token. The URL with the
 * dying token is never stored anywhere.
 *
 * ── What it deliberately does not touch ────────────────────────────────
 *   • no redirect (loadedUri == originalUri)     → playlist returned as-is
 *   • the answer is a multivariant playlist      → returned as-is
 *     (wrapping a master playlist breaks it with "unexpected type")
 *   • the later media-playlist reloads           → default parser
 *
 * This is the same idea as the old `data:` master-playlist wrapper, but done
 * inside the parser, so it needs no synthetic playlist, no fake bandwidth
 * attribute and no second request for the first playlist.
 */
@UnstableApi
class RedirectSafeHlsParserFactory(private val originalUri: Uri) : HlsPlaylistParserFactory {

    private val defaultFactory = DefaultHlsPlaylistParserFactory()

    override fun createPlaylistParser(): ParsingLoadable.Parser<HlsPlaylist> {
        val defaultParser = defaultFactory.createPlaylistParser()
        return ParsingLoadable.Parser { loadedUri, inputStream ->
            val playlist = defaultParser.parse(loadedUri, inputStream)
            val redirected = playlist is HlsMediaPlaylist && loadedUri.toString() != originalUri.toString()
            if (redirected) {
                // Re-point the tracked variant at the address that mints tokens.
                HlsMultivariantPlaylist.createSingleVariantMultivariantPlaylist(originalUri.toString())
            } else {
                playlist
            }
        }
    }

    override fun createPlaylistParser(
        multivariantPlaylist: HlsMultivariantPlaylist,
        previousMediaPlaylist: HlsMediaPlaylist?
    ): ParsingLoadable.Parser<HlsPlaylist> =
        defaultFactory.createPlaylistParser(multivariantPlaylist, previousMediaPlaylist)
}
