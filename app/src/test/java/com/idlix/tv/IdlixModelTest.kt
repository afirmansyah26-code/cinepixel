package com.idlix.tv

import com.idlix.tv.data.api.ApiClient
import com.idlix.tv.data.api.IdlixSource
import com.idlix.tv.data.model.ApiErrorResponse
import com.idlix.tv.data.model.ClaimRequest
import com.idlix.tv.data.model.ClaimResponse
import com.idlix.tv.data.model.MovieListResponse
import com.idlix.tv.data.model.PlayInfoResponse
import com.idlix.tv.data.model.RedeemRequest
import com.idlix.tv.data.model.RedeemResponse
import com.idlix.tv.data.model.SearchResponse
import com.idlix.tv.data.repository.IdlixRepository
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IdlixModelTest {

    @Test
    fun testMovieListDeserialization() {
        val sampleJson = """
        {
          "data": [
            {
              "id": "a22c5860-fe44-4a14-8ab4-61a23d26ab06",
              "title": "Fuori",
              "slug": "fuori-2025",
              "posterPath": "/gxSkBOfTEOX2f6KhqMFSXf24nMo.jpg",
              "backdropPath": "/k9Oe0KXL1qYnEddxr1WR4VkB8eW.jpg",
              "releaseDate": "2025-05-22",
              "voteAverage": 6.40,
              "viewCount": 259,
              "quality": "WEB-DL",
              "country": "FR",
              "runtime": 117
            }
          ],
          "pagination": {
            "page": 1,
            "limit": 20,
            "total": 100,
            "totalPages": 5
          }
        }
        """.trimIndent()

        val parsed = ApiClient.json.decodeFromString<MovieListResponse>(sampleJson)
        assertEquals(1, parsed.data.size)
        val movie = parsed.data[0]
        assertEquals("Fuori", movie.title)
        assertEquals("https://image.tmdb.org/t/p/w342/gxSkBOfTEOX2f6KhqMFSXf24nMo.jpg", movie.fullPosterUrl)
        assertEquals("https://image.tmdb.org/t/p/w1280/k9Oe0KXL1qYnEddxr1WR4VkB8eW.jpg", movie.fullBackdropUrl)
        assertEquals("6.4", movie.formattedRating)
    }

    @Test
    fun testSearchDeserializationWithRealData() {
        val searchJson = """
        {
          "results": [
            {
              "id": "5f561446-98c4-4e26-908c-301dc8113384",
              "contentType": "movie",
              "title": "The Batman",
              "originalTitle": "The Batman",
              "overview": "In his second year of fighting crime...",
              "genres": [
                "Crime",
                "Mystery",
                "Thriller"
              ],
              "releaseDate": "2022-03-01",
              "originalLanguage": "en",
              "voteAverage": 7.66,
              "viewCount": 32089,
              "popularityScore": 978,
              "posterPath": "/74xTEgt7R36Fpooo50r9T25onhq.jpg",
              "backdropPath": "/rvtdN5XkWAfGX6xDuPL6yYS2seK.jpg",
              "quality": "WEB-DL",
              "slug": "the-batman-2022",
              "commentCount": 25
            }
          ],
          "total": 108,
          "order": "popular"
        }
        """.trimIndent()

        val searchResponse = ApiClient.json.decodeFromString<SearchResponse>(searchJson)
        assertEquals(1, searchResponse.results.size)
        val item = searchResponse.results[0]
        assertEquals("The Batman", item.title)
        assertEquals("the-batman-2022", item.slug)
        assertEquals("7.7", item.formattedRating)
        assertEquals(3, item.genres.size)
        assertEquals("Crime", item.genres[0])
    }

    @Test
    fun testPlayInfoAndClaimDeserialization() {
        val playInfoJson = """
        {
          "kind": "gate",
          "gateToken": "sample_gate_jwt",
          "serverNow": 1792580280608,
          "unlockAt": 1792580295608,
          "viewerTier": "guest",
          "maxHeight": 720,
          "preroll": {"countdownSec": 15},
          "verification": {"siteKey": "0x4AAAAAAA_test", "action": "play"}
        }
        """.trimIndent()

        val playInfo = ApiClient.json.decodeFromString<PlayInfoResponse>(playInfoJson)
        assertEquals("sample_gate_jwt", playInfo.gateToken)
        assertEquals(1792580295608L, playInfo.unlockAt)
        assertEquals(15, playInfo.preroll?.countdownSec)
        assertEquals("0x4AAAAAAA_test", playInfo.verification?.siteKey)
        assertEquals("play", playInfo.verification?.action)

        val claimReqJson = ApiClient.json.encodeToString(
            ClaimRequest(gateToken = "sample_gate_jwt", verificationToken = "cf_token_123")
        )
        assertTrue(claimReqJson.contains("cf_token_123"))

        // Tanpa token verifikasi, field tidak boleh dikirim sebagai null eksplisit:
        // server IDLIX menolak claim tersebut saat tahap redeem.
        val claimReqWithoutToken = ApiClient.json.encodeToString(
            ClaimRequest(gateToken = "sample_gate_jwt")
        )
        assertTrue(claimReqWithoutToken.contains("\"gateToken\":\"sample_gate_jwt\""))
        assertFalse(claimReqWithoutToken.contains("verificationToken"))

        val claimJson = """
        {
          "kind": "pentos",
          "claim": "sample_claim_jwt",
          "claimExpiresAt": 1792585991,
          "redeemUrl": "/watch/session/redeem",
          "videoId": "vkkj-VpTuVxK",
          "title": "Selfless (2015)",
          "durationSec": 7015,
          "viewerTier": "guest",
          "maxHeight": 720,
          "qualityLadder": [720],
          "remainingMs": 0
        }
        """.trimIndent()

        val claim = ApiClient.json.decodeFromString<ClaimResponse>(claimJson)
        assertEquals("vkkj-VpTuVxK", claim.videoId)
        assertEquals("/watch/session/redeem", claim.redeemUrl)

        val redeemJson = """
        {
          "code": "ok",
          "url": "https://e2e.majorplay.net/v/z4/vkkj/master.m3u8?t=abc",
          "expiresAt": 1792583896,
          "subtitles": [
            {
              "lang": "id",
              "label": "Indonesian",
              "path": "https://e2e.majorplay.net/v/z4/sub.vtt"
            }
          ]
        }
        """.trimIndent()

        val redeem = ApiClient.json.decodeFromString<RedeemResponse>(redeemJson)
        assertEquals("ok", redeem.code)
        assertEquals(1, redeem.subtitles.size)
        assertEquals("id", redeem.subtitles[0].lang)
        assertEquals("https://e2e.majorplay.net/v/z4/sub.vtt", redeem.subtitles[0].path)
    }

    @Test
    fun testRedeemRequestSerializationIncludesMode() {
        val defaultModeJson = ApiClient.json.encodeToString(RedeemRequest(claim = "sample_claim"))
        assertEquals("""{"claim":"sample_claim","mode":"browser"}""", defaultModeJson)

        val castModeJson = ApiClient.json.encodeToString(
            RedeemRequest(claim = "sample_claim", mode = "cast")
        )
        assertEquals("""{"claim":"sample_claim","mode":"cast"}""", castModeJson)
    }

    @Test
    fun testApiErrorResponseAndRedeemUrlNormalization() {
        val errJson = """
        {
          "error": "Device limit reached",
          "code": "AUTH_DEVICE_LIMIT_REACHED",
          "limit": 2,
          "currentCount": 2
        }
        """.trimIndent()

        val err = ApiClient.json.decodeFromString<ApiErrorResponse>(errJson)
        assertEquals("AUTH_DEVICE_LIMIT_REACHED", err.code)
        assertEquals(2, err.limit)
        assertEquals(2, err.currentCount)

        val relative = IdlixRepository.buildRedeemUrls(
            rawRedeemUrl = "/watch/session/redeem",
            baseUrl = "https://z4.idlixku.com/"
        )
        assertEquals(
            listOf("https://z4.idlixku.com/api/watch/session/redeem"),
            relative
        )

        val legacyAbsolute = IdlixRepository.buildRedeemUrls(
            rawRedeemUrl = "https://z3.idlixku.com/watch/session/redeem",
            baseUrl = "https://z3.idlixku.com"
        )
        assertEquals(
            listOf("https://z4.idlixku.com/api/watch/session/redeem"),
            legacyAbsolute
        )

        val external = IdlixRepository.buildRedeemUrls(
            rawRedeemUrl = "https://e2e.majorplay.net/api/play",
            baseUrl = "https://z4.idlixku.com"
        )
        assertEquals(listOf("https://e2e.majorplay.net/api/play"), external)

        val blankRaw = IdlixRepository.buildRedeemUrls(
            rawRedeemUrl = "",
            baseUrl = "https://z4.idlixku.com/"
        )
        assertEquals(
            listOf("https://z4.idlixku.com/api/watch/session/redeem"),
            blankRaw
        )

        assertEquals("https://z4.idlixku.com/", IdlixSource.DEFAULT_BASE_URL)
        assertEquals(
            IdlixSource.DEFAULT_ORIGIN,
            IdlixSource.canonicalOrigin("https://z3.idlixku.com/")
        )
    }

    @Test
    fun testResolvedPlaybackDeserialization() {
        val sampleJson = """
        {
          "title": "Hope (2026)",
          "hlsMasterUrl": "https://e2e.majorplay.net/v/z4/master.m3u8",
          "subtitles": [
            {
              "lang": "id",
              "label": "Indonesian",
              "path": "https://e2e.majorplay.net/v/z4/sub_id.vtt"
            }
          ],
          "durationSec": 7200,
          "videoId": "v-12345"
        }
        """.trimIndent()

        val parsed = ApiClient.json.decodeFromString<com.idlix.tv.data.model.ResolvedPlayback>(sampleJson)
        assertEquals("Hope (2026)", parsed.title)
        assertEquals("https://e2e.majorplay.net/v/z4/master.m3u8", parsed.hlsMasterUrl)
        assertEquals(1, parsed.subtitles.size)
        assertEquals("id", parsed.subtitles[0].lang)
        assertEquals(7200, parsed.durationSec)
    }

    @Test
    fun testRedeemErrorFormatting() {
        assertEquals(
            "example.com/api/play",
            IdlixRepository.summarizeEndpoint("https://example.com/api/play?token=secret")
        )
        assertEquals(
            "HTTP 403 (FORBIDDEN: Access denied)",
            IdlixRepository.formatHttpErrorDetail(
                httpCode = 403,
                apiError = ApiErrorResponse(error = "Access denied", code = "FORBIDDEN"),
                rawBody = """{"code":"FORBIDDEN","error":"Access denied"}"""
            )
        )
        assertEquals(
            "HTTP 502 (HTML response)",
            IdlixRepository.formatHttpErrorDetail(
                httpCode = 502,
                apiError = null,
                rawBody = "<html><body>Bad Gateway</body></html>"
            )
        )
        assertEquals(
            "IllegalStateException: timeout",
            IdlixRepository.formatExceptionDetail(IllegalStateException("timeout"))
        )
        assertEquals(
            "Failed to fetch HLS master playlist.",
            IdlixRepository.formatRedeemFailureMessage(emptyList())
        )
        val formatted = IdlixRepository.formatRedeemFailureMessage(
            listOf(
                "[example.com/a] HTTP 404",
                "[example.com/a] HTTP 404",
                "[example.com/b] IOException: reset"
            )
        )
        assertEquals(
            "Failed to fetch HLS master playlist.\n[example.com/a] HTTP 404\n[example.com/b] IOException: reset",
            formatted
        )
    }

    @Test
    fun testRealLiveSearchApi() = kotlinx.coroutines.runBlocking {
        if (System.getenv("RUN_LIVE_TESTS") != "true") {
            return@runBlocking
        }
        val repo = IdlixRepository()
        val results = repo.search("Reacher")
        assertNotNull(results)
    }
}
