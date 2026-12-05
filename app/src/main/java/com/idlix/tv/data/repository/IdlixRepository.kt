package com.idlix.tv.data.repository

import android.util.Log
import com.idlix.tv.IdlixTvApp
import com.idlix.tv.R
import com.idlix.tv.data.api.ApiClient
import com.idlix.tv.data.api.ApiV1Service
import com.idlix.tv.data.api.IdlixApiService
import com.idlix.tv.data.api.IdlixSource
import com.idlix.tv.data.api.MajorplayApiService
import com.idlix.tv.data.model.ApiErrorResponse
import com.idlix.tv.data.model.ClaimRequest
import com.idlix.tv.data.model.ClaimResponse
import com.idlix.tv.data.model.EpisodeResponse
import com.idlix.tv.data.model.Genre
import com.idlix.tv.data.model.MovieDetail
import com.idlix.tv.data.model.MovieItem
import com.idlix.tv.data.model.RedeemRequest
import com.idlix.tv.data.model.RedeemResponse
import com.idlix.tv.data.model.ResolvedPlayback
import com.idlix.tv.data.model.SearchResultItem
import com.idlix.tv.data.model.SeriesDetail
import com.idlix.tv.data.model.SeriesItem
import com.idlix.tv.data.model.V1Item
import com.idlix.tv.data.model.toMovieDetail
import com.idlix.tv.data.model.toMovieItem
import com.idlix.tv.data.model.toResolvedPlayback
import com.idlix.tv.data.model.toSearchResult
import com.idlix.tv.data.model.toSeriesDetail
import com.idlix.tv.data.model.toSeriesItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import retrofit2.HttpException
import java.util.concurrent.ConcurrentHashMap

typealias TurnstileChallengeHandler = suspend (
    siteKey: String,
    action: String,
    deviceId: String?,
    originUrl: String
) -> String?

