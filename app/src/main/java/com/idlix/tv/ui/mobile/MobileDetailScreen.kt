package com.idlix.tv.ui.mobile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.idlix.tv.R
import com.idlix.tv.data.model.CastMember
import com.idlix.tv.data.model.EpisodeItem
import com.idlix.tv.ui.screens.detail.DetailViewModel
import com.idlix.tv.ui.theme.CinemaBg
import com.idlix.tv.ui.theme.CinemaBorder
import com.idlix.tv.ui.theme.CinemaCrimson
import com.idlix.tv.ui.theme.CinemaGold
import com.idlix.tv.ui.theme.CinemaSurface
import com.idlix.tv.ui.theme.CinemaSurfaceElevated
import com.idlix.tv.ui.theme.CinemaTextMuted
import com.idlix.tv.ui.theme.CinemaTextPrimary
import com.idlix.tv.ui.theme.CinemaTextSecondary

@Composable
fun MobileDetailScreen(
    contentType: String,
    slug: String,
    onBack: () -> Unit,
    onNavigateToPlayer: (contentType: String, contentId: String, title: String, poster: String?, backdrop: String?, slug: String?, season: Int?, episode: Int?) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DetailViewModel = viewModel()
) {
    LaunchedEffect(contentType, slug) {
        viewModel.loadDetail(contentType, slug)
    }

    val uiState by viewModel.uiState.collectAsState()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CinemaBg)
    ) {
        when {
            uiState.isLoading -> MobileLoadingState()
            uiState.error != null -> MobileErrorState(
                message = uiState.error ?: stringResource(R.string.loading_error),
                onRetry = { viewModel.loadDetail(contentType, slug) }
            )
            else -> {
                val title = uiState.movie?.title ?: uiState.series?.title ?: ""
                val overview = uiState.movie?.overview ?: uiState.series?.overview ?: ""
                val backdropUrl = (uiState.movie?.fullBackdropUrl ?: uiState.series?.fullBackdropUrl).orEmpty()
                    .ifBlank { (uiState.movie?.fullPosterUrl ?: uiState.series?.fullPosterUrl).orEmpty() }
                val rating = uiState.movie?.voteAverage ?: uiState.series?.voteAverage ?: ""
                val year = (uiState.movie?.releaseDate ?: uiState.series?.firstAirDate)?.take(4) ?: ""
                val genres = uiState.movie?.genres ?: uiState.series?.genres ?: emptyList()
                val castList = uiState.movie?.cast ?: uiState.series?.cast ?: emptyList()

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding(),
                    contentPadding = PaddingValues(bottom = 28.dp)
                ) {
                    // Backdrop Header
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(280.dp)
                        ) {
                            AsyncImage(
                                model = backdropUrl,
                                contentDescription = title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colorStops = arrayOf(
                                                0.0f to CinemaBg.copy(alpha = 0.55f),
                                                0.45f to Color.Transparent,
                                                1.0f to CinemaBg
                                            )
                                        )
                                    )
                            )
                        }
                    }

                    // Title, Meta, Play CTA & Overview
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = title,
                                color = CinemaTextPrimary,
                                fontSize = 24.sp,
                                lineHeight = 28.sp,
                                fontWeight = FontWeight.Black
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (rating.isNotBlank()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.Star,
                                            contentDescription = null,
                                            tint = CinemaGold,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            text = "$rating / 10",
                                            color = CinemaTextPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                if (year.isNotBlank()) {
                                    Text(text = year, color = CinemaTextSecondary, fontSize = 13.sp)
                                }
                                val runtime = uiState.movie?.runtime ?: uiState.movie?.duration
                                if (runtime != null && runtime > 0) {
                                    Text(text = "${runtime}m", color = CinemaTextSecondary, fontSize = 13.sp)
                                }
                                uiState.movie?.quality?.takeIf { it.isNotBlank() }?.let { q ->
                                    MobileSectionBadge(label = q, accent = true)
                                }
                            }

                            if (genres.isNotEmpty()) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(genres, key = { it.id.ifBlank { it.name } }) { g ->
                                        MobileSectionBadge(label = g.name)
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    if (contentType == "movie") {
                                        uiState.movie?.let { m ->
                                            onNavigateToPlayer(
                                                "movie", m.id, m.title,
                                                m.fullPosterUrl, m.fullBackdropUrl, m.slug, null, null
                                            )
                                        }
                                    } else {
                                        val firstEp = uiState.episodes.firstOrNull()
                                            ?: uiState.series?.defaultSeason?.episodes?.firstOrNull()
                                        if (firstEp != null) {
                                            onNavigateToPlayer(
                                                "episode",
                                                firstEp.id,
                                                "${uiState.series?.title} - ${firstEp.name}",
                                                firstEp.fullStillUrl,
                                                uiState.series?.fullBackdropUrl,
                                                uiState.series?.slug,
                                                uiState.selectedSeason?.seasonNumber ?: 1,
                                                firstEp.episodeNumber
                                            )
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CinemaCrimson,
                                    contentColor = CinemaTextPrimary
                                ),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(vertical = 14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (contentType == "movie") {
                                        stringResource(R.string.play_now)
                                    } else {
                                        stringResource(R.string.play_episode_1)
                                    },
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            if (overview.isNotBlank()) {
                                Text(
                                    text = overview,
                                    color = CinemaTextSecondary,
                                    fontSize = 13.sp,
                                    lineHeight = 20.sp
                                )
                            }
                        }
                    }

                    // Series Season Selector & Episodes
                    if (contentType == "tv_series" && uiState.series != null) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 20.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.select_season_episode),
                                    color = CinemaTextPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                                )

                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(uiState.series?.seasons ?: emptyList(), key = { it.id.ifBlank { it.seasonNumber.toString() } }) { season ->
                                        val isSelected = season.id == uiState.selectedSeason?.id ||
                                            season.seasonNumber == uiState.selectedSeason?.seasonNumber
                                        FilterChip(
                                            selected = isSelected,
                                            onClick = { viewModel.selectSeason(slug, season) },
                                            label = {
                                                Text(
                                                    text = season.name.ifBlank { stringResource(R.string.season, season.seasonNumber) },
                                                    fontSize = 12.sp,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                                )
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                containerColor = CinemaSurface,
                                                labelColor = CinemaTextSecondary,
                                                selectedContainerColor = CinemaCrimson,
                                                selectedLabelColor = CinemaTextPrimary
                                            ),
                                            border = FilterChipDefaults.filterChipBorder(
                                                enabled = true,
                                                selected = isSelected,
                                                borderColor = CinemaBorder,
                                                selectedBorderColor = CinemaCrimson
                                            )
                                        )
                                    }
                                }
                            }
                        }

                        items(uiState.episodes, key = { it.id }) { ep ->
                            MobileEpisodeRow(
                                episode = ep,
                                onClick = {
                                    onNavigateToPlayer(
                                        "episode",
                                        ep.id,
                                        "${uiState.series?.title} - ${ep.name}",
                                        ep.fullStillUrl,
                                        uiState.series?.fullBackdropUrl,
                                        uiState.series?.slug,
                                        uiState.selectedSeason?.seasonNumber ?: 1,
                                        ep.episodeNumber
                                    )
                                },
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            )
                        }
                    }

                    // Cast Row
                    if (castList.isNotEmpty()) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 20.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.cast),
                                    color = CinemaTextPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(castList.take(12), key = { it.id.ifBlank { it.name } }) { cast ->
                                        MobileCastItem(cast = cast)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Floating Back Button
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(12.dp)
                .size(42.dp)
                .clip(CircleShape)
                .background(Color(0x990B0B0F))
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.back),
                tint = CinemaTextPrimary
            )
        }
    }
}

@Composable
private fun MobileEpisodeRow(
    episode: EpisodeItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CinemaSurface)
            .border(0.75.dp, CinemaBorder, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(126.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(8.dp))
                .background(CinemaSurfaceElevated)
        ) {
            AsyncImage(
                model = episode.fullStillUrl,
                contentDescription = episode.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color(0xBB0B0B0F)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    tint = CinemaTextPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(CinemaCrimson)
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            ) {
                Text(
                    text = stringResource(R.string.episode_badge, episode.episodeNumber),
                    color = CinemaTextPrimary,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "${episode.episodeNumber}. ${episode.name}",
                color = CinemaTextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!episode.overview.isNullOrBlank()) {
                Text(
                    text = episode.overview,
                    color = CinemaTextSecondary,
                    fontSize = 11.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun MobileCastItem(cast: CastMember) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(82.dp)
    ) {
        AsyncImage(
            model = cast.fullProfileUrl,
            contentDescription = cast.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(CinemaSurface)
                .border(1.dp, CinemaBorder, CircleShape)
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = cast.name,
            color = CinemaTextPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        if (!cast.character.isNullOrBlank()) {
            Text(
                text = cast.character,
                color = CinemaTextMuted,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}
