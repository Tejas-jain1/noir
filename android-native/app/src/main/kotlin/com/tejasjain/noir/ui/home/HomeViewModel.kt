package com.tejasjain.noir.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tejasjain.noir.data.stats.ListeningStatsRepository
import com.tejasjain.noir.domain.model.AuthState
import com.tejasjain.noir.domain.model.ListeningHistoryItem
import com.tejasjain.noir.domain.model.Song
import com.tejasjain.noir.domain.repository.AuthRepository
import com.tejasjain.noir.domain.repository.LibraryRepository
import com.tejasjain.noir.domain.repository.MusicRepository
import com.tejasjain.noir.domain.repository.OnlineDiscoveryFeed
import com.tejasjain.noir.domain.repository.PreferencesRepository
import com.tejasjain.noir.network.saavn.SaavnArtworkUtils
import com.tejasjain.noir.network.weather.WeatherMoodInfo
import com.tejasjain.noir.network.weather.WeatherMoodRepository
import com.tejasjain.noir.playback.PlaybackState
import com.tejasjain.noir.playback.PlayerController
import com.tejasjain.noir.ui.explore.ArtistGroup
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class HomeMood(
    val label: String,
    val discoveryQuery: String,
    val keywords: List<String>
) {
    FOR_YOU("For You", "", emptyList()),
    WORKOUT(
        label = "Workout",
        discoveryQuery = "workout pump hits",
        keywords = listOf("workout", "gym", "pump", "remix", "bass", "trap", "rock", "party", "bhangra", "hip")
    ),
    RELAX(
        label = "Relax",
        discoveryQuery = "lofi chill beats",
        keywords = listOf("lofi", "lo-fi", "chill", "acoustic", "ambient", "sleep", "slow", "rain", "soft", "unplugged")
    ),
    ENERGIZE(
        label = "Energize",
        discoveryQuery = "upbeat dance party hits",
        keywords = listOf("dance", "club", "party", "hits", "pop", "edm", "electro", "beat", "upbeat")
    ),
    FOCUS(
        label = "Focus",
        discoveryQuery = "instrumental study focus",
        keywords = listOf("focus", "instrumental", "study", "piano", "classical", "jazz", "score", "theme", "ost")
    ),
    FEEL_GOOD(
        label = "Feel Good",
        discoveryQuery = "romantic feel good hits",
        keywords = listOf("love", "feel", "happy", "sun", "romantic", "soul", "melody", "vibe")
    )
}

