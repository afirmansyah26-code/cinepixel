package com.idlix.tv.ui.screens.player

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.SingleSampleMediaSource
import androidx.media3.exoplayer.text.TextOutput
import androidx.media3.exoplayer.text.TextRenderer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.tv.material3.Button as TvButton
import androidx.tv.material3.ButtonDefaults as TvButtonDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import com.idlix.tv.R
import com.idlix.tv.data.api.ApiClient
import com.idlix.tv.data.local.PlayerAppearanceStore
import com.idlix.tv.data.model.SubtitleTrack
import com.idlix.tv.data.util.LocaleHelper
import com.idlix.tv.ui.components.TurnstileVerificationDialog
import com.idlix.tv.ui.components.TvLoadingSpinner
import com.idlix.tv.ui.mobile.MobilePlayerControls
import com.idlix.tv.ui.mobile.MobileSubtitlePickerModal
import com.idlix.tv.ui.mobile.MobileSubtitlePositionEditorScreen
import com.idlix.tv.ui.player.SubtitleOverlay
import com.idlix.tv.ui.player.rememberPlayerCues
import com.idlix.tv.ui.theme.NetflixLightGray
import com.idlix.tv.ui.theme.NetflixRed
import com.idlix.tv.ui.theme.NetflixWhite
import com.idlix.tv.ui.util.LocalIsTv
import com.idlix.tv.ui.util.appendPlaybackTokenQuery
import kotlinx.coroutines.delay
import java.util.ArrayList

@OptIn(UnstableApi::class)
private class QueryPreservingDataSource(
    private val upstream: androidx.media3.datasource.DataSource,
    private val tokenQuery: String
) : androidx.media3.datasource.DataSource {

    override fun addTransferListener(transferListener: androidx.media3.datasource.TransferListener) {
        upstream.addTransferListener(transferListener)
    }

    override fun open(dataSpec: androidx.media3.datasource.DataSpec): Long {
        val uri = dataSpec.uri
        val uriStr = uri.toString()
        val finalUriStr = appendPlaybackTokenQuery(uriStr, tokenQuery)
        val finalUri = if (finalUriStr != uriStr) Uri.parse(finalUriStr) else uri
        val finalSpec = if (finalUri != uri) {
            dataSpec.buildUpon().setUri(finalUri).build()
        } else {
            dataSpec
        }
        return upstream.open(finalSpec)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        return upstream.read(buffer, offset, length)
    }

    override fun getUri(): Uri? = upstream.uri

    override fun getResponseHeaders(): Map<String, List<String>> = upstream.responseHeaders

    override fun close() {
        upstream.close()
    }
}

@OptIn(UnstableApi::class)
private class QueryPreservingDataSourceFactory(
    private val upstreamFactory: androidx.media3.datasource.DataSource.Factory,
    private val tokenQuery: String
) : androidx.media3.datasource.DataSource.Factory {
    override fun createDataSource(): androidx.media3.datasource.DataSource {
        return QueryPreservingDataSource(upstreamFactory.createDataSource(), tokenQuery)
    }
}

private fun safeSeekForward(player: Player, deltaMs: Long = 10_000L) {
    val dur = player.duration
    val target = player.currentPosition + deltaMs
    val clamped = if (dur > 0L && dur != C.TIME_UNSET) target.coerceAtMost(dur) else target
    player.seekTo(clamped.coerceAtLeast(0L))
}

@OptIn(UnstableApi::class)
private fun formatPlaybackError(context: Context, error: PlaybackException): String {
    var cursor: Throwable? = error.cause
    var httpCause: HttpDataSource.InvalidResponseCodeException? = null
    var depth = 0
    while (cursor != null && depth < 6) {
        if (cursor is HttpDataSource.InvalidResponseCodeException) {
            httpCause = cursor
            break
        }
        cursor = cursor.cause
        depth++
    }
    val detail = when {
        httpCause != null -> {
            val statusText = httpCause.responseMessage?.takeIf { it.isNotBlank() }?.let { " $it" }.orEmpty()
            "${error.errorCodeName} (HTTP ${httpCause.responseCode}$statusText)"
        }
        error.cause != null -> {
            val causeName = error.cause?.javaClass?.simpleName.orEmpty()
            val causeMsg = error.cause?.message?.replace(Regex("\\s+"), " ")?.trim()?.take(120).orEmpty()
            if (causeMsg.isNotBlank()) "${error.errorCodeName}: $causeName ($causeMsg)"
            else "${error.errorCodeName}: $causeName"
        }
        else -> error.errorCodeName
    }
    val headline = context.getString(R.string.error_hls_playback)
    return "$headline\n$detail"
}

