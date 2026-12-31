package com.streambd.iptv.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class M3UParserTest {

    @Test
    fun `parses basic channel with group and logo`() {
        val channels = M3UParser.parsePlaylist(
            """
            #EXTM3U
            #EXTINF:-1 tvg-logo="http://img/logo.png" group-title="News",Channel One
            http://example.com/one.m3u8
            """.trimIndent()
        )
        assertEquals(1, channels.size)
        assertEquals("Channel One", channels[0].name)
        assertEquals("News", channels[0].group)
        assertEquals("http://img/logo.png", channels[0].logo)
        assertTrue(channels[0].url.contains("one.m3u8"))
    }

    @Test
    fun `orphan EXTINF headers do not leak into next channel`() {
        // First entry has headers but no URL; the second channel must not
        // inherit its user-agent / referer / cookie.
        val channels = M3UParser.parsePlaylist(
            """
            #EXTM3U
            #EXTINF:-1 group-title="News",Orphan
            #EXTVLCOPT:http-user-agent=OrphanAgent
            #EXTVLCOPT:http-referrer=http://orphan.example/
            #EXTVLCOPT:http-cookie=session=secret
            #EXTINF:-1 group-title="Sports",Real Channel
            http://example.com/real.m3u8
            """.trimIndent()
        )
        assertEquals(1, channels.size)
        assertEquals("Real Channel", channels[0].name)
        assertNull(channels[0].userAgent)
        assertNull(channels[0].httpReferer)
        assertNull(channels[0].cookie)
    }

    @Test
    fun `EXTGRP group applies to following channel`() {
        val channels = M3UParser.parsePlaylist(
            """
            #EXTM3U
            #EXTGRP:Movies
            #EXTINF:-1,Movie Channel
            http://example.com/movie.m3u8
            """.trimIndent()
        )
        assertEquals(1, channels.size)
        assertEquals("Movies", channels[0].group)
    }

    @Test
    fun `empty content returns empty list`() {
        assertTrue(M3UParser.parsePlaylist("").isEmpty())
        assertTrue(M3UParser.parsePlaylist("   \n  ").isEmpty())
    }
}
