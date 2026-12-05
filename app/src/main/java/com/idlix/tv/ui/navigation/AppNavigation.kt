package com.idlix.tv.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.idlix.tv.R
import com.idlix.tv.ui.components.NavItem
import com.idlix.tv.ui.components.TvNavDrawer
import com.idlix.tv.ui.mobile.MobileAccountScreen
import com.idlix.tv.ui.mobile.MobileDetailScreen
import com.idlix.tv.ui.mobile.MobileHomeScreen
import com.idlix.tv.ui.mobile.MobileMoviesScreen
import com.idlix.tv.ui.mobile.MobileSearchScreen
import com.idlix.tv.ui.mobile.MobileSeriesScreen
import com.idlix.tv.ui.screens.account.TvAccountScreen
import com.idlix.tv.ui.screens.detail.DetailScreen
import com.idlix.tv.ui.screens.history.ContinueWatchingScreen
import com.idlix.tv.ui.screens.home.HomeScreen
import com.idlix.tv.ui.screens.movies.MoviesScreen
import com.idlix.tv.ui.screens.player.PlayerScreen
import com.idlix.tv.ui.screens.search.SearchScreen
import com.idlix.tv.ui.screens.series.SeriesScreen
import com.idlix.tv.ui.screens.settings.SettingsScreen
import com.idlix.tv.ui.theme.CinemaBg
import com.idlix.tv.ui.theme.CinemaCrimson
import com.idlix.tv.ui.theme.CinemaCrimsonSoft
import com.idlix.tv.ui.theme.CinemaSurface
import com.idlix.tv.ui.theme.CinemaTextMuted
import com.idlix.tv.ui.theme.CinemaTextPrimary
import com.idlix.tv.ui.util.LocalIsTv
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

private data class MobileBottomTab(
    val route: String,
    val labelRes: Int,
    val icon: ImageVector
)

private val MOBILE_TABS = listOf(
    MobileBottomTab(Screen.Home.route, R.string.home, Icons.Default.Home),
    MobileBottomTab(Screen.Movies.route, R.string.movies, Icons.Default.Movie),
    MobileBottomTab(Screen.Series.route, R.string.series, Icons.Default.Tv),
    MobileBottomTab(Screen.Search.route, R.string.search, Icons.Default.Search),
    MobileBottomTab(Screen.Account.route, R.string.account, Icons.Default.Person)
)

@Composable
fun AppNavigation(
    modifier: Modifier = Modifier
) {
    val isTv = LocalIsTv.current
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: Screen.Home.route
    val isFullScreenRoute = currentRoute.startsWith("player") || currentRoute.startsWith("detail")

    if (isTv) {
        val selectedNavItem = when {
            currentRoute.startsWith("search") -> NavItem.SEARCH
            currentRoute.startsWith("continue_watching") -> NavItem.CONTINUE_WATCHING
            currentRoute.startsWith("movies") -> NavItem.MOVIES
            currentRoute.startsWith("series") -> NavItem.SERIES
            currentRoute.startsWith("account") -> NavItem.ACCOUNT
            else -> NavItem.HOME
        }

        TvNavDrawer(
            selectedItem = selectedNavItem,
            showDrawer = !isFullScreenRoute,
            onItemSelected = { item ->
                val targetRoute = when (item) {
                    NavItem.HOME -> Screen.Home.route
                    NavItem.SEARCH -> Screen.Search.route
                    NavItem.CONTINUE_WATCHING -> Screen.ContinueWatching.route
                    NavItem.MOVIES -> Screen.Movies.route
                    NavItem.SERIES -> Screen.Series.route
                    NavItem.ACCOUNT -> Screen.Account.route
                }
                navController.navigate(targetRoute) {
                    popUpTo(Screen.Home.route) {
                        inclusive = (targetRoute == Screen.Home.route)
                        saveState = (targetRoute != Screen.Home.route)
                    }
                    launchSingleTop = true
                    restoreState = (targetRoute != Screen.Home.route)
                }
            },
            onOpenSettings = {
                navController.navigate(Screen.Settings.route) {
                    launchSingleTop = true
                }
            },
            modifier = modifier
        ) {
            NavHost(
                navController = navController,
                startDestination = Screen.Home.route
            ) {
                setupNavRoutes(navController = navController, isTv = true)
            }
        }
    } else {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            containerColor = CinemaBg,
            bottomBar = {
                if (!isFullScreenRoute) {
                    NavigationBar(
                        containerColor = CinemaSurface,
                        tonalElevation = 0.dp
                    ) {
                        MOBILE_TABS.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(Screen.Home.route) {
                                            inclusive = (tab.route == Screen.Home.route)
                                            saveState = (tab.route != Screen.Home.route)
                                        }
                                        launchSingleTop = true
                                        restoreState = (tab.route != Screen.Home.route)
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        fontSize = 10.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = CinemaCrimson,
                                    selectedTextColor = CinemaTextPrimary,
                                    indicatorColor = CinemaCrimsonSoft,
                                    unselectedIconColor = CinemaTextMuted,
                                    unselectedTextColor = CinemaTextMuted
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = if (isFullScreenRoute) 0.dp else innerPadding.calculateBottomPadding())
            ) {
                NavHost(
                    navController = navController,
                    startDestination = Screen.Home.route
                ) {
                    setupNavRoutes(navController = navController, isTv = false)
                }
            }
        }
    }
}

