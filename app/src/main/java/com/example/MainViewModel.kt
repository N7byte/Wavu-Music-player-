package com.example

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioSpectrumBridge
import com.example.audio.PlaybackController
import com.example.audio.PlaybackUiState
import com.example.data.ArtworkCacheManager
import com.example.data.AudioScannerRepository
import com.example.data.WavuPreferencesRepository
import com.example.data.WavuSettings
import com.example.domain.model.AudioTrack
import com.example.domain.model.MoodCategory
import com.example.domain.model.ProgressBarSkin
import com.example.domain.model.SpectrumSnapshot
import com.example.share.PosterCardGenerator
import com.example.ui.theme.WavuCoral
import com.example.widget.WavuWidgetProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class WavuTab {
    HOME,
    LIBRARY,
    ANIME,
    SETTINGS,
}

data class PosterPreviewState(
    val bitmap: Bitmap,
    val uri: Uri,
    val title: String,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val scanner = AudioScannerRepository(application)
    val artworkCacheManager = ArtworkCacheManager(application)
    private val preferences = WavuPreferencesRepository(application)

    private val playbackController = PlaybackController(application) { startedTrack ->
        viewModelScope.launch {
            preferences.recordRecentTrack(startedTrack.id)
            updateDynamicAccent(startedTrack)
        }
    }

    private val _tracks = MutableStateFlow<List<AudioTrack>>(emptyList())
    val tracks: StateFlow<List<AudioTrack>> = _tracks.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _hasAudioPermission = MutableStateFlow(false)
    val hasAudioPermission: StateFlow<Boolean> = _hasAudioPermission.asStateFlow()

    private val _dynamicAccent = MutableStateFlow(WavuCoral)
    val dynamicAccent: StateFlow<Color> = _dynamicAccent.asStateFlow()

    private val _artworkCacheKb = MutableStateFlow(artworkCacheManager.cacheSizeKb())
    val artworkCacheKb: StateFlow<Long> = _artworkCacheKb.asStateFlow()

    private val _posterPreview = MutableStateFlow<PosterPreviewState?>(null)
    val posterPreview: StateFlow<PosterPreviewState?> = _posterPreview.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    val settings: StateFlow<WavuSettings> = preferences.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = WavuSettings(),
    )

    val playbackState: StateFlow<PlaybackUiState> = playbackController.state
    val spectrum: StateFlow<SpectrumSnapshot> = AudioSpectrumBridge.spectrum

    val recentTracks: StateFlow<List<AudioTrack>> = combine(_tracks, settings) { allTracks, prefs ->
        val byId = allTracks.associateBy { it.id }
        prefs.recentTrackIds.mapNotNull { byId[it] }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    init {
        playbackController.connect()
        viewModelScope.launch {
            settings.collect { s ->
                AudioSpectrumBridge.widgetSkin = s.skin
                if (!s.dynamicAlbumAccent) {
                    _dynamicAccent.value = Color(s.skin.endHex)
                } else {
                    playbackState.value.currentTrack?.let { updateDynamicAccent(it) }
                }
            }
        }
    }

    fun onPermissionStatusChanged(granted: Boolean) {
        _hasAudioPermission.value = granted
        scanLibrary()
    }

    fun scanLibrary() {
        viewModelScope.launch {
            _isScanning.value = true
            val found = scanner.scanAllAudio()
            _tracks.value = found
            _isScanning.value = false
            _artworkCacheKb.value = artworkCacheManager.cacheSizeKb()
        }
    }

    fun importAudioFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val count = scanner.importAudioUris(uris)
            _statusBanner.value = "Imported $count audio file(s)"
            scanLibrary()
        }
    }

    fun createSynthDemoPack() {
        viewModelScope.launch {
            val count = scanner.createSynthDemoPack()
            _statusBanner.value = "Created $count playable synth tracks with synced lyrics"
            scanLibrary()
        }
    }

    fun playMood(mood: MoodCategory) {
        val list = if (mood == MoodCategory.ALL) {
            _tracks.value
        } else {
            _tracks.value.filter { it.mood == mood }
        }
        if (list.isNotEmpty()) {
            playbackController.playQueue(list, 0)
        } else {
            _statusBanner.value = "No ${mood.label} tracks yet — try importing audio or creating demo tracks"
        }
    }

    fun playQueue(list: List<AudioTrack>, startIndex: Int) {
        playbackController.playQueue(list, startIndex)
    }

    fun togglePlayPause() = playbackController.togglePlayPause()
    fun seekTo(positionMs: Long) = playbackController.seekTo(positionMs)
    fun skipBy(deltaMs: Long) = playbackController.skipBy(deltaMs)
    fun skipNext() = playbackController.skipNext()
    fun skipPrevious() = playbackController.skipPrevious()
    fun toggleShuffle() = playbackController.toggleShuffle()
    fun cycleRepeatMode() = playbackController.cycleRepeatMode()
    fun jumpToQueueIndex(index: Int) = playbackController.jumpToQueueIndex(index)
    fun removeFromQueue(index: Int) = playbackController.removeFromQueue(index)
    fun startSleepTimer(minutes: Int) = playbackController.startSleepTimer(minutes)

    fun selectSkin(skin: ProgressBarSkin) {
        viewModelScope.launch {
            preferences.setSkin(skin)
            AudioSpectrumBridge.widgetSkin = skin
            WavuWidgetProvider.requestUpdate(getApplication())
            if (!settings.value.dynamicAlbumAccent) {
                _dynamicAccent.value = Color(skin.endHex)
            }
        }
    }

    fun toggleDynamicAccent(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setDynamicAccent(enabled)
        }
    }

    fun toggleAnimeDaylight(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setAnimeDaylightStage(enabled)
        }
    }

    fun toggleDarkMode(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setDarkMode(enabled)
        }
    }

    fun clearArtworkCache() {
        artworkCacheManager.clearCache()
        _artworkCacheKb.value = artworkCacheManager.cacheSizeKb()
        _statusBanner.value = "Artwork cache cleared"
    }

    fun generateSharePoster() {
        val track = playbackState.value.currentTrack ?: _tracks.value.firstOrNull()
        if (track == null) {
            _statusBanner.value = "Play or add a track first to generate a story poster"
            return
        }
        viewModelScope.launch {
            val art = artworkCacheManager.loadArtworkBitmap(track)
            val (bmp, uri) = PosterCardGenerator.generateStoryPoster(
                context = getApplication(),
                track = track,
                artworkBitmap = art,
                skin = settings.value.skin,
                positionMs = playbackState.value.positionMs,
            )
            _posterPreview.value = PosterPreviewState(bitmap = bmp, uri = uri, title = track.title)
        }
    }

    fun dismissPosterPreview() {
        _posterPreview.value = null
    }

    fun dismissStatusBanner() {
        _statusBanner.value = null
    }

    private suspend fun updateDynamicAccent(track: AudioTrack) {
        if (!settings.value.dynamicAlbumAccent) {
            _dynamicAccent.value = Color(settings.value.skin.endHex)
            return
        }
        _dynamicAccent.value = artworkCacheManager.extractDynamicAccent(track)
    }

    override fun onCleared() {
        playbackController.release()
        super.onCleared()
    }
}
