package com.idlix.tv.ui.mobile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.idlix.tv.R
import com.idlix.tv.data.model.MovieItem
import com.idlix.tv.ui.screens.home.HomeViewModel
import com.idlix.tv.ui.theme.CinemaBg
import com.idlix.tv.ui.theme.CinemaTextPrimary

@Composable
fun MobileHomeScreen(
    onNavigateToDetail: (contentType: String, slug: String) -> Unit,
    onNavigateToPlayer: (contentType: String, contentId: String, title: String, poster: String?, backdrop: String?, slug: String?) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.refreshContinueWatching()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CinemaBg)
    ) {
        when {
            uiState.isLoading -> MobileLoadingState()
            uiState.error != null -> MobileErrorState(
                message = uiState.error ?: stringResource(R.string.loading_error),
                onRetry = { viewModel.loadHomeData() }
            )
            else -> {
                val seriesAsMovies = remember(uiState.popularSeries) {
                    uiState.popularSeries.map { s ->
                        MovieItem(
                            id = s.id,
                            title = s.title,
                            slug = s.slug,
                            posterPath = s.posterPath,
                            backdropPath = s.backdropPath,
                            voteAverage = s.voteAverage,
                            releaseDate = s.firstAirDate,
                            contentType = "tv_series"
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    item {
                        MobileHeroBanner(
                            movie = uiState.heroMovie,
                            onPlayClick = {
                                uiState.heroMovie?.let { hero ->
                                    if (hero.contentType == "tv_series") {
                                        onNavigateToDetail(hero.contentType, hero.slug)
                                    } else {
                                        onNavigateToPlayer(
                                            hero.contentType,
                                            hero.id,
                                            hero.title,
                                            hero.fullPosterUrl,
                                            hero.fullBackdropUrl,
                                            hero.slug
                                        )
                                    }
                                }
                            },
                            onDetailClick = {
                                uiState.heroMovie?.let { hero ->
                                    onNavigateToDetail(hero.contentType, hero.slug)
                                }
                            }
                        )
                    }

                    if (uiState.continueWatching.isNotEmpty()) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.continue_watching),
                                    color = CinemaTextPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(uiState.continueWatching, key = { it.contentId }) { item ->
                                        MobileContinueWatchingCard(
                                            item = item,
                                            onClick = {
                                                onNavigateToPlayer(
                                                    item.contentType,
                                                    item.contentId,
                                                    item.title,
                                                    item.posterUrl,
                                                    item.backdropUrl,
                                                    item.slug
                                                )
                                            },
                                            onRemove = { viewModel.removeFromHistory(item.contentId) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        MobileSwimlane(
                            title = stringResource(R.string.trending_now),
                            items = uiState.trending,
                            onItemClick = { onNavigateToDetail(it.contentType, it.slug) }
                        )
                    }

                    item {
                        MobileSwimlane(
                            title = stringResource(R.string.popular_movies),
                            items = uiState.popularMovies,
                            onItemClick = { onNavigateToDetail(it.contentType, it.slug) }
                        )
                    }

                    item {
                        MobileSwimlane(
                            title = stringResource(R.string.popular_series),
                            items = seriesAsMovies,
                            onItemClick = { onNavigateToDetail(it.contentType, it.slug) }
                        )
                    }

                    if (uiState.actionMovies.isNotEmpty()) {
                        item {
                            MobileSwimlane(
                                title = stringResource(R.string.movies_action),
                                items = uiState.actionMovies,
                                onItemClick = { onNavigateToDetail(it.contentType, it.slug) }
                            )
                        }
                    }
                }
            }
        }

        // Top floating brand bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CinePixelWordmark()

            IconButton(
                onClick = { viewModel.loadHomeData() },
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color(0x880B0B0F))
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Refresh",
                    tint = CinemaTextPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
