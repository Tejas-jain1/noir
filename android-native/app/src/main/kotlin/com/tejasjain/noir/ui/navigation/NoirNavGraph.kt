package com.tejasjain.noir.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.tejasjain.noir.core.designsystem.LocalNoirColors
import com.tejasjain.noir.core.designsystem.NoirCircleButton
import com.tejasjain.noir.domain.model.Song
import com.tejasjain.noir.domain.repository.LibraryRepository
import com.tejasjain.noir.ui.ai.GenerateAiPlaylistDialog
import com.tejasjain.noir.ui.ai.InterestPickerDialog
import com.tejasjain.noir.ui.detail.AlbumDetailScreen
import com.tejasjain.noir.ui.detail.ArtistDetailScreen
import com.tejasjain.noir.ui.equalizer.AudioLabScreen
import com.tejasjain.noir.ui.explore.ExploreScreen
import com.tejasjain.noir.ui.home.HomeScreen
import com.tejasjain.noir.ui.library.AddToPlaylistDialog
import com.tejasjain.noir.ui.library.LibraryScreen
import com.tejasjain.noir.ui.lyrics.LyricsScreen
import com.tejasjain.noir.ui.musicflow.MusicFlowScreen
import com.tejasjain.noir.ui.player.NowPlayingScreen
import com.tejasjain.noir.ui.player.PlayerViewModel
import com.tejasjain.noir.ui.player.SongDnaSheet
import com.tejasjain.noir.ui.playlist.PlaylistScreen
import com.tejasjain.noir.ui.playlist.PlaylistViewModel
import com.tejasjain.noir.ui.queue.QueueScreen
import com.tejasjain.noir.ui.recognition.EchoFindSheet
import com.tejasjain.noir.ui.search.SearchScreen
import com.tejasjain.noir.ui.settings.SettingsScreen
import com.tejasjain.noir.ui.splash.SplashScreen
import com.tejasjain.noir.ui.update.AppUpdateViewModel
import com.tejasjain.noir.ui.update.NoirUpdateDialog
import com.tejasjain.noir.ui.wrapped.StatsScreen
import com.tejasjain.noir.ui.wrapped.WrappedScreen
import kotlinx.coroutines.launch

private data class TopLevelDestination(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val showBadgeDot: Boolean = false
)

private val TOP_DESTINATIONS = listOf(
    TopLevelDestination(NoirRoutes.HOME, "Home", Icons.Rounded.Home),
    TopLevelDestination(NoirRoutes.SEARCH, "Search", Icons.Rounded.Search),
    TopLevelDestination(NoirRoutes.EXPLORE, "Explore", Icons.Rounded.Explore),
    TopLevelDestination(NoirRoutes.LIBRARY, "Library", Icons.Rounded.LibraryMusic),
    TopLevelDestination(NoirRoutes.LIKED, "Liked", Icons.Rounded.Favorite, showBadgeDot = true)
)

