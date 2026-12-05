package com.idlix.tv.ui.mobile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.idlix.tv.R
import com.idlix.tv.data.model.MovieItem
import com.idlix.tv.ui.screens.movies.MoviesViewModel
import com.idlix.tv.ui.screens.series.SeriesViewModel
import com.idlix.tv.ui.theme.CinemaBg
import com.idlix.tv.ui.theme.CinemaBorder
import com.idlix.tv.ui.theme.CinemaCrimson
import com.idlix.tv.ui.theme.CinemaSurface
import com.idlix.tv.ui.theme.CinemaTextPrimary
import com.idlix.tv.ui.theme.CinemaTextSecondary

@Composable
fun MobileMoviesScreen(
    onNavigateToDetail: (contentType: String, slug: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MoviesViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var selectedCategory by remember { mutableIntStateOf(0) }

    val categories = listOf(
        stringResource(R.string.popular_movies) to uiState.popularMovies,
        stringResource(R.string.latest_movies) to uiState.latestMovies,
        "Action" to uiState.actionMovies,
        "Comedy" to uiState.comedyMovies,
        "Horror" to uiState.horrorMovies,
        "Sci-Fi" to uiState.sciFiMovies
    )

    MobileCatalogLayout(
        title = stringResource(R.string.movies),
        isLoading = uiState.isLoading,
        error = uiState.error,
        categories = categories,
        selectedCategory = selectedCategory,
        onSelectCategory = { selectedCategory = it },
        onRetry = { viewModel.loadMoviesData() },
        onItemClick = { onNavigateToDetail(it.contentType, it.slug) },
        modifier = modifier
    )
}

@Composable
fun MobileSeriesScreen(
    onNavigateToDetail: (contentType: String, slug: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SeriesViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var selectedCategory by remember { mutableIntStateOf(0) }

    val categories = listOf(
        stringResource(R.string.popular_series) to uiState.popularSeries,
        stringResource(R.string.on_the_air_series) to uiState.latestSeries,
        "Drama" to uiState.dramaSeries,
        "Action" to uiState.actionSeries,
        "Comedy" to uiState.comedySeries
    )

    MobileCatalogLayout(
        title = stringResource(R.string.series),
        isLoading = uiState.isLoading,
        error = uiState.error,
        categories = categories,
        selectedCategory = selectedCategory,
        onSelectCategory = { selectedCategory = it },
        onRetry = { viewModel.loadSeriesData() },
        onItemClick = { onNavigateToDetail(it.contentType, it.slug) },
        modifier = modifier
    )
}

@Composable
private fun MobileCatalogLayout(
    title: String,
    isLoading: Boolean,
    error: String?,
    categories: List<Pair<String, List<MovieItem>>>,
    selectedCategory: Int,
    onSelectCategory: (Int) -> Unit,
    onRetry: () -> Unit,
    onItemClick: (MovieItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CinemaBg)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                color = CinemaTextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Black
            )
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(bottom = 12.dp)
        ) {
            itemsIndexed(categories) { index, (label, _) ->
                val isSelected = index == selectedCategory
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectCategory(index) },
                    label = {
                        Text(
                            text = label,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    shape = RoundedCornerShape(20.dp),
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

        when {
            isLoading -> MobileLoadingState()
            error != null -> MobileErrorState(
                message = error,
                onRetry = onRetry
            )
            else -> {
                val activeItems = categories.getOrNull(selectedCategory)?.second.orEmpty()
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(activeItems, key = { "${it.contentType}_${it.id}_${it.slug}" }) { item ->
                        MobilePosterCard(
                            movie = item,
                            cardWidth = null,
                            onClick = { onItemClick(item) }
                        )
                    }
                }
            }
        }
    }
}