data class HomeUiState(
    val songs: List<Song> = emptyList(),
    val localSongs: List<Song> = emptyList(),
    val heroSlides: List<Song> = emptyList(),
    val trendingTracks: List<Song> = emptyList(),
    val newReleases: List<Song> = emptyList(),
    val recommendedTracks: List<Song> = emptyList(),
    val popularArtists: List<ArtistGroup> = emptyList(),
    val recentHistory: List<ListeningHistoryItem> = emptyList(),
    val moodTracks: List<Song> = emptyList(),
    val isMoodLoading: Boolean = false,
    val selectedMood: HomeMood = HomeMood.FOR_YOU,
    val likedIds: Set<String> = emptySet(),
    val listenerName: String? = null,
    val isLoadingDiscovery: Boolean = false,
    val discoveryError: String? = null,
    val isScanning: Boolean = false,
    val scanMessage: String? = null,
    val weatherMood: WeatherMoodInfo? = null,
    val tasteMixTracks: List<Song> = emptyList(),
    val shouldPromptInterests: Boolean = false
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val musicRepository: MusicRepository,
    private val libraryRepository: LibraryRepository,
    private val authRepository: AuthRepository,
    private val playerController: PlayerController,
    private val weatherMoodRepository: WeatherMoodRepository,
    private val statsRepository: ListeningStatsRepository,
    private val preferencesRepository: PreferencesRepository
) : ViewModel() {

    private val isScanning = MutableStateFlow(false)
    private val scanMessage = MutableStateFlow<String?>(null)
    private val selectedMood = MutableStateFlow(HomeMood.FOR_YOU)
    private val onlineMoodTracks = MutableStateFlow<Map<HomeMood, List<Song>>>(emptyMap())
    private val isMoodLoading = MutableStateFlow(false)
    private val weatherMood = MutableStateFlow<WeatherMoodInfo?>(null)
    private val tasteMixTracks = MutableStateFlow<List<Song>>(emptyList())

    val playbackState: StateFlow<PlaybackState> = playerController.playbackState

    init {
        viewModelScope.launch {
            musicRepository.refreshOnlineDiscovery(forceRefresh = false)
        }
        viewModelScope.launch {
            weatherMoodRepository.fetchWeatherMood().onSuccess { weatherMood.value = it }
        }
        viewModelScope.launch {
            tasteMixTracks.value = runCatching { statsRepository.buildMyTasteMix(limit = 16) }.getOrDefault(emptyList())
        }
    }

    private data class AuxiliaryState(
        val discovery: OnlineDiscoveryFeed,
        val mood: HomeMood,
        val moodCache: Map<HomeMood, List<Song>>,
        val moodLoading: Boolean,
        val scanning: Boolean,
        val scanMsg: String?,
        val auth: AuthState,
        val weather: WeatherMoodInfo?,
        val tasteMix: List<Song>,
        val promptInterests: Boolean
    )

    private val echoExtraFlow = combine(
        weatherMood,
        tasteMixTracks,
        preferencesRepository.preferences
    ) { weather, tasteMix, prefs ->
        Triple(weather, tasteMix, !prefs.interestOnboardingCompleted && prefs.favoriteGenres.isEmpty())
    }

    private val auxFlow = combine(
        musicRepository.observeOnlineDiscovery(),
        selectedMood,
        onlineMoodTracks,
        isMoodLoading,
        combine(isScanning, scanMessage, authRepository.authState, echoExtraFlow) { scanning, msg, auth, extra ->
            listOf<Any?>(scanning, msg, auth, extra)
        }
    ) { discovery, mood, moodCache, moodLoading, tuple ->
        val scanning = tuple[0] as Boolean
        val msg = tuple[1] as String?
        val auth = tuple[2] as AuthState
        @Suppress("UNCHECKED_CAST")
        val extra = tuple[3] as Triple<WeatherMoodInfo?, List<Song>, Boolean>
        AuxiliaryState(
            discovery = discovery,
            mood = mood,
            moodCache = moodCache,
            moodLoading = moodLoading,
            scanning = scanning,
            scanMsg = msg,
            auth = auth,
            weather = extra.first,
            tasteMix = extra.second,
            promptInterests = extra.third
        )
    }

    val uiState: StateFlow<HomeUiState> = combine(
        musicRepository.observeLocalSongs(),
        libraryRepository.observeListeningHistory(limit = 16),
        libraryRepository.observeLikedSongs(),
        auxFlow
    ) { localSongs, history, liked, aux ->
        val discovery = aux.discovery
        val likedSet = liked.map { it.id }.toSet()
        val recentSongs = history.map { it.song }.distinctBy { it.id }

        val combinedPool = (
            discovery.allTracks +
                recentSongs +
                liked +
                localSongs
            ).distinctBy { it.id }

        val heroPool = (discovery.heroTracks + recentSongs + liked + localSongs)
            .distinctBy { it.id }
            .take(5)

        val trendingPool = (discovery.trendingTracks + liked + localSongs)
            .distinctBy { it.id }
            .take(15)

        val newReleasePool = (
            discovery.newReleases +
                localSongs.sortedWith(
                    compareByDescending<Song> { it.dateAddedSec }.thenByDescending { it.year }
                )
            ).distinctBy { it.id }.take(15)

        val recommendedPool = discovery.recommendedTracks
            .ifEmpty { (liked + recentSongs + discovery.trendingTracks).distinctBy { it.id } }
            .take(15)

        val artists = combinedPool
            .filter { it.artist.isNotBlank() }
            .groupBy { it.artist }
            .entries
            .sortedByDescending { it.value.size }
            .take(12)
            .map { (name, list) ->
                ArtistGroup(
                    name = name,
                    songs = list,
                    artworkUri = SaavnArtworkUtils.findFeaturedArtistPortrait(name)
                        ?: list.firstOrNull { !it.artworkUri.isNullOrBlank() }?.artworkUri
                )
            }

        val moodSongs = if (aux.mood == HomeMood.FOR_YOU) {
            emptyList()
        } else {
            val remoteMood = aux.moodCache[aux.mood].orEmpty()
            val localMood = (localSongs + combinedPool).filter { song ->
                val haystack = "${song.title} ${song.artist} ${song.album}".lowercase()
                aux.mood.keywords.any { kw -> haystack.contains(kw) }
            }
            (remoteMood + localMood).distinctBy { it.id }.take(16)
        }

        val listener = when (val auth = aux.auth) {
            is AuthState.SignedIn -> auth.displayName ?: auth.email?.substringBefore("@")
            else -> null
        }

        HomeUiState(
            songs = combinedPool,
            localSongs = localSongs,
            heroSlides = heroPool,
            trendingTracks = trendingPool,
            newReleases = newReleasePool,
            recommendedTracks = recommendedPool,
            popularArtists = artists,
            recentHistory = history,
            moodTracks = moodSongs,
            isMoodLoading = aux.moodLoading,
            selectedMood = aux.mood,
            likedIds = likedSet,
            listenerName = listener,
            isLoadingDiscovery = discovery.isLoading,
            discoveryError = discovery.errorMessage,
            isScanning = aux.scanning,
            scanMessage = aux.scanMsg,
            weatherMood = aux.weather,
            tasteMixTracks = aux.tasteMix,
            shouldPromptInterests = aux.promptInterests
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = HomeUiState()
    )

    fun playWeatherVibe() {
        val weather = weatherMood.value ?: return
        viewModelScope.launch {
            isMoodLoading.value = true
            musicRepository.searchOnlineMusic(weather.suggestedQuery, maxResults = 16)
                .onSuccess { tracks ->
                    val playable = tracks.filter { it.isPlayable }
                    if (playable.isNotEmpty()) {
                        playerController.playSong(playable.first(), playable)
                    }
                }
            isMoodLoading.value = false
        }
    }

    fun refreshTasteMix() {
        viewModelScope.launch {
            tasteMixTracks.value = runCatching { statsRepository.buildMyTasteMix(limit = 16) }.getOrDefault(emptyList())
        }
    }

    fun selectMood(mood: HomeMood) {
        selectedMood.value = mood
        if (mood == HomeMood.FOR_YOU) return
        if (onlineMoodTracks.value.containsKey(mood)) return

        viewModelScope.launch {
            isMoodLoading.value = true
            musicRepository.fetchOnlineMoodTracks(mood.discoveryQuery)
                .onSuccess { tracks ->
                    if (tracks.isNotEmpty()) {
                        onlineMoodTracks.value = onlineMoodTracks.value + (mood to tracks)
                    }
                }
            isMoodLoading.value = false
        }
    }

    fun refreshDiscovery(hasAudioPermission: Boolean) {
        viewModelScope.launch {
            musicRepository.refreshOnlineDiscovery(forceRefresh = true)
            if (hasAudioPermission) {
                scanLocalAudioInternal(silentIfEmpty = true)
            }
        }
    }

    fun scanLocalAudio(silentIfEmpty: Boolean = false) {
        if (isScanning.value) return
        viewModelScope.launch {
            scanLocalAudioInternal(silentIfEmpty)
        }
    }

    private suspend fun scanLocalAudioInternal(silentIfEmpty: Boolean) {
        isScanning.value = true
        if (!silentIfEmpty) {
            scanMessage.value = null
        }
        musicRepository.refreshLocalLibrary()
            .onSuccess { count ->
                if (!silentIfEmpty || count > 0) {
                    scanMessage.value = if (count == 0) {
                        "No local audio files found on this device."
                    } else {
                        "Indexed $count local audio tracks."
                    }
                }
            }
            .onFailure { err ->
                if (!silentIfEmpty) {
                    scanMessage.value = err.localizedMessage ?: "Failed to scan local audio."
                }
            }
        isScanning.value = false
    }

    fun playSong(song: Song, queue: List<Song>) {
        if (playbackState.value.currentSong?.id == song.id) {
            playerController.togglePlayPause()
        } else {
            playerController.playSong(song, queue)
        }
    }

    fun toggleLike(song: Song) {
        viewModelScope.launch {
            libraryRepository.toggleLike(song)
        }
    }

    fun addToQueue(song: Song) = playerController.addToQueue(song)

    fun playNext(song: Song) = playerController.playNext(song)
}