@OptIn(UnstableApi::class)
private fun applyPlayerResizeMode(playerView: PlayerView, mode: Int) {
    playerView.resizeMode = mode
    val (targetScaleX, targetScaleY) = when (mode) {
        AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> 1.333f to 1.333f
        AspectRatioFrameLayout.RESIZE_MODE_FILL -> 1.0f to 1.333f
        else -> 1.0f to 1.0f
    }
    playerView.videoSurfaceView?.let { surface ->
        val applyScale = {
            surface.pivotX = surface.width / 2f
            surface.pivotY = surface.height / 2f
            surface.scaleX = targetScaleX
            surface.scaleY = targetScaleY
        }
        if (surface.width > 0 && surface.height > 0) {
            applyScale()
        } else {
            surface.post(applyScale)
        }
    }
}

@OptIn(UnstableApi::class, ExperimentalTvMaterial3Api::class)
@Composable
fun PlayerScreen(
    contentType: String,
    contentId: String,
    title: String,
    posterUrl: String? = null,
    backdropUrl: String? = null,
    slug: String? = null,
    seasonNumber: Int? = null,
    episodeNumber: Int? = null,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PlayerViewModel = viewModel()
) {
    val context = LocalContext.current
    val view = LocalView.current
    val isTv = LocalIsTv.current
    val activity = context as? Activity
    val uiState by viewModel.uiState.collectAsState()
    val appearance by PlayerAppearanceStore.appearance.collectAsState()

    var resizeMode by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    val playerViewRef = remember { mutableStateOf<PlayerView?>(null) }
    var isLandscapeMode by remember { mutableStateOf(true) }
    var isScreenLocked by remember { mutableStateOf(false) }
    var isEditingPositionOnVideo by remember { mutableStateOf(false) }

    // Immersive fullscreen + keep screen on + Mobile auto-landscape lifecycle
    DisposableEffect(isTv) {
        val window = activity?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())

        if (!isTv) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }

        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            if (!isTv) {
                controller?.show(WindowInsetsCompat.Type.systemBars())
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }
        }
    }

    LaunchedEffect(isLandscapeMode, isTv) {
        if (!isTv) {
            activity?.requestedOrientation = if (isLandscapeMode) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }
        }
    }

    var showControls by remember { mutableStateOf(true) }
    var currentPos by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var isPlaying by remember { mutableStateOf(true) }
    var isScrubbing by remember { mutableStateOf(false) }
    var userInteractionCount by remember { mutableIntStateOf(0) }

    val remainingMs = if (duration > 0L) (duration - currentPos).coerceAtLeast(0L) else Long.MAX_VALUE
    val isNearEnd = duration > 120_000L && remainingMs in 1L..90_000L
    val isNextPromptVisible = isNearEnd && uiState.nextEpisode != null && !uiState.isNextEpisodeDismissed

    val rootFocusRequester = remember { FocusRequester() }
    val playButtonFocusRequester = remember { FocusRequester() }

    var activePlayer: ExoPlayer? by remember { mutableStateOf(null) }

    BackHandler(enabled = !isTv) {
        when {
            isEditingPositionOnVideo -> {
                isEditingPositionOnVideo = false
                activePlayer?.play()
            }
            uiState.turnstilePending != null -> viewModel.cancelTurnstile()
            uiState.isSubtitlePickerVisible -> viewModel.closeSubtitlePicker()
            isScreenLocked -> { /* Ignore accidental back while locked */ }
            isNextPromptVisible -> viewModel.dismissNextEpisode()
            else -> onBack()
        }
    }

    LaunchedEffect(contentType, contentId) {
        viewModel.loadStream(
            contentType = contentType,
            contentId = contentId,
            title = title,
            posterUrl = posterUrl,
            backdropUrl = backdropUrl,
            slug = slug,
            seasonNumber = seasonNumber,
            episodeNumber = episodeNumber
        )
    }

    LaunchedEffect(isTv) {
        if (isTv) {
            runCatching { rootFocusRequester.requestFocus() }
        }
    }

    // Auto-hide controls after inactivity
    LaunchedEffect(showControls, uiState.isSubtitlePickerVisible, isScrubbing, userInteractionCount, isScreenLocked, isEditingPositionOnVideo) {
        if (uiState.isSubtitlePickerVisible || isScrubbing || isScreenLocked || isEditingPositionOnVideo) {
            return@LaunchedEffect
        }
        if (showControls) {
            delay(if (isTv) 6000L else 4500L)
            showControls = false
        } else if (isTv) {
            runCatching { rootFocusRequester.requestFocus() }
        }
    }

    LaunchedEffect(showControls, isTv, uiState.isSubtitlePickerVisible, isEditingPositionOnVideo) {
        if (isTv && showControls && !uiState.isSubtitlePickerVisible && !isEditingPositionOnVideo) {
            delay(50)
            runCatching { playButtonFocusRequester.requestFocus() }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(appearance.backgroundColor))
            .then(
                if (isTv) {
                    Modifier
                        .focusRequester(rootFocusRequester)
                        .focusable()
                        .onKeyEvent { keyEvent ->
                            if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                                when (keyEvent.nativeKeyEvent.keyCode) {
                                    KeyEvent.KEYCODE_BACK -> {
                                        when {
                                            isEditingPositionOnVideo -> {
                                                isEditingPositionOnVideo = false
                                                activePlayer?.play()
                                                true
                                            }
                                            uiState.turnstilePending != null -> {
                                                viewModel.cancelTurnstile()
                                                true
                                            }
                                            uiState.isSubtitlePickerVisible -> {
                                                viewModel.closeSubtitlePicker()
                                                true
                                            }
                                            isNextPromptVisible -> {
                                                viewModel.dismissNextEpisode()
                                                true
                                            }
                                            isScrubbing -> {
                                                isScrubbing = false
                                                runCatching { playButtonFocusRequester.requestFocus() }
                                                true
                                            }
                                            showControls -> {
                                                showControls = false
                                                true
                                            }
                                            else -> {
                                                onBack()
                                                true
                                            }
                                        }
                                    }
                                    KeyEvent.KEYCODE_DPAD_CENTER,
                                    KeyEvent.KEYCODE_ENTER,
                                    KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                                        if (!showControls) {
                                            showControls = true
                                            true
                                        } else false
                                    }
                                    KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                                    KeyEvent.KEYCODE_MEDIA_PLAY,
                                    KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                                        activePlayer?.let { p ->
                                            if (p.isPlaying) p.pause() else p.play()
                                        }
                                        showControls = true
                                        true
                                    }
                                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                                        if (!showControls) {
                                            activePlayer?.let { p ->
                                                p.seekTo((p.currentPosition - 10000L).coerceAtLeast(0L))
                                            }
                                            showControls = true
                                            true
                                        } else false
                                    }
                                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                                        if (!showControls) {
                                            activePlayer?.let { p -> safeSeekForward(p) }
                                            showControls = true
                                            true
                                        } else false
                                    }
                                    KeyEvent.KEYCODE_DPAD_UP,
                                    KeyEvent.KEYCODE_DPAD_DOWN -> {
                                        if (!showControls) {
                                            showControls = true
                                            true
                                        } else false
                                    }
                                    else -> false
                                }
                            } else false
                        }
                } else Modifier
            )
    ) {
        if (uiState.isLoading) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                TvLoadingSpinner()
                Spacer(modifier = Modifier.height(16.dp))

                if (uiState.countdownSeconds > 0) {
                    Text(
                        text = stringResource(R.string.loading_secure_stream),
                        color = NetflixWhite,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.starting_in_seconds, uiState.countdownSeconds),
                        color = NetflixLightGray,
                        fontSize = 13.sp
                    )
                } else {
                    Text(
                        text = stringResource(R.string.connecting_to_media),
                        color = NetflixLightGray,
                        fontSize = 14.sp
                    )
                }
            }
        } else if (uiState.error != null) {
            val fullError = uiState.error ?: stringResource(R.string.failed_to_play)
            val errorLines = fullError.lines().filter { it.isNotBlank() }
            val errorHeadline = errorLines.firstOrNull() ?: fullError
            val errorDetails = errorLines.drop(1).joinToString("\n")

            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .widthIn(max = 580.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = errorHeadline,
                    color = NetflixWhite,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                if (errorDetails.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = errorDetails,
                        color = NetflixLightGray,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        textAlign = TextAlign.Center
                    )
                }
                Spacer(modifier = Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (isTv) {
                        TvButton(
                            onClick = {
                                viewModel.loadStream(
                                    contentType, contentId, title,
                                    posterUrl, backdropUrl, slug, seasonNumber, episodeNumber
                                )
                            },
                            colors = TvButtonDefaults.colors(
                                containerColor = NetflixRed,
                                contentColor = NetflixWhite
                            )
                        ) {
                            Text(text = stringResource(R.string.try_again))
                        }

                        TvButton(
                            onClick = onBack,
                            colors = TvButtonDefaults.colors(
                                containerColor = NetflixLightGray.copy(alpha = 0.3f),
                                contentColor = NetflixWhite
                            )
                        ) {
                            Text(text = stringResource(R.string.back))
                        }
                    } else {
                        androidx.compose.material3.Button(
                            onClick = {
                                viewModel.loadStream(
                                    contentType, contentId, title,
                                    posterUrl, backdropUrl, slug, seasonNumber, episodeNumber
                                )
                            },
                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                containerColor = NetflixRed,
                                contentColor = NetflixWhite
                            )
                        ) {
                            androidx.compose.material3.Text(
                                text = stringResource(R.string.try_again),
                                color = NetflixWhite
                            )
                        }

                        androidx.compose.material3.OutlinedButton(onClick = onBack) {
                            androidx.compose.material3.Text(
                                text = stringResource(R.string.back),
                                color = NetflixWhite
                            )
                        }
                    }
                }
            }
        } else if (uiState.resolvedStream != null) {
            val resolved = uiState.resolvedStream!!

            val parsedMasterUri = remember(resolved.hlsMasterUrl) {
                runCatching { Uri.parse(resolved.hlsMasterUrl) }.getOrNull()
            }
            val tokenQuery = remember(parsedMasterUri) {
                parsedMasterUri?.encodedQuery.orEmpty()
            }
            val masterHost = remember(parsedMasterUri) {
                parsedMasterUri?.host
            }
            val activeOrigin = remember(resolved.hlsMasterUrl) {
                ApiClient.getActiveOrigin()
            }

            val baseHttpFactory = remember(activeOrigin) {
                OkHttpDataSource.Factory(ApiClient.playerOkHttpClient)
                    .setUserAgent("Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36")
                    .setDefaultRequestProperties(
                        mapOf(
                            "Referer" to "$activeOrigin/",
                            "Origin" to activeOrigin
                        )
                    )
            }

            val httpDataSourceFactory = remember(baseHttpFactory, tokenQuery) {
                QueryPreservingDataSourceFactory(baseHttpFactory, tokenQuery)
            }

            fun buildMediaSource(
                masterUrl: String,
                sub: SubtitleTrack?
            ): androidx.media3.exoplayer.source.MediaSource {
                val mediaItem = MediaItem.Builder()
                    .setUri(masterUrl)
                    .setMimeType(MimeTypes.APPLICATION_M3U8)
                    .build()

                val hlsSource = HlsMediaSource.Factory(httpDataSourceFactory)
                    .createMediaSource(mediaItem)
                if (sub == null) return hlsSource

                val mimeType = if (sub.path.endsWith(".srt", ignoreCase = true)) {
                    MimeTypes.APPLICATION_SUBRIP
                } else {
                    MimeTypes.TEXT_VTT
                }

                val subtitleConfig = MediaItem.SubtitleConfiguration.Builder(Uri.parse(sub.path))
                    .setMimeType(mimeType)
                    .setLanguage(sub.lang)
                    .setLabel(sub.label)
                    .setSelectionFlags(C.SELECTION_FLAG_DEFAULT or C.SELECTION_FLAG_FORCED)
                    .build()

                val subUri = Uri.parse(sub.path)
                val subDataSourceFactory = when {
                    subUri.scheme == "file" || subUri.scheme == null ->
                        DefaultDataSource.Factory(context)
                    !masterHost.isNullOrBlank() && subUri.host.equals(masterHost, ignoreCase = true) ->
                        httpDataSourceFactory
                    else ->
                        baseHttpFactory
                }

                val subtitleSource = SingleSampleMediaSource.Factory(subDataSourceFactory)
                    .setTreatLoadErrorsAsEndOfStream(true)
                    .createMediaSource(subtitleConfig, C.TIME_UNSET)

                return MergingMediaSource(hlsSource, subtitleSource)
            }

            val exoPlayer = remember(context, resolved.hlsMasterUrl) {
                val renderersFactory = object : DefaultRenderersFactory(context) {
                    override fun buildTextRenderers(
                        context: Context,
                        output: TextOutput,
                        outputLooper: Looper,
                        extensionRendererMode: Int,
                        out: ArrayList<Renderer>
                    ) {
                        val renderer = TextRenderer(output, outputLooper)
                        renderer.experimentalSetLegacyDecodingEnabled(true)
                        out.add(renderer)
                    }
                }

                val loadControl = DefaultLoadControl.Builder()
                    .setBufferDurationsMs(15000, 50000, 2500, 5000)
                    .setPrioritizeTimeOverSizeThresholds(true)
                    .build()

                ExoPlayer.Builder(context, renderersFactory)
                    .setLoadControl(loadControl)
                    .build().apply {
                        val prefLang = LocaleHelper.getPreferredLanguage()
                        val fallbackLang = if (prefLang == "id") "en" else "id"
                        val activeSub = resolved.subtitles.firstOrNull { it.lang.equals(prefLang, ignoreCase = true) }
                            ?: resolved.subtitles.firstOrNull { it.lang.equals(fallbackLang, ignoreCase = true) }
                            ?: resolved.subtitles.firstOrNull()

                        val finalMediaSource = buildMediaSource(resolved.hlsMasterUrl, activeSub)
                        setMediaSource(finalMediaSource)

                        trackSelectionParameters = trackSelectionParameters.buildUpon()
                            .setPreferredTextLanguage(prefLang)
                            .setSelectUndeterminedTextLanguage(true)
                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                            .build()

                        prepare()
                        if (uiState.initialPositionMs > 0) {
                            seekTo(uiState.initialPositionMs)
                        }
                        playWhenReady = true
                    }
            }

            fun applySubtitleTrack(track: SubtitleTrack?) {
                val pos = exoPlayer.currentPosition
                val wasPlaying = exoPlayer.isPlaying
                val newSource = buildMediaSource(resolved.hlsMasterUrl, track)
                exoPlayer.setMediaSource(newSource, pos)
                val selector = exoPlayer.trackSelectionParameters.buildUpon()
                if (track != null) {
                    selector
                        .setPreferredTextLanguage(track.lang)
                        .setSelectUndeterminedTextLanguage(true)
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                } else {
                    selector.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                }
                exoPlayer.trackSelectionParameters = selector.build()
                if (wasPlaying) {
                    exoPlayer.play()
                }
            }

            fun cycleResizeMode() {
                val nextMode = when (resizeMode) {
                    AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                    else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                }
                resizeMode = nextMode
                playerViewRef.value?.let { applyPlayerResizeMode(it, nextMode) }
                showControls = true
                userInteractionCount++
            }

            val initialResizeMode = resizeMode

            LaunchedEffect(exoPlayer) {
                activePlayer = exoPlayer
            }

            LaunchedEffect(exoPlayer) {
                var lastSavedPos = 0L
                while (true) {
                    currentPos = exoPlayer.currentPosition
                    duration = exoPlayer.duration.coerceAtLeast(0L)
                    isPlaying = exoPlayer.isPlaying
                    if (kotlin.math.abs(currentPos - lastSavedPos) >= 5000L && duration > 0) {
                        viewModel.saveProgress(currentPos, duration)
                        lastSavedPos = currentPos
                    }
                    delay(500)
                }
            }

            val lifecycleOwner = context as? LifecycleOwner
            DisposableEffect(exoPlayer, lifecycleOwner) {
                val lifecycleObserver = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_STOP) {
                        runCatching {
                            if (exoPlayer.isPlaying) exoPlayer.pause()
                            val pos = exoPlayer.currentPosition
                            val dur = exoPlayer.duration
                            if (dur > 0L) viewModel.saveProgress(pos, dur)
                        }
                    }
                }
                lifecycleOwner?.lifecycle?.addObserver(lifecycleObserver)

                val playerListener = object : Player.Listener {
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_ENDED) {
                            if (uiState.nextEpisode != null && !uiState.isNextEpisodeDismissed) {
                                viewModel.playNextEpisode()
                            }
                        }
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        viewModel.reportPlaybackError(formatPlaybackError(context, error))
                    }

                    override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
                        playerViewRef.value?.let { applyPlayerResizeMode(it, resizeMode) }
                    }
                }
                exoPlayer.addListener(playerListener)

                onDispose {
                    lifecycleOwner?.lifecycle?.removeObserver(lifecycleObserver)
                    runCatching {
                        exoPlayer.removeListener(playerListener)
                        val finalPos = exoPlayer.currentPosition
                        val finalDur = exoPlayer.duration
                        if (finalDur > 0) {
                            viewModel.saveProgress(finalPos, finalDur)
                        }
                    }
                    activePlayer = null
                    exoPlayer.release()
                }
            }

            val cues by rememberPlayerCues(exoPlayer)

            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        player = exoPlayer
                        useController = false
                        playerViewRef.value = this
                        setBackgroundColor(appearance.backgroundColor)
                        setShutterBackgroundColor(appearance.backgroundColor)
                        subtitleView?.visibility = View.GONE
                        applyPlayerResizeMode(this, initialResizeMode)
                    }
                },
                update = { playerView ->
                    playerView.setBackgroundColor(appearance.backgroundColor)
                    playerView.setShutterBackgroundColor(appearance.backgroundColor)
                    playerView.subtitleView?.visibility = View.GONE
                    applyPlayerResizeMode(playerView, resizeMode)
                },
                modifier = Modifier.fillMaxSize()
            )

            if (uiState.isSubtitleEnabled && !isEditingPositionOnVideo) {
                SubtitleOverlay(
                    cues = cues,
                    appearance = appearance,
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (isTv) {
                TvPlayerControls(
                    title = resolved.title,
                    isVisible = showControls && !uiState.isSubtitlePickerVisible && !isEditingPositionOnVideo,
                    isPlaying = isPlaying,
                    currentPosMs = currentPos,
                    durationMs = duration,
                    isSubtitleEnabled = uiState.isSubtitleEnabled,
                    selectedSubtitleLabel = uiState.selectedSubtitle?.label,
                    resizeMode = resizeMode,
                    onToggleResizeMode = { cycleResizeMode() },
                    playButtonModifier = Modifier.focusRequester(playButtonFocusRequester),
                    onPlayPauseClick = {
                        if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                        showControls = true
                        userInteractionCount++
                    },
                    onSeekBackward = {
                        exoPlayer.seekTo((exoPlayer.currentPosition - 10000L).coerceAtLeast(0L))
                        showControls = true
                        userInteractionCount++
                    },
                    onSeekForward = {
                        safeSeekForward(exoPlayer)
                        showControls = true
                        userInteractionCount++
                    },
                    onSeekTo = { targetMs ->
                        exoPlayer.seekTo(targetMs)
                        showControls = true
                        userInteractionCount++
                    },
                    onScrubbingChanged = { scrubbing -> isScrubbing = scrubbing },
                    onUserInteraction = { userInteractionCount++ },
                    onToggleSubtitle = {
                        val willBeEnabled = !uiState.isSubtitleEnabled
                        viewModel.toggleSubtitle()
                        val trackSelector = exoPlayer.trackSelectionParameters.buildUpon()
                        if (willBeEnabled) {
                            trackSelector
                                .setPreferredTextLanguage(uiState.selectedSubtitle?.lang ?: LocaleHelper.getPreferredLanguage())
                                .setSelectUndeterminedTextLanguage(true)
                                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                        } else {
                            trackSelector.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                        }
                        exoPlayer.trackSelectionParameters = trackSelector.build()
                        showControls = true
                        userInteractionCount++
                    },
                    onOpenSubtitlePicker = {
                        viewModel.openSubtitlePicker()
                        userInteractionCount++
                    }
                )

                TvSubtitlePickerModal(
                    isVisible = uiState.isSubtitlePickerVisible,
                    availableSubtitles = resolved.subtitles,
                    selectedSubtitle = uiState.selectedSubtitle,
                    isSubtitleEnabled = uiState.isSubtitleEnabled,
                    subdlSubtitles = uiState.subdlSubtitles,
                    isSearchingSubdl = uiState.isSearchingSubdl,
                    subdlCandidates = uiState.subdlCandidates,
                    subdlError = uiState.subdlError,
                    subdlActiveQuery = uiState.subdlActiveQuery,
                    isManualSearchOpen = uiState.isManualSearchOpen,
                    manualTitle = uiState.manualTitle,
                    manualYear = uiState.manualYear,
                    manualSeason = uiState.manualSeason,
                    manualEpisode = uiState.manualEpisode,
                    isUsingSessionOverride = uiState.isUsingSessionOverride,
                    isAppearancePanelOpen = uiState.isAppearancePanelOpen,
                    isSeries = contentType.equals("tv", ignoreCase = true) || contentType.equals("series", ignoreCase = true),
                    onSelectTrack = { track ->
                        viewModel.selectSubtitleTrack(track)
                        applySubtitleTrack(track)
                    },
                    onSelectSubdl = { subdl ->
                        viewModel.selectSubdlSubtitle(subdl) { newTrack ->
                            applySubtitleTrack(newTrack)
                        }
                    },
                    onSearchSubdlClick = { viewModel.searchSubdlSubtitles() },
                    onOpenManualSearch = { viewModel.openManualSearch() },
                    onCloseManualSearch = { viewModel.closeManualSearch() },
                    onManualTitleChange = { viewModel.updateManualTitle(it) },
                    onManualYearChange = { viewModel.updateManualYear(it) },
                    onManualSeasonChange = { viewModel.updateManualSeason(it) },
                    onManualEpisodeChange = { viewModel.updateManualEpisode(it) },
                    onSubmitManualSearch = { viewModel.submitManualSearch() },
                    onSelectCandidate = { candidate -> viewModel.selectSubdlCandidate(candidate) },
                    onRestoreOriginalTitle = { viewModel.restoreOriginalTitle() },
                    onOpenAppearancePanel = { viewModel.openAppearancePanel() },
                    onCloseAppearancePanel = { viewModel.closeAppearancePanel() },
                    onOpenPositionEditor = {
                        viewModel.closeSubtitlePicker()
                        exoPlayer.pause()
                        isEditingPositionOnVideo = true
                    },
                    onDismiss = { viewModel.closeSubtitlePicker() }
                )

                if (isEditingPositionOnVideo) {
                    SubtitlePositionEditorContent(
                        cues = cues,
                        onSaved = {
                            isEditingPositionOnVideo = false
                            exoPlayer.play()
                        },
                        onDismiss = {
                            isEditingPositionOnVideo = false
                            exoPlayer.play()
                        }
                    )
                }
            } else {
                MobilePlayerControls(
                    title = resolved.title,
                    isVisible = showControls && !uiState.isSubtitlePickerVisible && !isEditingPositionOnVideo,
                    isLocked = isScreenLocked,
                    isPlaying = isPlaying,
                    currentPosMs = currentPos,
                    durationMs = duration,
                    isSubtitleEnabled = uiState.isSubtitleEnabled,
                    selectedSubtitleLabel = uiState.selectedSubtitle?.label,
                    resizeMode = resizeMode,
                    onToggleVisibility = {
                        showControls = !showControls
                        userInteractionCount++
                    },
                    onToggleLock = {
                        isScreenLocked = !isScreenLocked
                        if (isScreenLocked) showControls = false else showControls = true
                        userInteractionCount++
                    },
                    onToggleOrientation = {
                        isLandscapeMode = !isLandscapeMode
                    },
                    onBackClick = onBack,
                    onToggleResizeMode = { cycleResizeMode() },
                    onPlayPauseClick = {
                        if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                        showControls = true
                        userInteractionCount++
                    },
                    onSeekBackward = {
                        exoPlayer.seekTo((exoPlayer.currentPosition - 10000L).coerceAtLeast(0L))
                        userInteractionCount++
                    },
                    onSeekForward = {
                        safeSeekForward(exoPlayer)
                        userInteractionCount++
                    },
                    onSeekTo = { targetMs ->
                        exoPlayer.seekTo(targetMs)
                        showControls = true
                        userInteractionCount++
                    },
                    onOpenSubtitlePicker = {
                        viewModel.openSubtitlePicker()
                        userInteractionCount++
                    },
                    onScrubbingChanged = { scrubbing -> isScrubbing = scrubbing },
                    onUserInteraction = { userInteractionCount++ }
                )

                MobileSubtitlePickerModal(
                    isVisible = uiState.isSubtitlePickerVisible,
                    availableSubtitles = resolved.subtitles,
                    selectedSubtitle = uiState.selectedSubtitle,
                    isSubtitleEnabled = uiState.isSubtitleEnabled,
                    subdlSubtitles = uiState.subdlSubtitles,
                    isSearchingSubdl = uiState.isSearchingSubdl,
                    subdlCandidates = uiState.subdlCandidates,
                    subdlError = uiState.subdlError,
                    subdlActiveQuery = uiState.subdlActiveQuery,
                    isManualSearchOpen = uiState.isManualSearchOpen,
                    manualTitle = uiState.manualTitle,
                    manualYear = uiState.manualYear,
                    manualSeason = uiState.manualSeason,
                    manualEpisode = uiState.manualEpisode,
                    isUsingSessionOverride = uiState.isUsingSessionOverride,
                    isSeries = contentType.equals("tv", ignoreCase = true) || contentType.equals("series", ignoreCase = true),
                    onToggleSubtitle = {
                        val willBeEnabled = !uiState.isSubtitleEnabled
                        viewModel.toggleSubtitle()
                        val trackSelector = exoPlayer.trackSelectionParameters.buildUpon()
                        if (willBeEnabled) {
                            trackSelector
                                .setPreferredTextLanguage(uiState.selectedSubtitle?.lang ?: LocaleHelper.getPreferredLanguage())
                                .setSelectUndeterminedTextLanguage(true)
                                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                        } else {
                            trackSelector.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                        }
                        exoPlayer.trackSelectionParameters = trackSelector.build()
                    },
                    onSelectTrack = { track ->
                        viewModel.selectSubtitleTrack(track)
                        applySubtitleTrack(track)
                    },
                    onSelectSubdl = { subdl ->
                        viewModel.selectSubdlSubtitle(subdl) { newTrack ->
                            applySubtitleTrack(newTrack)
                        }
                    },
                    onSearchSubdlClick = { viewModel.searchSubdlSubtitles() },
                    onOpenManualSearch = { viewModel.openManualSearch() },
                    onCloseManualSearch = { viewModel.closeManualSearch() },
                    onManualTitleChange = { viewModel.updateManualTitle(it) },
                    onManualYearChange = { viewModel.updateManualYear(it) },
                    onManualSeasonChange = { viewModel.updateManualSeason(it) },
                    onManualEpisodeChange = { viewModel.updateManualEpisode(it) },
                    onSubmitManualSearch = { viewModel.submitManualSearch() },
                    onSelectCandidate = { candidate -> viewModel.selectSubdlCandidate(candidate) },
                    onRestoreOriginalTitle = { viewModel.restoreOriginalTitle() },
                    onOpenPositionEditor = {
                        exoPlayer.pause()
                        isEditingPositionOnVideo = true
                    },
                    onDismiss = { viewModel.closeSubtitlePicker() }
                )

                if (isEditingPositionOnVideo) {
                    MobileSubtitlePositionEditorScreen(
                        onBack = {
                            isEditingPositionOnVideo = false
                            exoPlayer.play()
                        }
                    )
                }
            }

            // Auto-Next Episode Prompt (both TV & Mobile)
            if (uiState.nextEpisode != null && !isScreenLocked) {
                val remainingSec = (remainingMs / 1000).toInt().coerceAtLeast(0)
                TvNextEpisodePrompt(
                    nextEpisode = uiState.nextEpisode!!,
                    remainingSeconds = remainingSec,
                    isVisible = isNextPromptVisible && !uiState.isSubtitlePickerVisible && !isEditingPositionOnVideo,
                    onPlayNext = { viewModel.playNextEpisode() },
                    onDismiss = { viewModel.dismissNextEpisode() },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(
                            end = if (isTv) 36.dp else 20.dp,
                            bottom = if (showControls) 115.dp else 32.dp
                        )
                )
            }
        }

        // Cloudflare Turnstile Interactive WebView Overlay (v5.0.4)
        uiState.turnstilePending?.let { req ->
            TurnstileVerificationDialog(
                siteKey = req.siteKey,
                action = req.action,
                deviceId = req.deviceId,
                originUrl = req.originUrl,
                onToken = { token -> viewModel.submitTurnstileToken(token) },
                onCancel = { viewModel.cancelTurnstile() }
            )
        }
    }
}