@Composable
fun NoirAppShell(
    libraryRepository: LibraryRepository,
    playerViewModel: PlayerViewModel = hiltViewModel(),
    appUpdateViewModel: AppUpdateViewModel = hiltViewModel()
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val playbackState by playerViewModel.playbackState.collectAsStateWithLifecycle()
    val beatSnapshot by playerViewModel.beatSnapshot.collectAsStateWithLifecycle()
    val playlists by playerViewModel.playlists.collectAsStateWithLifecycle()
    val likedCount by playerViewModel.likedCount.collectAsStateWithLifecycle()
    val isCurrentLiked by playerViewModel.isCurrentSongLiked.collectAsStateWithLifecycle()
    val autoplayEnabled by playerViewModel.autoplayEnabled.collectAsStateWithLifecycle()
    val updateStatus by appUpdateViewModel.status.collectAsStateWithLifecycle()
    val showUpdateDialog by appUpdateViewModel.showUpdateDialog.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var showSplash by rememberSaveable { mutableStateOf(true) }
    var hasCheckedUpdatesOnLaunch by rememberSaveable { mutableStateOf(false) }
    var pendingPlaylistSong by remember { mutableStateOf<Song?>(null) }

    var showEchoFind by remember { mutableStateOf(false) }
    var songDnaTarget by remember { mutableStateOf<Song?>(null) }
    var showAiGenerate by remember { mutableStateOf(false) }
    var showInterestPicker by remember { mutableStateOf(false) }

    LaunchedEffect(showSplash) {
        if (!showSplash && !hasCheckedUpdatesOnLaunch) {
            hasCheckedUpdatesOnLaunch = true
            appUpdateViewModel.checkOnStartup()
        }
    }

    val hideChrome = showSplash ||
        currentRoute == NoirRoutes.NOW_PLAYING ||
        currentRoute == NoirRoutes.LYRICS ||
        currentRoute == NoirRoutes.QUEUE ||
        currentRoute == NoirRoutes.MUSIC_FLOW ||
        currentRoute == NoirRoutes.WRAPPED

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val isWideLayout = maxWidth >= 700.dp
        val hasActiveSong = playbackState.hasActiveSong
        val bottomContentPadding = when {
            hideChrome -> 28.dp
            isWideLayout && hasActiveSong -> 108.dp
            isWideLayout -> 32.dp
            hasActiveSong -> 166.dp
            else -> 102.dp
        }

        Row(modifier = Modifier.fillMaxSize()) {
            if (!hideChrome && isWideLayout) {
                NoirSideNavigationRail(
                    currentRoute = currentRoute,
                    likedCount = likedCount,
                    onNavigateTop = { route -> navigateTopLevel(navController, route) },
                    onOpenRecent = { navController.navigate(NoirRoutes.RECENT) },
                    onOpenSettings = { navController.navigate(NoirRoutes.SETTINGS) }
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .let { mod ->
                        if (hideChrome) mod else mod.windowInsetsPadding(WindowInsets.statusBars)
                    }
            ) {
                NavHost(
                    navController = navController,
                    startDestination = NoirRoutes.HOME,
                    modifier = Modifier.fillMaxSize(),
                    enterTransition = { fadeIn(tween(240)) + slideInHorizontally(tween(260)) { it / 18 } },
                    exitTransition = { fadeOut(tween(180)) + slideOutHorizontally(tween(220)) { -it / 24 } },
                    popEnterTransition = { fadeIn(tween(220)) + slideInHorizontally(tween(240)) { -it / 24 } },
                    popExitTransition = { fadeOut(tween(180)) + slideOutHorizontally(tween(220)) { it / 18 } }
                ) {
                    composable(NoirRoutes.HOME) {
                        HomeScreen(
                            onOpenSettings = { navController.navigate(NoirRoutes.SETTINGS) },
                            onOpenRecent = { navController.navigate(NoirRoutes.RECENT) },
                            onOpenExplore = { navigateTopLevel(navController, NoirRoutes.EXPLORE) },
                            onOpenArtist = { artist -> navController.navigate(NoirRoutes.artist(artist)) },
                            onOpenAlbum = { album -> navController.navigate(NoirRoutes.album(album)) },
                            onAddToPlaylist = { pendingPlaylistSong = it },
                            onOpenMusicFlow = { navController.navigate(NoirRoutes.MUSIC_FLOW) },
                            onOpenEchoFind = { showEchoFind = true },
                            onOpenAudioLab = { navController.navigate(NoirRoutes.AUDIO_LAB) },
                            onOpenStats = { navController.navigate(NoirRoutes.STATS) },
                            onOpenAiCurator = { showAiGenerate = true },
                            onOpenInterests = { showInterestPicker = true },
                            bottomContentPadding = bottomContentPadding
                        )
                    }

                    composable(NoirRoutes.SEARCH) {
                        SearchScreen(
                            onOpenExplore = { navigateTopLevel(navController, NoirRoutes.EXPLORE) },
                            onOpenArtist = { artist -> navController.navigate(NoirRoutes.artist(artist)) },
                            onOpenAlbum = { album -> navController.navigate(NoirRoutes.album(album)) },
                            onAddToPlaylist = { pendingPlaylistSong = it },
                            bottomContentPadding = bottomContentPadding
                        )
                    }

                    composable(NoirRoutes.EXPLORE) {
                        ExploreScreen(
                            onOpenArtist = { artist -> navController.navigate(NoirRoutes.artist(artist)) },
                            onOpenAlbum = { album -> navController.navigate(NoirRoutes.album(album)) },
                            onOpenPlaylist = { playlistId -> navController.navigate(NoirRoutes.playlist(playlistId)) },
                            onAddToPlaylist = { pendingPlaylistSong = it },
                            onOpenEchoFind = { showEchoFind = true },
                            onOpenMusicFlow = { navController.navigate(NoirRoutes.MUSIC_FLOW) },
                            onOpenAiCurator = { showAiGenerate = true },
                            onOpenStats = { navController.navigate(NoirRoutes.STATS) },
                            bottomContentPadding = bottomContentPadding
                        )
                    }

                    composable(NoirRoutes.LIBRARY) {
                        LibraryScreen(
                            onOpenPlaylist = { playlistId ->
                                navController.navigate(NoirRoutes.playlist(playlistId))
                            },
                            onOpenLiked = { navigateTopLevel(navController, NoirRoutes.LIKED) },
                            onOpenRecent = { navController.navigate(NoirRoutes.RECENT) },
                            onOpenExplore = { navigateTopLevel(navController, NoirRoutes.EXPLORE) },
                            onOpenSettings = { navController.navigate(NoirRoutes.SETTINGS) },
                            onOpenAiCurator = { showAiGenerate = true },
                            onOpenStats = { navController.navigate(NoirRoutes.STATS) },
                            onOpenAudioLab = { navController.navigate(NoirRoutes.AUDIO_LAB) },
                            bottomContentPadding = bottomContentPadding
                        )
                    }

                    composable(
                        route = NoirRoutes.LIKED,
                        arguments = listOf(
                            navArgument("playlistId") {
                                type = NavType.StringType
                                defaultValue = PlaylistViewModel.SPECIAL_LIKED
                            }
                        )
                    ) {
                        PlaylistScreen(
                            onBack = { navController.popBackStack() },
                            onOpenExplore = { navigateTopLevel(navController, NoirRoutes.SEARCH) },
                            onOpenArtist = { artist -> navController.navigate(NoirRoutes.artist(artist)) },
                            onOpenAlbum = { album -> navController.navigate(NoirRoutes.album(album)) },
                            onAddToPlaylist = { pendingPlaylistSong = it },
                            showBackButton = false,
                            bottomContentPadding = bottomContentPadding
                        )
                    }

                    composable(
                        route = NoirRoutes.RECENT,
                        arguments = listOf(
                            navArgument("playlistId") {
                                type = NavType.StringType
                                defaultValue = PlaylistViewModel.SPECIAL_RECENT
                            }
                        )
                    ) {
                        PlaylistScreen(
                            onBack = { navController.popBackStack() },
                            onOpenExplore = { navigateTopLevel(navController, NoirRoutes.HOME) },
                            onOpenArtist = { artist -> navController.navigate(NoirRoutes.artist(artist)) },
                            onOpenAlbum = { album -> navController.navigate(NoirRoutes.album(album)) },
                            onAddToPlaylist = { pendingPlaylistSong = it },
                            showBackButton = true,
                            bottomContentPadding = bottomContentPadding
                        )
                    }

                    composable(
                        route = NoirRoutes.PLAYLIST,
                        arguments = listOf(navArgument("playlistId") { type = NavType.StringType })
                    ) {
                        PlaylistScreen(
                            onBack = { navController.popBackStack() },
                            onOpenExplore = { navigateTopLevel(navController, NoirRoutes.SEARCH) },
                            onOpenArtist = { artist -> navController.navigate(NoirRoutes.artist(artist)) },
                            onOpenAlbum = { album -> navController.navigate(NoirRoutes.album(album)) },
                            onAddToPlaylist = { pendingPlaylistSong = it },
                            showBackButton = true,
                            bottomContentPadding = bottomContentPadding
                        )
                    }

                    composable(
                        route = NoirRoutes.ARTIST,
                        arguments = listOf(navArgument("artistName") { type = NavType.StringType })
                    ) {
                        ArtistDetailScreen(
                            onBack = { navController.popBackStack() },
                            onOpenArtist = { artist -> navController.navigate(NoirRoutes.artist(artist)) },
                            onOpenAlbum = { album -> navController.navigate(NoirRoutes.album(album)) },
                            onAddToPlaylist = { pendingPlaylistSong = it },
                            bottomContentPadding = bottomContentPadding
                        )
                    }

                    composable(
                        route = NoirRoutes.ALBUM,
                        arguments = listOf(navArgument("albumTitle") { type = NavType.StringType })
                    ) {
                        AlbumDetailScreen(
                            onBack = { navController.popBackStack() },
                            onOpenArtist = { artist -> navController.navigate(NoirRoutes.artist(artist)) },
                            onAddToPlaylist = { pendingPlaylistSong = it },
                            bottomContentPadding = bottomContentPadding
                        )
                    }

                    composable(
                        route = NoirRoutes.NOW_PLAYING,
                        enterTransition = { slideInVertically(tween(320)) { it } + fadeIn(tween(240)) },
                        exitTransition = { fadeOut(tween(180)) },
                        popExitTransition = { slideOutVertically(tween(280)) { it } + fadeOut(tween(220)) }
                    ) {
                        NowPlayingScreen(
                            onBack = { navController.popBackStack() },
                            onOpenQueue = { navController.navigate(NoirRoutes.QUEUE) },
                            onOpenLyrics = { navController.navigate(NoirRoutes.LYRICS) },
                            onOpenArtist = { artist ->
                                navController.popBackStack()
                                navController.navigate(NoirRoutes.artist(artist))
                            },
                            onAddToPlaylist = { pendingPlaylistSong = it },
                            onOpenAudioLab = { navController.navigate(NoirRoutes.AUDIO_LAB) },
                            onOpenSongDna = { songDnaTarget = it }
                        )
                    }

                    composable(NoirRoutes.QUEUE) {
                        QueueScreen(
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = NoirRoutes.LYRICS,
                        enterTransition = { slideInVertically(tween(280)) { it / 2 } + fadeIn(tween(220)) },
                        popExitTransition = { slideOutVertically(tween(240)) { it / 2 } + fadeOut(tween(180)) }
                    ) {
                        LyricsScreen(
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(NoirRoutes.SETTINGS) {
                        SettingsScreen(
                            onBack = { navController.popBackStack() },
                            onOpenRecent = { navController.navigate(NoirRoutes.RECENT) },
                            onOpenAudioLab = { navController.navigate(NoirRoutes.AUDIO_LAB) },
                            onOpenStats = { navController.navigate(NoirRoutes.STATS) },
                            onOpenInterests = { showInterestPicker = true },
                            bottomContentPadding = bottomContentPadding
                        )
                    }

                    composable(NoirRoutes.AUDIO_LAB) {
                        AudioLabScreen(
                            onBack = { navController.popBackStack() },
                            bottomContentPadding = bottomContentPadding
                        )
                    }

                    composable(
                        route = NoirRoutes.MUSIC_FLOW,
                        enterTransition = { slideInVertically(tween(320)) { it } + fadeIn(tween(240)) },
                        popExitTransition = { slideOutVertically(tween(280)) { it } + fadeOut(tween(220)) }
                    ) {
                        MusicFlowScreen(
                            onBack = { navController.popBackStack() },
                            onOpenLyrics = { navController.navigate(NoirRoutes.LYRICS) },
                            onOpenSongDna = { songDnaTarget = it }
                        )
                    }

                    composable(NoirRoutes.STATS) {
                        StatsScreen(
                            onBack = { navController.popBackStack() },
                            onOpenWrapped = { navController.navigate(NoirRoutes.WRAPPED) },
                            bottomContentPadding = bottomContentPadding
                        )
                    }

                    composable(
                        route = NoirRoutes.WRAPPED,
                        enterTransition = { slideInVertically(tween(320)) { it } + fadeIn(tween(240)) },
                        popExitTransition = { slideOutVertically(tween(280)) { it } + fadeOut(tween(220)) }
                    ) {
                        WrappedScreen(
                            onBack = { navController.popBackStack() }
                        )
                    }
                }

                // Floating Bottom Dock (Mini-Player + Floating Glass Mobile Nav)
                if (!hideChrome) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = if (isWideLayout) 18.dp else 10.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MiniPlayerBar(
                            playbackState = playbackState,
                            isLiked = isCurrentLiked,
                            autoplayEnabled = autoplayEnabled,
                            isCompact = !isWideLayout,
                            beatBars = beatSnapshot.spectrumBars,
                            onClick = { navController.navigate(NoirRoutes.NOW_PLAYING) },
                            onTogglePlayPause = playerViewModel::togglePlayPause,
                            onPrevious = playerViewModel::skipToPrevious,
                            onNext = playerViewModel::skipToNext,
                            onToggleLike = playerViewModel::toggleLikeCurrent,
                            onToggleAutoplay = playerViewModel::toggleAutoplay,
                            onOpenQueue = { navController.navigate(NoirRoutes.QUEUE) },
                            onOpenLyrics = { navController.navigate(NoirRoutes.LYRICS) },
                            onAddToPlaylist = { pendingPlaylistSong = it }
                        )

                        if (!isWideLayout) {
                            NoirFloatingBottomBar(
                                currentRoute = currentRoute,
                                likedCount = likedCount,
                                onSelect = { route -> navigateTopLevel(navController, route) }
                            )
                        }
                    }
                }
            }
        }

        if (showSplash) {
            SplashScreen(
                onFinished = { showSplash = false }
            )
        }
    }

    val songToAssign = pendingPlaylistSong
    if (songToAssign != null) {
        AddToPlaylistDialog(
            song = songToAssign,
            playlists = playlists,
            onSelectPlaylist = { playlistId ->
                playerViewModel.addSongToPlaylist(playlistId, songToAssign)
            },
            onCreatePlaylist = { newName ->
                scope.launch {
                    val created = libraryRepository.createPlaylist(newName)
                    libraryRepository.addSongToPlaylist(created.id, songToAssign)
                }
            },
            onDismiss = { pendingPlaylistSong = null }
        )
    }

    if (showEchoFind) {
        EchoFindSheet(
            onDismiss = { showEchoFind = false },
            onSearchFallback = { _ ->
                showEchoFind = false
                navigateTopLevel(navController, NoirRoutes.SEARCH)
            }
        )
    }

    val activeDnaSong = songDnaTarget
    if (activeDnaSong != null) {
        SongDnaSheet(
            song = activeDnaSong,
            onDismiss = { songDnaTarget = null }
        )
    }

    if (showAiGenerate) {
        GenerateAiPlaylistDialog(
            onDismiss = { showAiGenerate = false },
            onPlaylistCreated = { created ->
                showAiGenerate = false
                navController.navigate(NoirRoutes.playlist(created.id))
            }
        )
    }

    if (showInterestPicker) {
        InterestPickerDialog(
            onDismiss = { showInterestPicker = false }
        )
    }

    if (showUpdateDialog) {
        NoirUpdateDialog(
            status = updateStatus,
            installedVersionName = appUpdateViewModel.installedVersionName,
            installedVersionCode = appUpdateViewModel.installedVersionCode,
            onStartUpdate = appUpdateViewModel::startUpdate,
            onRetryInstall = appUpdateViewModel::retryInstall,
            onCancelDownload = appUpdateViewModel::cancelDownload,
            onCheckAgain = appUpdateViewModel::checkManually,
            onPermissionUpdated = appUpdateViewModel::onPermissionUpdated,
            onCreatePermissionIntent = appUpdateViewModel::createManageUnknownSourcesIntent,
            onDismiss = appUpdateViewModel::dismiss
        )
    }
}

private fun navigateTopLevel(navController: NavHostController, route: String) {
    val currentRoute = navController.currentBackStackEntry?.destination?.route
    if (currentRoute != route) {
        val startDestination = navController.graph.findStartDestination()
        val isReturningToStart = route == startDestination.route
        val isLeavingTopLevelTab = TOP_DESTINATIONS.any { it.route == currentRoute }
        navController.navigate(route) {
            popUpTo(startDestination.id) {
                saveState = !isReturningToStart || isLeavingTopLevelTab
            }
            launchSingleTop = true
            restoreState = !isReturningToStart
        }
    }
}

@Composable
private fun NoirFloatingBottomBar(
    currentRoute: String?,
    likedCount: Int,
    onSelect: (String) -> Unit
) {
    val noirColors = LocalNoirColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 540.dp)
            .height(64.dp),
        shape = RoundedCornerShape(28.dp),
        color = noirColors.glassSurfaceStrong,
        border = BorderStroke(1.dp, noirColors.borderMedium),
        shadowElevation = 8.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TOP_DESTINATIONS.forEach { dest ->
                val selected = currentRoute == dest.route
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .clip(CircleShape)
                        .background(if (selected) noirColors.glassPillActive else Color.Transparent)
                        .clickable { onSelect(dest.route) },
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Box(contentAlignment = Alignment.TopEnd) {
                            Icon(
                                imageVector = dest.icon,
                                contentDescription = dest.label,
                                tint = if (selected) noirColors.echoAccent else noirColors.textMuted,
                                modifier = Modifier.size(20.dp)
                            )
                            if (dest.showBadgeDot && likedCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .offset(x = 4.dp, y = (-2).dp)
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(noirColors.echoAccent)
                                )
                            }
                        }
                        Text(
                            text = dest.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) MaterialTheme.colorScheme.onBackground else noirColors.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NoirSideNavigationRail(
    currentRoute: String?,
    likedCount: Int,
    onNavigateTop: (String) -> Unit,
    onOpenRecent: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val noirColors = LocalNoirColors.current
    Surface(
        modifier = Modifier
            .width(86.dp)
            .fillMaxHeight(),
        color = noirColors.glassSurface,
        border = BorderStroke(1.dp, noirColors.borderSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .navigationBarsPadding()
                .padding(vertical = 16.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(noirColors.echoAccent, MaterialTheme.colorScheme.primary)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Album,
                        contentDescription = "NOIR",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                TOP_DESTINATIONS.forEach { dest ->
                    val selected = currentRoute == dest.route
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (selected) noirColors.glassPillActive else Color.Transparent)
                            .clickable { onNavigateTop(dest.route) }
                            .padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(contentAlignment = Alignment.TopEnd) {
                            Icon(
                                imageVector = dest.icon,
                                contentDescription = dest.label,
                                tint = if (selected) noirColors.echoAccent else noirColors.textMuted,
                                modifier = Modifier.size(22.dp)
                            )
                            if (dest.showBadgeDot && likedCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .offset(x = 4.dp, y = (-2).dp)
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(noirColors.echoAccent)
                                )
                            }
                        }
                        Text(
                            text = dest.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) MaterialTheme.colorScheme.onBackground else noirColors.textMuted,
                            maxLines = 1
                        )
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                NoirCircleButton(
                    onClick = onOpenRecent,
                    contentDescription = "Recently Played",
                    accentActive = currentRoute == NoirRoutes.RECENT
                ) {
                    Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                NoirCircleButton(
                    onClick = onOpenSettings,
                    contentDescription = "Settings",
                    accentActive = currentRoute == NoirRoutes.SETTINGS
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}