private fun NavGraphBuilder.setupNavRoutes(
    navController: NavHostController,
    isTv: Boolean
) {
    composable(Screen.Home.route) {
        if (isTv) {
            HomeScreen(
                onNavigateToDetail = { type, slug ->
                    navController.navigate(Screen.Detail.createRoute(type, slug))
                },
                onNavigateToPlayer = { type, id, title, poster, backdrop, slug ->
                    navController.navigate(Screen.Player.createRoute(type, id, title, poster, backdrop, slug))
                }
            )
        } else {
            MobileHomeScreen(
                onNavigateToDetail = { type, slug ->
                    navController.navigate(Screen.Detail.createRoute(type, slug))
                },
                onNavigateToPlayer = { type, id, title, poster, backdrop, slug ->
                    navController.navigate(Screen.Player.createRoute(type, id, title, poster, backdrop, slug))
                }
            )
        }
    }

    composable(Screen.ContinueWatching.route) {
        ContinueWatchingScreen(
            onNavigateToPlayer = { type, id, title, poster, backdrop, slug, season, episode ->
                navController.navigate(Screen.Player.createRoute(type, id, title, poster, backdrop, slug, season, episode))
            },
            onNavigateToHome = {
                navController.navigate(Screen.Home.route) {
                    popUpTo(Screen.Home.route) { inclusive = true }
                }
            }
        )
    }

    composable(Screen.Movies.route) {
        if (isTv) {
            MoviesScreen(
                onNavigateToDetail = { type, slug ->
                    navController.navigate(Screen.Detail.createRoute(type, slug))
                },
                onNavigateToPlayer = { type, id, title, poster, backdrop, slug ->
                    navController.navigate(Screen.Player.createRoute(type, id, title, poster, backdrop, slug))
                }
            )
        } else {
            MobileMoviesScreen(
                onNavigateToDetail = { type, slug ->
                    navController.navigate(Screen.Detail.createRoute(type, slug))
                }
            )
        }
    }

    composable(Screen.Series.route) {
        if (isTv) {
            SeriesScreen(
                onNavigateToDetail = { type, slug ->
                    navController.navigate(Screen.Detail.createRoute(type, slug))
                },
                onNavigateToPlayer = { type, id, title, poster, backdrop, slug ->
                    navController.navigate(Screen.Player.createRoute(type, id, title, poster, backdrop, slug))
                }
            )
        } else {
            MobileSeriesScreen(
                onNavigateToDetail = { type, slug ->
                    navController.navigate(Screen.Detail.createRoute(type, slug))
                }
            )
        }
    }

    composable(Screen.Search.route) {
        if (isTv) {
            SearchScreen(
                onNavigateToDetail = { type, slug ->
                    navController.navigate(Screen.Detail.createRoute(type, slug))
                }
            )
        } else {
            MobileSearchScreen(
                onNavigateToDetail = { type, slug ->
                    navController.navigate(Screen.Detail.createRoute(type, slug))
                }
            )
        }
    }

    composable(Screen.Account.route) {
        if (isTv) {
            TvAccountScreen()
        } else {
            MobileAccountScreen(
                onNavigateToPlayer = { type, id, title, poster, backdrop, slug, season, episode ->
                    navController.navigate(Screen.Player.createRoute(type, id, title, poster, backdrop, slug, season, episode))
                }
            )
        }
    }

    composable(Screen.Settings.route) {
        SettingsScreen()
    }

    composable(
        route = Screen.Detail.route,
        arguments = listOf(
            navArgument("contentType") { type = NavType.StringType },
            navArgument("slug") { type = NavType.StringType }
        )
    ) { backStackEntry ->
        val contentType = backStackEntry.arguments?.getString("contentType") ?: "movie"
        val slug = backStackEntry.arguments?.getString("slug") ?: ""

        if (isTv) {
            DetailScreen(
                contentType = contentType,
                slug = slug,
                onNavigateToPlayer = { type, id, title, poster, backdrop, slugParam, season, episode ->
                    navController.navigate(Screen.Player.createRoute(type, id, title, poster, backdrop, slugParam, season, episode))
                }
            )
        } else {
            MobileDetailScreen(
                contentType = contentType,
                slug = slug,
                onBack = { navController.popBackStack() },
                onNavigateToPlayer = { type, id, title, poster, backdrop, slugParam, season, episode ->
                    navController.navigate(Screen.Player.createRoute(type, id, title, poster, backdrop, slugParam, season, episode))
                }
            )
        }
    }

    composable(
        route = Screen.Player.route,
        arguments = listOf(
            navArgument("contentType") { type = NavType.StringType },
            navArgument("contentId") { type = NavType.StringType },
            navArgument("title") { type = NavType.StringType },
            navArgument("poster") {
                type = NavType.StringType
                nullable = true
                defaultValue = ""
            },
            navArgument("backdrop") {
                type = NavType.StringType
                nullable = true
                defaultValue = ""
            },
            navArgument("slug") {
                type = NavType.StringType
                nullable = true
                defaultValue = ""
            },
            navArgument("season") {
                type = NavType.StringType
                nullable = true
                defaultValue = ""
            },
            navArgument("episode") {
                type = NavType.StringType
                nullable = true
                defaultValue = ""
            }
        )
    ) { backStackEntry ->
        val contentType = backStackEntry.arguments?.getString("contentType") ?: "movie"
        val contentId = backStackEntry.arguments?.getString("contentId") ?: ""
        val rawTitle = backStackEntry.arguments?.getString("title") ?: ""
        val title = runCatching {
            URLDecoder.decode(rawTitle, StandardCharsets.UTF_8.toString())
        }.getOrDefault(rawTitle)

        val rawPoster = backStackEntry.arguments?.getString("poster") ?: ""
        val poster = runCatching {
            URLDecoder.decode(rawPoster, StandardCharsets.UTF_8.toString())
        }.getOrDefault(rawPoster).takeIf { it.isNotBlank() }

        val rawBackdrop = backStackEntry.arguments?.getString("backdrop") ?: ""
        val backdrop = runCatching {
            URLDecoder.decode(rawBackdrop, StandardCharsets.UTF_8.toString())
        }.getOrDefault(rawBackdrop).takeIf { it.isNotBlank() }

        val rawSlug = backStackEntry.arguments?.getString("slug") ?: ""
        val slug = runCatching {
            URLDecoder.decode(rawSlug, StandardCharsets.UTF_8.toString())
        }.getOrDefault(rawSlug).takeIf { it.isNotBlank() }

        val season = backStackEntry.arguments?.getString("season")?.toIntOrNull()
        val episode = backStackEntry.arguments?.getString("episode")?.toIntOrNull()

        PlayerScreen(
            contentType = contentType,
            contentId = contentId,
            title = title,
            posterUrl = poster,
            backdropUrl = backdrop,
            slug = slug,
            seasonNumber = season,
            episodeNumber = episode,
            onBack = { navController.popBackStack() }
        )
    }
}
