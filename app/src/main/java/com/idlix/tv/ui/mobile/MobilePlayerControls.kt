package com.idlix.tv.ui.mobile

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.ClosedCaptionDisabled
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.ui.AspectRatioFrameLayout
import com.idlix.tv.R
import com.idlix.tv.data.model.SubdlSubtitle
import com.idlix.tv.data.model.SubtitleTrack
import com.idlix.tv.ui.theme.CinemaBg
import com.idlix.tv.ui.theme.CinemaBorder
import com.idlix.tv.ui.theme.CinemaCrimson
import com.idlix.tv.ui.theme.CinemaSurface
import com.idlix.tv.ui.theme.CinemaTextMuted
import com.idlix.tv.ui.theme.CinemaTextPrimary
import com.idlix.tv.ui.theme.CinemaTextSecondary
import kotlinx.coroutines.delay

@Composable
fun MobilePlayerControls(
    title: String,
    isVisible: Boolean,
    isLocked: Boolean,
    isPlaying: Boolean,
    currentPosMs: Long,
    durationMs: Long,
    isSubtitleEnabled: Boolean,
    selectedSubtitleLabel: String?,
    resizeMode: Int,
    onToggleVisibility: () -> Unit,
    onToggleLock: () -> Unit,
    onToggleOrientation: () -> Unit,
    onBackClick: () -> Unit,
    onToggleResizeMode: () -> Unit,
    onPlayPauseClick: () -> Unit,
    onSeekBackward: () -> Unit,
    onSeekForward: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onOpenSubtitlePicker: () -> Unit,
    onScrubbingChanged: (Boolean) -> Unit,
    onUserInteraction: () -> Unit,
    modifier: Modifier = Modifier
) {
    var doubleTapIndicator by remember { mutableStateOf<String?>(null) }
    var isDraggingSlider by remember { mutableStateOf(false) }
    var sliderFraction by remember { mutableFloatStateOf(0f) }
    var showUnlockPill by remember { mutableStateOf(false) }

    LaunchedEffect(currentPosMs, durationMs, isDraggingSlider) {
        if (!isDraggingSlider) {
            sliderFraction = if (durationMs > 0L) {
                (currentPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
            } else 0f
        }
    }

    LaunchedEffect(doubleTapIndicator) {
        if (doubleTapIndicator != null) {
            delay(650)
            doubleTapIndicator = null
        }
    }

    LaunchedEffect(showUnlockPill, isLocked) {
        if (isLocked && showUnlockPill) {
            delay(3000)
            showUnlockPill = false
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(isLocked) {
                detectTapGestures(
                    onTap = {
                        if (isLocked) {
                            showUnlockPill = !showUnlockPill
                        } else {
                            onToggleVisibility()
                        }
                    },
                    onDoubleTap = { offset ->
                        if (!isLocked) {
                            if (offset.x < size.width / 2f) {
                                onSeekBackward()
                                doubleTapIndicator = "-10s"
                            } else {
                                onSeekForward()
                                doubleTapIndicator = "+10s"
                            }
                            onUserInteraction()
                        }
                    }
                )
            }
    ) {
        // Double-tap seek feedback indicator
        AnimatedVisibility(
            visible = doubleTapIndicator != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(
                    if (doubleTapIndicator == "-10s") Alignment.CenterStart else Alignment.CenterEnd
                )
                .padding(horizontal = 48.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color(0xBB0B0B0F))
                    .border(1.5.dp, CinemaCrimson, CircleShape)
                    .padding(horizontal = 18.dp, vertical = 12.dp)
            ) {
                Text(
                    text = doubleTapIndicator.orEmpty(),
                    color = CinemaTextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Black
                )
            }
        }

        // Locked overlay pill
        if (isLocked) {
            AnimatedVisibility(
                visible = showUnlockPill,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 32.dp)
            ) {
                Button(
                    onClick = {
                        showUnlockPill = false
                        onToggleLock()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CinemaSurface.copy(alpha = 0.92f),
                        contentColor = CinemaTextPrimary
                    ),
                    border = BorderStroke(1.dp, CinemaCrimson),
                    shape = RoundedCornerShape(24.dp),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.LockOpen,
                        contentDescription = stringResource(R.string.unlock_screen),
                        tint = CinemaCrimson,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.unlock_screen),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            return@Box
        }

        // Normal Touch Controls Overlay
        AnimatedVisibility(
            visible = isVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xCC000000),
                                Color(0x33000000),
                                Color(0xDD000000)
                            )
                        )
                    )
            ) {
                // Top Bar: Back, Title, Lock, Rotate
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                            tint = CinemaTextPrimary
                        )
                    }

                    Text(
                        text = title,
                        color = CinemaTextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp)
                    )

                    IconButton(
                        onClick = {
                            onToggleLock()
                            showUnlockPill = true
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = stringResource(R.string.lock_screen),
                            tint = CinemaTextPrimary
                        )
                    }

                    IconButton(
                        onClick = {
                            onToggleOrientation()
                            onUserInteraction()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.ScreenRotation,
                            contentDescription = stringResource(R.string.rotate_screen),
                            tint = CinemaTextPrimary
                        )
                    }
                }

                // Center Play/Pause + Rewind/Forward 10s
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(36.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            onSeekBackward()
                            onUserInteraction()
                        },
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(Color(0x8816161D))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Replay10,
                            contentDescription = stringResource(R.string.rewind_10s),
                            tint = CinemaTextPrimary,
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            onPlayPauseClick()
                            onUserInteraction()
                        },
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(CinemaCrimson)
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = CinemaTextPrimary,
                            modifier = Modifier.size(38.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            onSeekForward()
                            onUserInteraction()
                        },
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(Color(0x8816161D))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Forward10,
                            contentDescription = stringResource(R.string.forward_10s),
                            tint = CinemaTextPrimary,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }

                // Bottom Bar: Draggable Seekbar + Time + Aspect Ratio + Subtitles
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                ) {
                    val displayPosMs = if (isDraggingSlider) {
                        (sliderFraction * durationMs).toLong()
                    } else {
                        currentPosMs
                    }

                    Slider(
                        value = sliderFraction,
                        onValueChange = { fraction ->
                            isDraggingSlider = true
                            sliderFraction = fraction
                            onScrubbingChanged(true)
                            onUserInteraction()
                        },
                        onValueChangeFinished = {
                            val targetMs = (sliderFraction * durationMs).toLong().coerceIn(0L, durationMs)
                            onSeekTo(targetMs)
                            isDraggingSlider = false
                            onScrubbingChanged(false)
                            onUserInteraction()
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = CinemaCrimson,
                            activeTrackColor = CinemaCrimson,
                            inactiveTrackColor = Color(0x55FFFFFF)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${formatMobileTime(displayPosMs)} / ${formatMobileTime(durationMs)}",
                            color = CinemaTextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val resizeLabel = when (resizeMode) {
                                AspectRatioFrameLayout.RESIZE_MODE_FIT -> stringResource(R.string.aspect_fit)
                                AspectRatioFrameLayout.RESIZE_MODE_FILL -> stringResource(R.string.aspect_stretch)
                                else -> stringResource(R.string.aspect_zoom)
                            }

                            Button(
                                onClick = {
                                    onToggleResizeMode()
                                    onUserInteraction()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CinemaSurface.copy(alpha = 0.88f),
                                    contentColor = CinemaTextPrimary
                                ),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Icon(Icons.Default.AspectRatio, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = resizeLabel, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }

                            Button(
                                onClick = {
                                    onOpenSubtitlePicker()
                                    onUserInteraction()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isSubtitleEnabled) CinemaCrimson else CinemaSurface.copy(alpha = 0.88f),
                                    contentColor = CinemaTextPrimary
                                ),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Icon(
                                    imageVector = if (isSubtitleEnabled) Icons.Default.ClosedCaption else Icons.Default.ClosedCaptionDisabled,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                val label = if (!isSubtitleEnabled) {
                                    stringResource(R.string.subtitle_off)
                                } else {
                                    selectedSubtitleLabel?.take(12) ?: stringResource(R.string.subtitles)
                                }
                                Text(text = label, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MobileSubtitlePickerModal(
    isVisible: Boolean,
    availableSubtitles: List<SubtitleTrack>,
    selectedSubtitle: SubtitleTrack?,
    isSubtitleEnabled: Boolean,
    subdlSubtitles: List<SubdlSubtitle>,
    isSearchingSubdl: Boolean,
    onSelectTrack: (SubtitleTrack?) -> Unit,
    onSelectSubdl: (SubdlSubtitle) -> Unit,
    onSearchSubdlClick: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!isVisible) return

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xB3000000))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.CenterEnd
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .width(340.dp)
                .background(CinemaSurface)
                .clickable(enabled = false) {}
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.ClosedCaption, contentDescription = null, tint = CinemaCrimson, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.audio_and_subtitles),
                        color = CinemaTextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.dismiss), tint = CinemaTextSecondary)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    MobileSubtitleRow(
                        title = stringResource(R.string.subtitles_off),
                        subtitle = null,
                        badge = null,
                        isSelected = !isSubtitleEnabled || selectedSubtitle == null,
                        onClick = { onSelectTrack(null) }
                    )
                }

                if (availableSubtitles.isNotEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.default_subtitle),
                            color = CinemaTextMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                    items(availableSubtitles) { track ->
                        MobileSubtitleRow(
                            title = track.label.ifBlank { track.lang.uppercase() },
                            subtitle = null,
                            badge = track.lang.uppercase(),
                            isSelected = isSubtitleEnabled && selectedSubtitle?.path == track.path,
                            onClick = { onSelectTrack(track) }
                        )
                    }
                }

                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.subdl_subtitles_header),
                            color = CinemaTextMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (isSearchingSubdl) {
                            CircularProgressIndicator(
                                color = CinemaCrimson,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            TextButton(onClick = onSearchSubdlClick, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)) {
                                Icon(Icons.Default.Refresh, contentDescription = null, tint = CinemaCrimson, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.search_subdl), color = CinemaCrimson, fontSize = 11.sp)
                            }
                        }
                    }
                }

                if (subdlSubtitles.isEmpty()) {
                    item {
                        Text(
                            text = if (isSearchingSubdl) stringResource(R.string.searching_subdl) else stringResource(R.string.no_subdl_found),
                            color = CinemaTextSecondary,
                            fontSize = 12.sp
                        )
                    }
                } else {
                    items(subdlSubtitles) { sub ->
                        val isIndo = sub.language.equals("ID", ignoreCase = true) || sub.lang.equals("indonesian", ignoreCase = true)
                        MobileSubtitleRow(
                            title = sub.releaseName ?: sub.name ?: "SubDL",
                            subtitle = sub.author?.let { "by $it" },
                            badge = if (isIndo) "ID" else (sub.language ?: "EN"),
                            isSelected = false,
                            onClick = { onSelectSubdl(sub) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MobileSubtitleRow(
    title: String,
    subtitle: String?,
    badge: String?,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (isSelected) CinemaCrimson.copy(alpha = 0.22f) else CinemaBg)
            .border(1.dp, if (isSelected) CinemaCrimson else CinemaBorder, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            if (badge != null) {
                MobileSectionBadge(label = badge, accent = badge == "ID")
                Spacer(modifier = Modifier.width(8.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = CinemaTextPrimary,
                    fontSize = 12.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = CinemaTextMuted,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (isSelected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = CinemaCrimson,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

private fun formatMobileTime(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format("%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%02d:%02d", minutes, seconds)
    }
}
