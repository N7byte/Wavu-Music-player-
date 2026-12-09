package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.share.PosterCardGenerator
import com.example.share.SharePosterDialog
import com.example.ui.screens.AnimeModeScreen
import com.example.ui.screens.FullGesturePlayerScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.MiniPlayerBar
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SleepTimerDialog
import com.example.ui.theme.LocalWavuAccent
import com.example.ui.theme.WavuCardBorder
import com.example.ui.theme.WavuCardWhite
import com.example.ui.theme.WavuCoral
import com.example.ui.theme.WavuDarkBg
import com.example.ui.theme.WavuDarkBgElevated
import com.example.ui.theme.WavuGlassBorder
import com.example.ui.theme.WavuGlassSurface
import com.example.ui.theme.WavuMuted
import com.example.ui.theme.WavuSkyBottom
import com.example.ui.theme.WavuSkyMid
import com.example.ui.theme.WavuSkyTop
import com.example.ui.theme.WavuTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val context = LocalContext.current
            val tracks by viewModel.tracks.collectAsStateWithLifecycle()
            val recentTracks by viewModel.recentTracks.collectAsStateWithLifecycle()
            val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()
            val hasAudioPermission by viewModel.hasAudioPermission.collectAsStateWithLifecycle()
            val dynamicAccent by viewModel.dynamicAccent.collectAsStateWithLifecycle()
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val playback by viewModel.playbackState.collectAsStateWithLifecycle()
            val spectrum by viewModel.spectrum.collectAsStateWithLifecycle()
            val artworkCacheKb by viewModel.artworkCacheKb.collectAsStateWithLifecycle()
            val posterPreview by viewModel.posterPreview.collectAsStateWithLifecycle()
            val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

            var selectedTab by remember { mutableStateOf(WavuTab.HOME) }
            var isFullPlayerOpen by remember { mutableStateOf(false) }
            var showSleepTimerDialog by remember { mutableStateOf(false) }

            val snackbarHostState = remember { SnackbarHostState() }

            LaunchedEffect(statusBanner) {
                statusBanner?.let { msg ->
                    snackbarHostState.showSnackbar(msg)
                    viewModel.dismissStatusBanner()
                }
            }

            val requiredAudioPermission = remember {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Manifest.permission.READ_MEDIA_AUDIO
                } else {
                    Manifest.permission.READ_EXTERNAL_STORAGE
                }
            }

            val permissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestMultiplePermissions(),
            ) { results ->
                val audioGranted = results[requiredAudioPermission] == true ||
                    ContextCompat.checkSelfPermission(context, requiredAudioPermission) == PackageManager.PERMISSION_GRANTED
                viewModel.onPermissionStatusChanged(audioGranted)
            }

            val importAudioLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenMultipleDocuments(),
            ) { uris ->
                viewModel.importAudioFiles(uris)
            }

            LaunchedEffect(Unit) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    requiredAudioPermission,
                ) == PackageManager.PERMISSION_GRANTED
                viewModel.onPermissionStatusChanged(granted)
            }

            val requestPermissionsFlow: () -> Unit = {
                val list = mutableListOf(requiredAudioPermission)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS,
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    list.add(Manifest.permission.POST_NOTIFICATIONS)
                }
                permissionLauncher.launch(list.toTypedArray())
            }

            val openImportPicker: () -> Unit = {
                importAudioLauncher.launch(arrayOf("audio/*"))
            }

            WavuTheme(
                dynamicAccent = dynamicAccent,
                darkTheme = settings.darkMode,
            ) {
                val isDark = settings.darkMode
                val navSelectedColor = if (isDark) LocalWavuAccent.current else WavuCoral
                val navUnselectedColor = MaterialTheme.colorScheme.onSurfaceVariant

                // Back navigation from non-Home tabs returns to Home
                BackHandler(enabled = selectedTab != WavuTab.HOME && !isFullPlayerOpen) {
                    selectedTab = WavuTab.HOME
                }

                val rootBrush = if (isDark) {
                    Brush.verticalGradient(colors = listOf(WavuDarkBgElevated, WavuDarkBg))
                } else {
                    Brush.verticalGradient(colors = listOf(WavuSkyTop, WavuSkyMid, WavuSkyBottom))
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(rootBrush),
                ) {
                    Scaffold(
                        containerColor = Color.Transparent,
                        contentWindowInsets = WindowInsets.navigationBars,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                val activeTrack = playback.currentTrack
                                if (activeTrack != null && selectedTab != WavuTab.ANIME && !isFullPlayerOpen) {
                                    MiniPlayerBar(
                                        track = activeTrack,
                                        isPlaying = playback.isPlaying,
                                        positionMs = playback.positionMs,
                                        durationMs = playback.durationMs,
                                        artworkCacheManager = viewModel.artworkCacheManager,
                                        onExpand = { isFullPlayerOpen = true },
                                        onTogglePlayPause = viewModel::togglePlayPause,
                                        onNext = viewModel::skipNext,
                                        modifier = Modifier.padding(bottom = 10.dp),
                                    )
                                }

                                HorizontalDivider(
                                    thickness = 0.8.dp,
                                    color = if (isDark) WavuGlassBorder else WavuCardBorder,
                                )
                                NavigationBar(
                                    containerColor = if (isDark) WavuGlassSurface.copy(alpha = 0.94f) else WavuCardWhite,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    tonalElevation = 0.dp,
                                ) {
                                    val navColors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = navSelectedColor,
                                        selectedTextColor = navSelectedColor,
                                        unselectedIconColor = navUnselectedColor,
                                        unselectedTextColor = navUnselectedColor,
                                        indicatorColor = Color.Transparent,
                                    )
                                    NavigationBarItem(
                                        selected = selectedTab == WavuTab.HOME,
                                        onClick = { selectedTab = WavuTab.HOME },
                                        icon = {
                                            Icon(
                                                imageVector = if (selectedTab == WavuTab.HOME) Icons.Rounded.Home else Icons.Outlined.Home,
                                                contentDescription = null,
                                            )
                                        },
                                        label = { Text(stringResource(R.string.nav_home)) },
                                        colors = navColors,
                                        modifier = Modifier.testTag("nav_home"),
                                    )
                                    NavigationBarItem(
                                        selected = selectedTab == WavuTab.LIBRARY,
                                        onClick = { selectedTab = WavuTab.LIBRARY },
                                        icon = {
                                            Icon(
                                                imageVector = if (selectedTab == WavuTab.LIBRARY) Icons.Rounded.LibraryMusic else Icons.Outlined.LibraryMusic,
                                                contentDescription = null,
                                            )
                                        },
                                        label = { Text(stringResource(R.string.nav_library)) },
                                        colors = navColors,
                                        modifier = Modifier.testTag("nav_library"),
                                    )
                                    NavigationBarItem(
                                        selected = selectedTab == WavuTab.ANIME,
                                        onClick = { selectedTab = WavuTab.ANIME },
                                        icon = {
                                            Icon(
                                                imageVector = if (selectedTab == WavuTab.ANIME) Icons.Rounded.AutoAwesome else Icons.Outlined.AutoAwesome,
                                                contentDescription = null,
                                            )
                                        },
                                        label = { Text(stringResource(R.string.nav_anime)) },
                                        colors = navColors,
                                        modifier = Modifier.testTag("nav_anime"),
                                    )
                                    NavigationBarItem(
                                        selected = selectedTab == WavuTab.SETTINGS,
                                        onClick = { selectedTab = WavuTab.SETTINGS },
                                        icon = {
                                            Icon(
                                                imageVector = if (selectedTab == WavuTab.SETTINGS) Icons.Rounded.Settings else Icons.Outlined.Settings,
                                                contentDescription = null,
                                            )
                                        },
                                        label = { Text(stringResource(R.string.nav_settings)) },
                                        colors = navColors,
                                        modifier = Modifier.testTag("nav_settings"),
                                    )
                                }
                            }
                        },
                    ) { innerPadding ->
                        val topModifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                        val bottomListPad = innerPadding.calculateBottomPadding() + 18.dp

                        Box(modifier = topModifier) {
                            when (selectedTab) {
                                WavuTab.HOME -> HomeScreen(
                                    tracks = tracks,
                                    recentTracks = recentTracks,
                                    currentTrack = playback.currentTrack,
                                    isPlaying = playback.isPlaying,
                                    hasAudioPermission = hasAudioPermission,
                                    isScanning = isScanning,
                                    sleepTimerRemainingSec = playback.sleepTimerRemainingSec,
                                    artworkCacheManager = viewModel.artworkCacheManager,
                                    onRequestPermission = requestPermissionsFlow,
                                    onRescanAudio = viewModel::scanLibrary,
                                    onImportFiles = openImportPicker,
                                    onCreateDemoPack = viewModel::createSynthDemoPack,
                                    onPlayMood = viewModel::playMood,
                                    onPlayTrack = viewModel::playQueue,
                                    onOpenAnimeMode = { selectedTab = WavuTab.ANIME },
                                    onOpenSleepTimer = { showSleepTimerDialog = true },
                                    bottomContentPadding = bottomListPad,
                                )

                                WavuTab.LIBRARY -> LibraryScreen(
                                    tracks = tracks,
                                    currentTrack = playback.currentTrack,
                                    isPlaying = playback.isPlaying,
                                    artworkCacheManager = viewModel.artworkCacheManager,
                                    onPlayTrackList = viewModel::playQueue,
                                    bottomContentPadding = bottomListPad,
                                )

                                WavuTab.ANIME -> AnimeModeScreen(
                                    currentTrack = playback.currentTrack,
                                    isPlaying = playback.isPlaying,
                                    positionMs = playback.positionMs,
                                    durationMs = playback.durationMs,
                                    spectrum = spectrum,
                                    selectedSkin = settings.skin,
                                    daylightStage = settings.animeDaylightStage,
                                    sleepTimerRemainingSec = playback.sleepTimerRemainingSec,
                                    onBack = { selectedTab = WavuTab.HOME },
                                    onTogglePlayPause = viewModel::togglePlayPause,
                                    onSeekTo = viewModel::seekTo,
                                    onNext = viewModel::skipNext,
                                    onPrevious = viewModel::skipPrevious,
                                    onSelectSkin = viewModel::selectSkin,
                                    onSharePoster = viewModel::generateSharePoster,
                                    onOpenSleepTimer = { showSleepTimerDialog = true },
                                    bottomContentPadding = bottomListPad,
                                )

                                WavuTab.SETTINGS -> SettingsScreen(
                                    settings = settings,
                                    sleepTimerRemainingSec = playback.sleepTimerRemainingSec,
                                    artworkCacheKb = artworkCacheKb,
                                    trackCount = tracks.size,
                                    onSelectSkin = viewModel::selectSkin,
                                    onToggleDynamicAccent = viewModel::toggleDynamicAccent,
                                    onToggleAnimeDaylight = viewModel::toggleAnimeDaylight,
                                    onToggleDarkMode = viewModel::toggleDarkMode,
                                    onOpenSleepTimer = { showSleepTimerDialog = true },
                                    onRescanAudio = viewModel::scanLibrary,
                                    onImportAudio = openImportPicker,
                                    onCreateDemoPack = viewModel::createSynthDemoPack,
                                    onClearArtworkCache = viewModel::clearArtworkCache,
                                    bottomContentPadding = bottomListPad,
                                )
                            }
                        }
                    }

                    // Expandable Full Gesture Player overlay with spring motion
                    val currentTrack = playback.currentTrack
                    AnimatedVisibility(
                        visible = isFullPlayerOpen && currentTrack != null,
                        enter = slideInVertically(
                            initialOffsetY = { it },
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow,
                            ),
                        ) + fadeIn(),
                        exit = slideOutVertically(
                            targetOffsetY = { it },
                            animationSpec = spring(stiffness = Spring.StiffnessMedium),
                        ) + fadeOut(),
                        modifier = Modifier.align(Alignment.BottomCenter),
                    ) {
                        if (currentTrack != null) {
                            FullGesturePlayerScreen(
                                track = currentTrack,
                                queue = playback.queue,
                                queueIndex = playback.queueIndex,
                                isPlaying = playback.isPlaying,
                                positionMs = playback.positionMs,
                                durationMs = playback.durationMs,
                                shuffleEnabled = playback.shuffleEnabled,
                                repeatMode = playback.repeatMode,
                                spectrum = spectrum,
                                skin = settings.skin,
                                sleepTimerRemainingSec = playback.sleepTimerRemainingSec,
                                artworkCacheManager = viewModel.artworkCacheManager,
                                onCollapse = { isFullPlayerOpen = false },
                                onTogglePlayPause = viewModel::togglePlayPause,
                                onSeekTo = viewModel::seekTo,
                                onSkipBy = viewModel::skipBy,
                                onNext = viewModel::skipNext,
                                onPrevious = viewModel::skipPrevious,
                                onToggleShuffle = viewModel::toggleShuffle,
                                onCycleRepeat = viewModel::cycleRepeatMode,
                                onJumpToQueueIndex = viewModel::jumpToQueueIndex,
                                onRemoveFromQueue = viewModel::removeFromQueue,
                                onOpenAnimeMode = {
                                    isFullPlayerOpen = false
                                    selectedTab = WavuTab.ANIME
                                },
                                onOpenSleepTimer = { showSleepTimerDialog = true },
                                onSharePoster = viewModel::generateSharePoster,
                            )
                        }
                    }

                    if (showSleepTimerDialog) {
                        SleepTimerDialog(
                            remainingSec = playback.sleepTimerRemainingSec,
                            onSelectMinutes = viewModel::startSleepTimer,
                            onDismiss = { showSleepTimerDialog = false },
                        )
                    }

                    posterPreview?.let { preview ->
                        SharePosterDialog(
                            posterBitmap = preview.bitmap,
                            onShare = {
                                PosterCardGenerator.launchShareIntent(
                                    context = context,
                                    uri = preview.uri,
                                    trackTitle = preview.title,
                                )
                            },
                            onDismiss = viewModel::dismissPosterPreview,
                        )
                    }
                }
            }
        }
    }
}
