package com.idlix.tv.ui.screens.player

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.idlix.tv.IdlixTvApp
import com.idlix.tv.R
import com.idlix.tv.data.local.WatchHistoryStore
import com.idlix.tv.data.model.EpisodeItem
import com.idlix.tv.data.model.ResolvedPlayback
import com.idlix.tv.data.model.Season
import com.idlix.tv.data.model.SubdlItem
import com.idlix.tv.data.model.SubdlQuery
import com.idlix.tv.data.model.SubdlSearchResult
import com.idlix.tv.data.model.SubdlSubtitle
import com.idlix.tv.data.model.SubtitleTrack
import com.idlix.tv.data.repository.IdlixRepository
import com.idlix.tv.data.repository.SubdlRepository
import com.idlix.tv.data.util.LocaleHelper
import com.idlix.tv.data.util.SubdlTitleCleaner
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class NextEpisodeInfo(
    val episode: EpisodeItem,
    val seasonNumber: Int,
    val seriesTitle: String,
    val seriesSlug: String,
    val posterUrl: String?,
    val backdropUrl: String?
)

data class TurnstileRequest(
    val siteKey: String,
    val action: String,
    val deviceId: String?,
    val originUrl: String
)

data class PlayerUiState(
    val isLoading: Boolean = true,
    val countdownSeconds: Int = 0,
    val resolvedStream: ResolvedPlayback? = null,
    val selectedSubtitle: SubtitleTrack? = null,
    val isSubtitleEnabled: Boolean = true,
    val initialPositionMs: Long = 0L,
    val error: String? = null,
    val isSubtitlePickerVisible: Boolean = false,
    val subdlSubtitles: List<SubdlSubtitle> = emptyList(),
    val isSearchingSubdl: Boolean = false,
    val subdlCandidates: List<SubdlItem> = emptyList(),
    val subdlError: SubdlSearchResult.Error? = null,
    val subdlActiveQuery: SubdlQuery? = null,
    val isManualSearchOpen: Boolean = false,
    val manualTitle: String = "",
    val manualYear: String = "",
    val manualSeason: String = "",
    val manualEpisode: String = "",
    val isUsingSessionOverride: Boolean = false,
    val isAppearancePanelOpen: Boolean = false,
    val nextEpisode: NextEpisodeInfo? = null,
    val isNextEpisodeDismissed: Boolean = false,
    val turnstilePending: TurnstileRequest? = null
)

class PlayerViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val repository = IdlixRepository()
    private val historyStore = WatchHistoryStore.getInstance(application.applicationContext)

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private var turnstileDeferred: CompletableDeferred<String?>? = null

    private var currentContentId: String = ""
    private var currentContentType: String = ""
    private var currentContentTitle: String = ""
    private var currentPosterUrl: String? = null
    private var currentBackdropUrl: String? = null
    private var currentSlug: String? = null
    private var currentSeasonNumber: Int? = null
    private var currentEpisodeNumber: Int? = null

    private var sessionQueryOverride: SubdlQuery? = null
    private var subdlSearchJob: Job? = null

    fun loadStream(
        contentType: String,
        contentId: String,
        title: String,
        posterUrl: String? = null,
        backdropUrl: String? = null,
        slug: String? = null,
        seasonNumber: Int? = null,
        episodeNumber: Int? = null
    ) {
        turnstileDeferred?.cancel()
        turnstileDeferred = null

        currentContentId = contentId
        currentContentType = contentType
        currentContentTitle = title
        currentPosterUrl = posterUrl
        currentBackdropUrl = backdropUrl
        currentSlug = slug
        currentSeasonNumber = seasonNumber
        currentEpisodeNumber = episodeNumber

        val savedPos = historyStore.getSavedPosition(contentId)

        historyStore.recordStartPlayback(
            contentId = contentId,
            contentType = contentType,
            title = title,
            posterUrl = posterUrl,
            backdropUrl = backdropUrl,
            slug = slug,
            seasonNumber = seasonNumber,
            episodeNumber = episodeNumber
        )

        viewModelScope.launch {
            _uiState.value = PlayerUiState(
                isLoading = true,
                initialPositionMs = savedPos,
                nextEpisode = null,
                isNextEpisodeDismissed = false,
                turnstilePending = null
            )

            if (contentType == "episode" && !slug.isNullOrBlank()) {
                resolveNextEpisode(
                    seriesSlug = slug,
                    currentEpisodeId = contentId,
                    seasonNumber = seasonNumber,
                    episodeNumber = episodeNumber,
                    fallbackTitle = title,
                    posterUrl = posterUrl,
                    backdropUrl = backdropUrl
                )
            }

            val result = repository.resolveStream(
                contentType = contentType,
                contentId = contentId,
                contentTitle = title,
                onCountdown = { sec ->
                    _uiState.value = _uiState.value.copy(countdownSeconds = sec)
                },
                onTurnstileRequired = { siteKey, action, deviceId, originUrl ->
                    awaitTurnstileToken(siteKey, action, deviceId, originUrl)
                }
            )

            result.onSuccess { resolved ->
                val prefLang = LocaleHelper.getPreferredLanguage()
                val fallbackLang = if (prefLang == "id") "en" else "id"
                val defaultSub = resolved.subtitles.firstOrNull { it.lang.equals(prefLang, ignoreCase = true) }
                    ?: resolved.subtitles.firstOrNull { it.lang.equals(fallbackLang, ignoreCase = true) }
                    ?: resolved.subtitles.firstOrNull()

                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    resolvedStream = resolved,
                    selectedSubtitle = defaultSub,
                    isSubtitleEnabled = defaultSub != null,
                    turnstilePending = null
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = err.localizedMessage ?: IdlixTvApp.str(
                        R.string.failed_to_play,
                        "Failed to play video"
                    ),
                    turnstilePending = null
                )
            }
        }
    }

    private suspend fun awaitTurnstileToken(
        siteKey: String,
        action: String,
        deviceId: String?,
        originUrl: String
    ): String? {
        turnstileDeferred?.cancel()
        val deferred = CompletableDeferred<String?>()
        turnstileDeferred = deferred
        _uiState.value = _uiState.value.copy(
            turnstilePending = TurnstileRequest(
                siteKey = siteKey,
                action = action,
                deviceId = deviceId,
                originUrl = originUrl
            )
        )
        return try {
            deferred.await()
        } finally {
            if (turnstileDeferred === deferred) {
                turnstileDeferred = null
            }
            _uiState.value = _uiState.value.copy(turnstilePending = null)
        }
    }

    fun submitTurnstileToken(token: String) {
        _uiState.value = _uiState.value.copy(turnstilePending = null)
        turnstileDeferred?.complete(token)
    }

    fun cancelTurnstile() {
        _uiState.value = _uiState.value.copy(turnstilePending = null)
        turnstileDeferred?.complete(null)
    }

    fun reportPlaybackError(message: String) {
        IdlixRepository.clearPlaybackCache()
        val clean = message.trim().ifBlank {
            IdlixTvApp.str(R.string.failed_to_play, "Failed to play video")
        }
        _uiState.value = _uiState.value.copy(
            isLoading = false,
            resolvedStream = null,
            error = clean,
            turnstilePending = null
        )
    }

    private fun resolveNextEpisode(
        seriesSlug: String,
        currentEpisodeId: String,
        seasonNumber: Int?,
        episodeNumber: Int?,
        fallbackTitle: String,
        posterUrl: String?,
        backdropUrl: String?
    ) {
        viewModelScope.launch {
            try {
                val series = repository.getSeriesDetail(seriesSlug) ?: return@launch
                val seriesTitle = series.title.ifBlank { fallbackTitle.substringBefore(" -") }
                val allSeasons = series.seasons.ifEmpty {
                    if (series.defaultSeason != null) {
                        listOf(Season(seasonNumber = series.defaultSeason.seasonNumber, name = series.defaultSeason.name))
                    } else emptyList()
                }

                var currentSeasonNum = seasonNumber
                val currentEpNum = episodeNumber
                var seasonEpisodes: List<EpisodeItem> = emptyList()

                if (currentSeasonNum != null) {
                    if (series.defaultSeason?.seasonNumber == currentSeasonNum && series.defaultSeason.episodes.isNotEmpty()) {
                        seasonEpisodes = series.defaultSeason.episodes
                    } else {
                        val epDetail = repository.getEpisodeDetail(seriesSlug, currentSeasonNum, currentEpNum ?: 1)
                        seasonEpisodes = epDetail?.season?.episodes ?: emptyList()
                    }
                } else {
                    if (series.defaultSeason?.episodes?.any { it.id == currentEpisodeId } == true) {
                        currentSeasonNum = series.defaultSeason.seasonNumber
                        seasonEpisodes = series.defaultSeason.episodes
                    } else {
                        for (s in allSeasons) {
                            val epDetail = repository.getEpisodeDetail(seriesSlug, s.seasonNumber, 1)
                            val eps = epDetail?.season?.episodes ?: emptyList()
                            if (eps.any { it.id == currentEpisodeId }) {
                                currentSeasonNum = s.seasonNumber
                                seasonEpisodes = eps
                                break
                            }
                        }
                    }
                }

                if (seasonEpisodes.isEmpty()) return@launch

                val currentIndex = seasonEpisodes.indexOfFirst {
                    it.id == currentEpisodeId || (currentEpNum != null && it.episodeNumber == currentEpNum)
                }

                if (currentIndex != -1 && currentIndex + 1 < seasonEpisodes.size) {
                    val nextEp = seasonEpisodes[currentIndex + 1]
                    _uiState.value = _uiState.value.copy(
                        nextEpisode = NextEpisodeInfo(
                            episode = nextEp,
                            seasonNumber = currentSeasonNum ?: 1,
                            seriesTitle = seriesTitle,
                            seriesSlug = seriesSlug,
                            posterUrl = nextEp.fullStillUrl.ifBlank { posterUrl },
                            backdropUrl = backdropUrl ?: series.fullBackdropUrl
                        )
                    )
                } else if (currentSeasonNum != null) {
                    val currentSeasonIndex = allSeasons.indexOfFirst { it.seasonNumber == currentSeasonNum }
                    val nextSeason = if (currentSeasonIndex != -1 && currentSeasonIndex + 1 < allSeasons.size) {
                        allSeasons[currentSeasonIndex + 1]
                    } else {
                        allSeasons.firstOrNull { it.seasonNumber == currentSeasonNum + 1 }
                    }

                    if (nextSeason != null) {
                        val nextSeasonDetail = repository.getEpisodeDetail(seriesSlug, nextSeason.seasonNumber, 1)
                        val nextEp = nextSeasonDetail?.episode
                            ?: nextSeasonDetail?.season?.episodes?.firstOrNull()
                        if (nextEp != null) {
                            _uiState.value = _uiState.value.copy(
                                nextEpisode = NextEpisodeInfo(
                                    episode = nextEp,
                                    seasonNumber = nextSeason.seasonNumber,
                                    seriesTitle = seriesTitle,
                                    seriesSlug = seriesSlug,
                                    posterUrl = nextEp.fullStillUrl.ifBlank { posterUrl },
                                    backdropUrl = backdropUrl ?: series.fullBackdropUrl
                                )
                            )
                        } else {
                            _uiState.value = _uiState.value.copy(nextEpisode = null)
                        }
                    } else {
                        _uiState.value = _uiState.value.copy(nextEpisode = null)
                    }
                }
            } catch (e: Exception) {
                Log.w("PlayerViewModel", "Failed to resolve next episode: ${e.message}")
            }
        }
    }

    fun dismissNextEpisode() {
        _uiState.value = _uiState.value.copy(isNextEpisodeDismissed = true)
    }

    fun playNextEpisode(
        onReadyToPlay: ((NextEpisodeInfo) -> Unit)? = null
    ) {
        val next = _uiState.value.nextEpisode ?: return
        val nextTitle = "${next.seriesTitle} - ${next.episode.name}"
        loadStream(
            contentType = "episode",
            contentId = next.episode.id,
            title = nextTitle,
            posterUrl = next.posterUrl,
            backdropUrl = next.backdropUrl,
            slug = next.seriesSlug,
            seasonNumber = next.seasonNumber,
            episodeNumber = next.episode.episodeNumber
        )
        onReadyToPlay?.invoke(next)
    }

    fun openSubtitlePicker() {
        _uiState.value = _uiState.value.copy(
            isSubtitlePickerVisible = true,
            isManualSearchOpen = false,
            isAppearancePanelOpen = false
        )
        if (_uiState.value.subdlSubtitles.isEmpty() && !_uiState.value.isSearchingSubdl) {
            searchSubdlSubtitles()
        }
    }

    fun closeSubtitlePicker() {
        _uiState.value = _uiState.value.copy(
            isSubtitlePickerVisible = false,
            isManualSearchOpen = false,
            isAppearancePanelOpen = false
        )
    }

    fun searchSubdlSubtitles(queryOverride: SubdlQuery? = null) {
        val targetQuery = queryOverride ?: sessionQueryOverride ?: run {
            val title = currentContentTitle
            if (title.isBlank()) return
            val cleaned = SubdlTitleCleaner.clean(title)
            SubdlQuery(
                filmName = cleaned.title,
                year = cleaned.year,
                type = if (currentContentType == "episode") "tv" else "movie",
                season = currentSeasonNumber,
                episode = currentEpisodeNumber
            )
        }

        subdlSearchJob?.cancel()
        subdlSearchJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isSearchingSubdl = true,
                subdlActiveQuery = targetQuery,
                subdlError = null,
                isUsingSessionOverride = sessionQueryOverride != null
            )
            when (val result = SubdlRepository.search(targetQuery)) {
                is SubdlSearchResult.Found -> {
                    if (queryOverride != null) {
                        sessionQueryOverride = queryOverride
                    }
                    _uiState.value = _uiState.value.copy(
                        isSearchingSubdl = false,
                        subdlSubtitles = result.subtitles,
                        subdlCandidates = result.candidates,
                        subdlError = null,
                        isUsingSessionOverride = sessionQueryOverride != null
                    )
                }
                is SubdlSearchResult.NotFound -> {
                    _uiState.value = _uiState.value.copy(
                        isSearchingSubdl = false,
                        subdlSubtitles = emptyList(),
                        subdlCandidates = result.candidates,
                        subdlError = null,
                        isUsingSessionOverride = sessionQueryOverride != null
                    )
                }
                is SubdlSearchResult.Error -> {
                    _uiState.value = _uiState.value.copy(
                        isSearchingSubdl = false,
                        subdlSubtitles = emptyList(),
                        subdlCandidates = emptyList(),
                        subdlError = result,
                        isUsingSessionOverride = sessionQueryOverride != null
                    )
                }
            }
        }
    }

    fun openManualSearch() {
        val defaultCleaned = SubdlTitleCleaner.clean(currentContentTitle)
        val initialTitle = sessionQueryOverride?.filmName ?: defaultCleaned.title
        val initialYear = (sessionQueryOverride?.year ?: defaultCleaned.year)?.toString() ?: ""
        val initialSeason = (sessionQueryOverride?.season ?: currentSeasonNumber)?.toString() ?: ""
        val initialEpisode = (sessionQueryOverride?.episode ?: currentEpisodeNumber)?.toString() ?: ""

        _uiState.value = _uiState.value.copy(
            isManualSearchOpen = true,
            isAppearancePanelOpen = false,
            manualTitle = initialTitle,
            manualYear = initialYear,
            manualSeason = initialSeason,
            manualEpisode = initialEpisode
        )
    }

    fun closeManualSearch() {
        _uiState.value = _uiState.value.copy(isManualSearchOpen = false)
    }

    fun updateManualTitle(title: String) {
        _uiState.value = _uiState.value.copy(manualTitle = title)
    }

    fun updateManualYear(year: String) {
        _uiState.value = _uiState.value.copy(manualYear = year)
    }

    fun updateManualSeason(season: String) {
        _uiState.value = _uiState.value.copy(manualSeason = season)
    }

    fun updateManualEpisode(episode: String) {
        _uiState.value = _uiState.value.copy(manualEpisode = episode)
    }

    fun submitManualSearch() {
        val title = _uiState.value.manualTitle.trim()
        if (title.length < 2) return

        val yearInt = _uiState.value.manualYear.trim().toIntOrNull()
        val seasonInt = _uiState.value.manualSeason.trim().toIntOrNull()
        val episodeInt = _uiState.value.manualEpisode.trim().toIntOrNull()

        val query = SubdlQuery(
            filmName = title,
            year = yearInt,
            type = if (currentContentType == "episode" || seasonInt != null) "tv" else "movie",
            season = seasonInt,
            episode = episodeInt
        )

        _uiState.value = _uiState.value.copy(isManualSearchOpen = false)
        searchSubdlSubtitles(queryOverride = query)
    }

    fun selectSubdlCandidate(candidate: SubdlItem) {
        val query = SubdlQuery(
            sdId = candidate.sd_id,
            filmName = candidate.name,
            year = candidate.year,
            type = candidate.type ?: if (currentContentType == "episode") "tv" else "movie",
            season = currentSeasonNumber,
            episode = currentEpisodeNumber
        )
        _uiState.value = _uiState.value.copy(isManualSearchOpen = false)
        searchSubdlSubtitles(queryOverride = query)
    }

    fun restoreOriginalTitle() {
        sessionQueryOverride = null
        _uiState.value = _uiState.value.copy(
            isUsingSessionOverride = false,
            isManualSearchOpen = false
        )
        searchSubdlSubtitles(queryOverride = null)
    }

    fun openAppearancePanel() {
        _uiState.value = _uiState.value.copy(
            isAppearancePanelOpen = true,
            isManualSearchOpen = false
        )
    }

    fun closeAppearancePanel() {
        _uiState.value = _uiState.value.copy(isAppearancePanelOpen = false)
    }

    fun selectSubtitleTrack(track: SubtitleTrack?) {
        _uiState.value = _uiState.value.copy(
            selectedSubtitle = track,
            isSubtitleEnabled = track != null,
            isSubtitlePickerVisible = false
        )
    }

    fun selectSubdlSubtitle(
        sub: SubdlSubtitle,
        onSubtitleReady: (SubtitleTrack) -> Unit
    ) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSearchingSubdl = true)
            val downloaded = SubdlRepository.downloadSubtitle(
                sub = sub,
                context = getApplication<Application>().applicationContext
            )
            _uiState.value = _uiState.value.copy(isSearchingSubdl = false)

            if (downloaded != null) {
                val currentStream = _uiState.value.resolvedStream
                if (currentStream != null) {
                    val updatedSubs = currentStream.subtitles.toMutableList()
                    updatedSubs.removeAll { it.path == downloaded.path }
                    updatedSubs.add(0, downloaded)
                    _uiState.value = _uiState.value.copy(
                        resolvedStream = currentStream.copy(subtitles = updatedSubs),
                        selectedSubtitle = downloaded,
                        isSubtitleEnabled = true,
                        isSubtitlePickerVisible = false
                    )
                }
                onSubtitleReady(downloaded)
            }
        }
    }

    fun toggleSubtitle() {
        val current = _uiState.value.isSubtitleEnabled
        _uiState.value = _uiState.value.copy(isSubtitleEnabled = !current)
    }

    fun saveProgress(currentPosMs: Long, durationMs: Long) {
        if (currentContentId.isNotBlank() && durationMs > 0) {
            historyStore.updateProgress(currentContentId, currentPosMs, durationMs)
        }
    }

    override fun onCleared() {
        turnstileDeferred?.cancel()
        subdlSearchJob?.cancel()
        super.onCleared()
    }
}
