package com.idlix.tv

import com.idlix.tv.ui.util.appendPlaybackTokenQuery
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackUrlUtilsTest {

    private val tokenQuery =
        "t=c2_3%2Fv%2F8d1de7457fa769ece8d93a13a59c8552%2F.1797732708-0xTI6EGlcaCnSTQc7TzMTz6X6tJitAncW5kCzXOB6nU&pm=browser"

    @Test
    fun testTokenAppendedToCrossHostCdnSegment() {
        val segment = "https://g5.akademivo.website/v/8d1de7457fa769ece8d93a13a59c8552/cdn/image-0.webp"
        assertEquals(
            "$segment?$tokenQuery",
            appendPlaybackTokenQuery(segment, tokenQuery)
        )
    }

    @Test
    fun testTokenAppendedToVariantPlaylist() {
        val variant = "https://e2e.majorplay.net/v/8d1de7457fa769ece8d93a13a59c8552/data-232310.json"
        assertEquals(
            "$variant?$tokenQuery",
            appendPlaybackTokenQuery(variant, tokenQuery)
        )
    }

    @Test
    fun testTokenNotDuplicatedWhenAlreadyPresent() {
        val master = "https://e2e.majorplay.net/v/8d1de7457fa769ece8d93a13a59c8552/config-418269.json?$tokenQuery"
        assertEquals(master, appendPlaybackTokenQuery(master, tokenQuery))

        val tokenizedSegment = appendPlaybackTokenQuery(
            "https://g5.akademivo.website/v/8d1de7457fa769ece8d93a13a59c8552/cdn/image-0.webp",
            tokenQuery
        )
        assertEquals(tokenizedSegment, appendPlaybackTokenQuery(tokenizedSegment, tokenQuery))
    }

    @Test
    fun testTokenAppendedWithAmpersandForExistingQuery() {
        val url = "https://cdn.example/seg.ts?foo=1"
        assertEquals(
            "$url&$tokenQuery",
            appendPlaybackTokenQuery(url, tokenQuery)
        )
    }

    @Test
    fun testTokenUnchangedWhenEmptyOrNonHttpUrl() {
        val segment = "https://g5.akademivo.website/v/8d1de7457fa769ece8d93a13a59c8552/cdn/image-0.webp"
        assertEquals(segment, appendPlaybackTokenQuery(segment, ""))
        assertEquals(
            "file:///tmp/sub.srt",
            appendPlaybackTokenQuery("file:///tmp/sub.srt", tokenQuery)
        )
    }
}