class IdlixRepository(
    private val idlixApiProvider: () -> IdlixApiService = { ApiClient.idlixApi },
    private val majorplayApiProvider: () -> MajorplayApiService = { ApiClient.majorplayApi },
    private val v1ApiProvider: () -> ApiV1Service = { ApiClient.v1Api }
) {
    private val idlixApi: IdlixApiService get() = idlixApiProvider()
    private val majorplayApi: MajorplayApiService get() = majorplayApiProvider()
    private val v1Api: ApiV1Service get() = v1ApiProvider()

    private fun isDirectIdlixHost(): Boolean {
        return ApiClient.getBaseUrl().contains("idlix", ignoreCase = true)
    }

    private fun rememberSource(item: V1Item) {
        if (item.source.isBlank()) return
        if (item.id.isNotBlank()) sourceByKey[item.id] = item.source
        if (item.playId.isNotBlank()) sourceByKey[item.playId] = item.source
    }

    private fun markV1IfMissing(e: Exception) {
        if (e is HttpException && e.code() == 404) v1Disabled = true
    }

    private suspend fun v1Catalog(
        type: String?,
        page: Int = 1,
        query: String? = null
    ): List<V1Item>? {
        if (v1Disabled || isDirectIdlixHost()) return null
        return try {
            val items = v1Api.catalog(type = type, page = page, query = query).items
            items.forEach(::rememberSource)
            items
        } catch (e: Exception) {
            markV1IfMissing(e)
            Log.d(TAG, "v1 catalog unavailable: ${e.message}")
            null
        }
    }

    suspend fun getTrendingMovies(): List<MovieItem> = withContext(Dispatchers.IO) {
        v1Catalog("movie")?.map { it.toMovieItem() }?.takeIf { it.isNotEmpty() }
            ?: try {
                idlixApi.getMovies(page = 1, limit = 20, sort = "popularity").data
            } catch (_: Exception) {
                emptyList()
            }
    }

    suspend fun getPopularMovies(): List<MovieItem> = withContext(Dispatchers.IO) {
        v1Catalog("movie")?.map { it.toMovieItem() }?.takeIf { it.isNotEmpty() }
            ?: try {
                idlixApi.getMovies(page = 1, limit = 20).data
            } catch (_: Exception) {
                emptyList()
            }
    }

    suspend fun getMoviesBySort(sort: String): List<MovieItem> = withContext(Dispatchers.IO) {
        try {
            idlixApi.getMovies(page = 1, limit = 20, sort = sort).data
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun getMoviesByGenre(genreSlug: String): List<MovieItem> = withContext(Dispatchers.IO) {
        try {
            idlixApi.getMovies(page = 1, limit = 20, genre = genreSlug).data
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun getPopularSeries(): List<SeriesItem> = withContext(Dispatchers.IO) {
        v1Catalog("series")?.map { it.toSeriesItem() }?.takeIf { it.isNotEmpty() }
            ?: try {
                idlixApi.getSeries(page = 1, limit = 20, sort = "popularity").data
            } catch (_: Exception) {
                emptyList()
            }
    }

    suspend fun getSeriesBySort(sort: String): List<SeriesItem> = withContext(Dispatchers.IO) {
        try {
            idlixApi.getSeries(page = 1, limit = 20, sort = sort).data
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun getSeriesByGenre(genreSlug: String): List<SeriesItem> = withContext(Dispatchers.IO) {
        try {
            idlixApi.getSeries(page = 1, limit = 20, genre = genreSlug).data
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun getGenres(): List<Genre> = withContext(Dispatchers.IO) {
        try {
            idlixApi.getGenres().data
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun getMovieDetail(slug: String): MovieDetail? = withContext(Dispatchers.IO) {
        val source = sourceByKey[slug]
        if (source != null && !isDirectIdlixHost()) {
            try {
                val detail = v1Api.detail(source, "movie", slug)
                if (detail.playId.isNotBlank()) sourceByKey[detail.playId] = source
                return@withContext detail.toMovieDetail()
            } catch (e: Exception) {
                Log.d(TAG, "v1 movie detail unavailable: ${e.message}")
            }
        }
        try {
            idlixApi.getMovieDetail(slug)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun getSeriesDetail(slug: String): SeriesDetail? = withContext(Dispatchers.IO) {
        val source = sourceByKey[slug]
        if (source != null && !isDirectIdlixHost()) {
            try {
                val detail = v1Api.detail(source, "series", slug)
                sourceByKey[detail.playId] = source
                detail.episodes.forEach { episode ->
                    if (episode.playId.isNotBlank()) sourceByKey[episode.playId] = source
                    if (episode.id.isNotBlank()) sourceByKey[episode.id] = source
                }
                return@withContext detail.toSeriesDetail()
            } catch (e: Exception) {
                Log.d(TAG, "v1 series detail unavailable: ${e.message}")
            }
        }
        try {
            idlixApi.getSeriesDetail(slug)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun getEpisodeDetail(slug: String, season: Int, episode: Int): EpisodeResponse? = withContext(Dispatchers.IO) {
        try {
            idlixApi.getEpisodeDetail(slug, season, episode)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun search(query: String): List<SearchResultItem> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return@withContext emptyList()

        val v1Results = v1Catalog(null, page = 1, query = trimmed)?.map { it.toSearchResult() }
        if (!v1Results.isNullOrEmpty()) return@withContext v1Results

        try {
            idlixApi.search(trimmed).results
        } catch (e: Exception) {
            Log.w(TAG, "Search error: ${e.message}")
            emptyList()
        }
    }

    private fun parseApiError(rawBody: String?): ApiErrorResponse? {
        if (rawBody.isNullOrBlank()) return null
        return runCatching {
            ApiClient.json.decodeFromString<ApiErrorResponse>(rawBody)
        }.getOrNull()
    }

    private fun extractDeviceIdFromGateToken(gateToken: String): String? {
        return try {
            val rawP0 = gateToken.split(".").firstOrNull() ?: return null
            val decodedBytes = try {
                java.util.Base64.getUrlDecoder().decode(rawP0)
            } catch (_: Throwable) {
                android.util.Base64.decode(rawP0, android.util.Base64.URL_SAFE)
            }
            val p0 = String(decodedBytes, Charsets.UTF_8)
            OWNER_DID_REGEX.find(p0)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    fun prewarmStream(contentType: String, contentId: String, contentTitle: String) {
        val cacheKey = "$contentType:$contentId"
        val cached = playbackCache[cacheKey]
        if (cached != null && (System.currentTimeMillis() - cached.timestamp) < CACHE_TTL_MS) {
            return
        }
        if (activePrewarms.containsKey(cacheKey)) return

        val deferred = repoScope.async {
            try {
                val res = resolveStreamInternal(
                    contentType = contentType,
                    contentId = contentId,
                    contentTitle = contentTitle,
                    onCountdown = null,
                    onTurnstileRequired = null
                )
                res.onSuccess { resolved ->
                    playbackCache[cacheKey] = CachedPlayback(resolved)
                }
                res
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                activePrewarms.remove(cacheKey)
            }
        }
        activePrewarms[cacheKey] = deferred
    }

    suspend fun resolveStream(
        contentType: String,
        contentId: String,
        contentTitle: String,
        onCountdown: ((Int) -> Unit)? = null,
        onTurnstileRequired: TurnstileChallengeHandler? = null
    ): Result<ResolvedPlayback> = withContext(Dispatchers.IO) {
        val cacheKey = "$contentType:$contentId"

        val cached = playbackCache[cacheKey]
        if (cached != null && (System.currentTimeMillis() - cached.timestamp) < CACHE_TTL_MS) {
            onCountdown?.invoke(0)
            return@withContext Result.success(cached.playback)
        }

        val ongoing = activePrewarms[cacheKey]
        if (ongoing != null) {
            try {
                val res = ongoing.await()
                if (res.isSuccess) {
                    onCountdown?.invoke(0)
                    return@withContext res
                }
            } catch (_: Exception) {}
        }

        val res = resolveStreamInternal(
            contentType = contentType,
            contentId = contentId,
            contentTitle = contentTitle,
            onCountdown = onCountdown,
            onTurnstileRequired = onTurnstileRequired
        )
        res.onSuccess { resolved ->
            playbackCache[cacheKey] = CachedPlayback(resolved)
        }
        res
    }

    private suspend fun resolveStreamInternal(
        contentType: String,
        contentId: String,
        contentTitle: String,
        onCountdown: ((Int) -> Unit)? = null,
        onTurnstileRequired: TurnstileChallengeHandler? = null
    ): Result<ResolvedPlayback> = withContext(Dispatchers.IO) {
        try {
            var targetType = contentType
            var targetId = contentId

            if (contentType == "tv_series") {
                val series = getSeriesDetail(contentId)
                val firstEp = series?.defaultSeason?.episodes?.firstOrNull()
                    ?: series?.seasons?.firstOrNull()?.let { s ->
                        getEpisodeDetail(series.slug, s.seasonNumber, 1)?.episode
                    }

                if (firstEp != null) {
                    targetType = "episode"
                    targetId = firstEp.id
                } else {
                    return@withContext Result.failure(
                        Exception(
                            IdlixTvApp.str(
                                R.string.error_no_episodes,
                                "No episodes available for this series."
                            )
                        )
                    )
                }
            }

            // Optional v1 backend path (only when using a custom v1 proxy backend)
            val v1Source = sourceByKey[targetId]
            if (v1Source != null && !isDirectIdlixHost()) {
                try {
                    val playType = if (targetType == "episode") "episode" else targetType
                    val play = v1Api.play(v1Source, playType, targetId)
                    if (play.hlsUrl.isNotBlank()) {
                        onCountdown?.invoke(0)
                        return@withContext Result.success(play.toResolvedPlayback())
                    }
                } catch (e: Exception) {
                    Log.d(TAG, "v1 play fallback: ${e.message}")
                }
            }

            // Optional one-shot resolver path (only for non-direct proxy backends)
            if (onCountdown == null && !isDirectIdlixHost()) {
                try {
                    val resolved = idlixApi.resolvePlayback(
                        contentType = targetType,
                        contentId = targetId,
                        contentTitle = contentTitle
                    )
                    if (resolved.hlsMasterUrl.isNotBlank()) {
                        return@withContext Result.success(resolved)
                    }
                } catch (e: Exception) {
                    Log.d(TAG, "One-shot resolver fallback: ${e.message}")
                }
            }

            // Step 1: Fetch play-info (gateToken, unlockAt, verification)
            val playInfoResponse = if (targetType == "episode") {
                idlixApi.getEpisodePlayInfo(targetId)
            } else {
                idlixApi.getMoviePlayInfo(targetId)
            }

            if (!playInfoResponse.isSuccessful) {
                val errBody = runCatching { playInfoResponse.errorBody()?.string() }.getOrNull()
                val err = parseApiError(errBody)
                val msg = err?.error?.takeIf { it.isNotBlank() }
                    ?: IdlixTvApp.str(
                        R.string.error_play_info_http,
                        "Failed to fetch playback info (HTTP ${playInfoResponse.code()}).",
                        playInfoResponse.code()
                    )
                return@withContext Result.failure(Exception(msg))
            }

            val playInfo = playInfoResponse.body()
            if (playInfo == null || playInfo.gateToken.isBlank()) {
                return@withContext Result.failure(
                    Exception(
                        IdlixTvApp.str(
                            R.string.error_play_token_missing,
                            "Failed to obtain playback token."
                        )
                    )
                )
            }

            val rawRequestUrl = playInfoResponse.raw().request.url
            val activeOrigin = ApiClient.originOf(rawRequestUrl)

            // Sync device ID cookie from gateToken payload
            val extractedDid = extractDeviceIdFromGateToken(playInfo.gateToken)
                ?: ApiClient.cookieJar.getOrCreateDeviceId()
            if (extractedDid.isNotBlank()) {
                ApiClient.cookieJar.saveDeviceId(rawRequestUrl, extractedDid)
            }

            // Step 2: Synchronized countdown before Turnstile & claim
            val diffMs = when {
                playInfo.serverNow > 0 && playInfo.unlockAt > playInfo.serverNow ->
                    playInfo.unlockAt - playInfo.serverNow
                (playInfo.preroll?.countdownSec ?: 0) > 0 ->
                    (playInfo.preroll!!.countdownSec * 1000L)
                else -> 0L
            }

            if (diffMs > 0L) {
                var secondsLeft = ((diffMs + 999L) / 1000L).toInt().coerceAtMost(30)
                while (secondsLeft > 0) {
                    onCountdown?.invoke(secondsLeft)
                    delay(1000L)
                    secondsLeft--
                }
            }
            onCountdown?.invoke(0)

            // Step 3: Post-countdown Cloudflare Turnstile verification (when requested by server)
            var verificationToken: String? = null
            val initialSiteKey = playInfo.verification?.siteKey?.trim().orEmpty()
            val initialAction = playInfo.verification?.action?.takeIf { it.isNotBlank() } ?: "play"

            if (initialSiteKey.isNotBlank()) {
                if (onTurnstileRequired == null) {
                    return@withContext Result.failure(
                        Exception(
                            IdlixTvApp.str(
                                R.string.error_verification_required,
                                "Security verification is required."
                            )
                        )
                    )
                }
                verificationToken = onTurnstileRequired.invoke(
                    initialSiteKey,
                    initialAction,
                    extractedDid,
                    "$activeOrigin/"
                )
                if (verificationToken.isNullOrBlank()) {
                    return@withContext Result.failure(
                        Exception(
                            IdlixTvApp.str(
                                R.string.error_verification_cancelled,
                                "Security verification was cancelled."
                            )
                        )
                    )
                }
            }

            // Step 4: Claim playback session
            val claimEndpoint = "$activeOrigin/api/watch/session/claim"
            var validClaimRes: ClaimResponse? = null
            var retriedTurnstile = false

            for (attempt in 1..15) {
                try {
                    val claimResp = idlixApi.claimSession(
                        url = claimEndpoint,
                        request = ClaimRequest(
                            gateToken = playInfo.gateToken,
                            verificationToken = verificationToken
                        ),
                        origin = activeOrigin,
                        referer = "$activeOrigin/"
                    )

                    if (claimResp.isSuccessful) {
                        val body = claimResp.body()
                        if (body?.kind == "pentos" && body.claim.isNotBlank()) {
                            validClaimRes = body
                            break
                        }
                        if (body?.kind == "pending") {
                            val waitMs = body.remainingMs.coerceIn(500L, 4000L)
                            delay(waitMs)
                            continue
                        }
                        delay(700L)
                        continue
                    }

                    val errText = runCatching { claimResp.errorBody()?.string() }.getOrNull()
                    val apiErr = parseApiError(errText)

                    when (apiErr?.code) {
                        "VERIFICATION_UNAVAILABLE" -> {
                            return@withContext Result.failure(
                                Exception(
                                    apiErr.error?.takeIf { it.isNotBlank() }
                                        ?: IdlixTvApp.str(
                                            R.string.error_verification_unavailable,
                                            "Playback verification is currently unavailable. Please try again."
                                        )
                                )
                            )
                        }
                        "PLAYBACK_TITLE_LIMIT" -> {
                            return@withContext Result.failure(
                                Exception(
                                    apiErr.error?.takeIf { it.isNotBlank() }
                                        ?: IdlixTvApp.str(
                                            R.string.error_playback_title_limit,
                                            "Playback title limit reached."
                                        )
                                )
                            )
                        }
                        "VERIFICATION_REQUIRED" -> {
                            val retrySiteKey = initialSiteKey.ifBlank {
                                apiErr.siteKey?.trim().orEmpty()
                            }
                            if (!retriedTurnstile && retrySiteKey.isNotBlank() && onTurnstileRequired != null) {
                                retriedTurnstile = true
                                verificationToken = onTurnstileRequired.invoke(
                                    retrySiteKey,
                                    initialAction,
                                    extractedDid,
                                    "$activeOrigin/"
                                )
                                if (verificationToken.isNullOrBlank()) {
                                    return@withContext Result.failure(
                                        Exception(
                                            IdlixTvApp.str(
                                                R.string.error_verification_cancelled,
                                                "Security verification was cancelled."
                                            )
                                        )
                                    )
                                }
                                continue
                            }
                            return@withContext Result.failure(
                                Exception(
                                    apiErr.error?.takeIf { it.isNotBlank() }
                                        ?: IdlixTvApp.str(
                                            R.string.error_verification_required_play,
                                            "Security verification is required to play this video."
                                        )
                                )
                            )
                        }
                        else -> {
                            if (claimResp.code() in 400..499 && claimResp.code() != 429) {
                                val msg = apiErr?.error?.takeIf { it.isNotBlank() }
                                    ?: IdlixTvApp.str(
                                        R.string.error_claim_http,
                                        "Failed to claim playback session (HTTP ${claimResp.code()}).",
                                        claimResp.code()
                                    )
                                return@withContext Result.failure(Exception(msg))
                            }
                            delay(700L)
                        }
                    }
                } catch (e: Exception) {
                    if (attempt >= 15) {
                        val cause = e.localizedMessage?.takeIf { it.isNotBlank() }
                            ?: IdlixTvApp.str(R.string.error_network_generic, "Network error")
                        return@withContext Result.failure(
                            Exception(
                                IdlixTvApp.str(
                                    R.string.error_claim_network,
                                    "Failed to reach playback server: $cause",
                                    cause
                                )
                            )
                        )
                    }
                    delay(700L)
                }
            }

            val claimRes = validClaimRes
            if (claimRes == null || claimRes.claim.isBlank()) {
                return@withContext Result.failure(
                    Exception(
                        IdlixTvApp.str(
                            R.string.error_claim_failed,
                            "Failed to claim playback session. Please try again."
                        )
                    )
                )
            }

            // Step 5: Normalize & try redeem endpoints sequentially with mode = "browser"
            val redeemCandidates = buildRedeemUrls(claimRes.redeemUrl, activeOrigin)
            var redeemRes: RedeemResponse? = null
            val redeemFailures = mutableListOf<String>()

            for (candidateUrl in redeemCandidates) {
                val endpointLabel = summarizeEndpoint(candidateUrl)
                try {
                    if (candidateUrl.contains("idlix", ignoreCase = true) && extractedDid.isNotBlank()) {
                        candidateUrl.toHttpUrlOrNull()?.let { parsed ->
                            ApiClient.cookieJar.saveDeviceId(parsed, extractedDid)
                        }
                    }
                    val resp = majorplayApi.redeemPlay(
                        url = candidateUrl,
                        referer = "$activeOrigin/",
                        origin = activeOrigin,
                        request = RedeemRequest(claim = claimRes.claim, mode = "browser")
                    )
                    if (resp.url.isNotBlank()) {
                        redeemRes = resp
                        break
                    }
                    val emptyReason = resp.code.takeIf { it.isNotBlank() }
                        ?.let { code ->
                            IdlixTvApp.str(
                                R.string.error_hls_empty_url_code,
                                "HTTP 200 (empty stream URL, code=$code)",
                                code
                            )
                        }
                        ?: IdlixTvApp.str(
                            R.string.error_hls_empty_url,
                            "HTTP 200 (empty stream URL)"
                        )
                    Log.w(TAG, "redeem empty url ($candidateUrl): $emptyReason")
                    redeemFailures.add("[$endpointLabel] $emptyReason")
                } catch (httpEx: HttpException) {
                    val errText = runCatching { httpEx.response()?.errorBody()?.string().orEmpty() }.getOrDefault("")
                    Log.w(TAG, "redeem failed ($candidateUrl): HTTP ${httpEx.code()} $errText")
                    val apiErr = parseApiError(errText)
                    val detail = formatHttpErrorDetail(httpEx.code(), apiErr, errText)
                    redeemFailures.add("[$endpointLabel] $detail")
                } catch (e: Exception) {
                    Log.w(TAG, "redeem failed ($candidateUrl): ${e.javaClass.simpleName}: ${e.message}")
                    val detail = formatExceptionDetail(e)
                    redeemFailures.add("[$endpointLabel] $detail")
                }
            }

            if (redeemRes == null || redeemRes.url.isBlank()) {
                return@withContext Result.failure(
                    Exception(formatRedeemFailureMessage(redeemFailures))
                )
            }

            // Step 6: SubDL fallback if no Indonesian subtitle returned
            val finalSubtitles = redeemRes.subtitles.toMutableList()
            val hasIndoSub = finalSubtitles.any { it.lang.equals("id", ignoreCase = true) }

            if (!hasIndoSub) {
                try {
                    val subdlSub = SubdlRepository.fetchIndonesianSubtitle(
                        title = contentTitle,
                        type = if (targetType == "episode") "tv" else "movie",
                        context = IdlixTvApp.appContext
                    )
                    if (subdlSub != null) {
                        finalSubtitles.add(subdlSub)
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "SubDL fallback failed: ${e.message}")
                }
            }

            Result.success(
                ResolvedPlayback(
                    title = claimRes.title.ifBlank { contentTitle },
                    hlsMasterUrl = redeemRes.url,
                    subtitles = finalSubtitles,
                    durationSec = claimRes.durationSec,
                    videoId = claimRes.videoId
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private data class CachedPlayback(
        val playback: ResolvedPlayback,
        val timestamp: Long = System.currentTimeMillis()
    )

    companion object {
        private const val TAG = "IdlixRepository"
        private const val CACHE_TTL_MS = 60 * 60 * 1000L // 60 minutes
        private const val MAX_ERROR_DETAIL_LENGTH = 120
        private const val MAX_FAILURE_LINES = 4
        private val OWNER_DID_REGEX = Regex(""""owner":"d:([^"]+)"""")
        private val WHITESPACE_REGEX = Regex("\\s+")

        private val playbackCache = ConcurrentHashMap<String, CachedPlayback>()
        private val activePrewarms = ConcurrentHashMap<String, Deferred<Result<ResolvedPlayback>>>()
        private val sourceByKey = ConcurrentHashMap<String, String>()
        @Volatile
        private var v1Disabled = false
        private val repoScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

        fun clearPlaybackCache() {
            playbackCache.clear()
            activePrewarms.values.forEach { it.cancel() }
            activePrewarms.clear()
        }

        fun buildRedeemUrls(rawRedeemUrl: String, baseUrl: String): List<String> {
            val trimmedRaw = rawRedeemUrl.trim()
            val normalizedBase = baseUrl.trim().trimEnd('/')
            val candidates = LinkedHashSet<String>()

            if (trimmedRaw.isNotBlank()) {
                when {
                    trimmedRaw.startsWith("http://", ignoreCase = true) ||
                        trimmedRaw.startsWith("https://", ignoreCase = true) -> {
                        if (trimmedRaw.contains("idlix", ignoreCase = true) &&
                            trimmedRaw.contains("/watch/", ignoreCase = true) &&
                            !trimmedRaw.contains("/api/watch/", ignoreCase = true)
                        ) {
                            val idx = trimmedRaw.indexOf("/watch/", ignoreCase = true)
                            if (idx >= 0) {
                                candidates.add(
                                    trimmedRaw.replaceRange(idx, idx + "/watch/".length, "/api/watch/")
                                )
                            }
                        }
                        candidates.add(trimmedRaw)
                    }
                    trimmedRaw.startsWith("/api/", ignoreCase = true) -> {
                        candidates.add("$normalizedBase$trimmedRaw")
                    }
                    trimmedRaw.startsWith("api/", ignoreCase = true) -> {
                        candidates.add("$normalizedBase/$trimmedRaw")
                    }
                    trimmedRaw.startsWith("/") -> {
                        candidates.add("$normalizedBase/api$trimmedRaw")
                        candidates.add("$normalizedBase$trimmedRaw")
                    }
                    else -> {
                        candidates.add("$normalizedBase/api/$trimmedRaw")
                        candidates.add("$normalizedBase/$trimmedRaw")
                    }
                }
            }

            if (normalizedBase.isNotBlank()) {
                candidates.add("$normalizedBase/api/watch/session/redeem")
            }
            candidates.add(IdlixSource.DEFAULT_REDEEM_URL)
            return candidates.toList()
        }

        internal fun summarizeEndpoint(rawUrl: String): String {
            val parsed = rawUrl.toHttpUrlOrNull()
            return if (parsed != null) {
                "${parsed.host}${parsed.encodedPath}"
            } else {
                rawUrl.substringBefore('?').take(80)
            }
        }

        internal fun formatHttpErrorDetail(
            httpCode: Int,
            apiError: ApiErrorResponse?,
            rawBody: String
        ): String {
            val structured = listOfNotNull(
                apiError?.code?.trim()?.takeIf { it.isNotBlank() },
                apiError?.error?.trim()?.takeIf { it.isNotBlank() }
            ).joinToString(": ")

            val reason = when {
                structured.isNotBlank() -> structured
                rawBody.isBlank() -> ""
                rawBody.trimStart().startsWith("<") -> "HTML response"
                else -> rawBody.replace(WHITESPACE_REGEX, " ").trim()
            }

            return if (reason.isBlank()) {
                "HTTP $httpCode"
            } else {
                "HTTP $httpCode (${truncateDetail(reason)})"
            }
        }

        internal fun formatExceptionDetail(error: Throwable): String {
            val name = error.javaClass.simpleName.ifBlank { "Error" }
            val msg = error.message?.replace(WHITESPACE_REGEX, " ")?.trim().orEmpty()
            return if (msg.isBlank()) {
                name
            } else {
                "$name: ${truncateDetail(msg)}"
            }
        }

        internal fun formatRedeemFailureMessage(failureDetails: List<String>): String {
            val base = IdlixTvApp.str(
                R.string.error_hls_playlist_fetch,
                "Failed to fetch HLS master playlist."
            )
            val cleaned = failureDetails
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinct()
                .take(MAX_FAILURE_LINES)
            return if (cleaned.isEmpty()) {
                base
            } else {
                "$base\n${cleaned.joinToString("\n")}"
            }
        }

        private fun truncateDetail(text: String): String {
            return if (text.length <= MAX_ERROR_DETAIL_LENGTH) {
                text
            } else {
                text.take(MAX_ERROR_DETAIL_LENGTH - 1) + "…"
            }
        }
    }
}
