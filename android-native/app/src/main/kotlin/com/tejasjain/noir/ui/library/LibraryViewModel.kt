package com.tejasjain.noir.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tejasjain.noir.domain.model.Playlist
import com.tejasjain.noir.domain.repository.LibraryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class LibraryChipFilter(val label: String) {
    ALL("All Collections"),
    PLAYLISTS("Playlists"),
    LIKED("Liked Songs")
}

enum class LibrarySegmentFilter(val label: String) {
    ALL("All Playlists"),
    POPULATED("With Tracks")
}

enum class LibrarySort(val label: String) {
    RECENT("Date added"),
    NAME("Alphabetical"),
    TRACKS("Song count")
}

data class LibraryUiState(
    val playlists: List<Playlist> = emptyList(),
    val likedCount: Int = 0,
    val historyCount: Int = 0,
    val chipFilter: LibraryChipFilter = LibraryChipFilter.ALL,
    val segmentFilter: LibrarySegmentFilter = LibrarySegmentFilter.ALL,
    val sortBy: LibrarySort = LibrarySort.RECENT,
    val sortAsc: Boolean = false
)

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val libraryRepository: LibraryRepository
) : ViewModel() {

    private val chipFilter = MutableStateFlow(LibraryChipFilter.ALL)
    private val segmentFilter = MutableStateFlow(LibrarySegmentFilter.ALL)
    private val sortBy = MutableStateFlow(LibrarySort.RECENT)
    private val sortAsc = MutableStateFlow(false)

    val uiState: StateFlow<LibraryUiState> = combine(
        libraryRepository.observePlaylists(),
        libraryRepository.observeLikedSongs(),
        libraryRepository.observeListeningHistory(limit = 100),
        combine(chipFilter, segmentFilter, sortBy, sortAsc) { chip, seg, sort, asc ->
            listOf(chip, seg, sort, asc)
        }
    ) { playlists, liked, history, filterTuple ->
        val chip = filterTuple[0] as LibraryChipFilter
        val segment = filterTuple[1] as LibrarySegmentFilter
        val sort = filterTuple[2] as LibrarySort
        val asc = filterTuple[3] as Boolean

        val filtered = if (segment == LibrarySegmentFilter.POPULATED) {
            playlists.filter { it.trackCount > 0 }
        } else {
            playlists
        }

        val sorted = when (sort) {
            LibrarySort.NAME -> filtered.sortedBy { it.name.lowercase() }
            LibrarySort.TRACKS -> filtered.sortedByDescending { it.trackCount }
            LibrarySort.RECENT -> filtered.sortedByDescending { maxOf(it.updatedAtMs, it.createdAtMs) }
        }

        LibraryUiState(
            playlists = if (asc) sorted.reversed() else sorted,
            likedCount = liked.size,
            historyCount = history.size,
            chipFilter = chip,
            segmentFilter = segment,
            sortBy = sort,
            sortAsc = asc
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LibraryUiState()
    )

    fun setChipFilter(filter: LibraryChipFilter) {
        chipFilter.value = filter
    }

    fun setSegmentFilter(segment: LibrarySegmentFilter) {
        segmentFilter.value = segment
    }

    fun cycleSort() {
        val entries = LibrarySort.entries
        sortBy.value = entries[(entries.indexOf(sortBy.value) + 1) % entries.size]
    }

    fun toggleSortDirection() {
        sortAsc.value = !sortAsc.value
    }

    fun createPlaylist(name: String, description: String) {
        viewModelScope.launch {
            libraryRepository.createPlaylist(name, description)
        }
    }

    fun addSongToPlaylist(playlistId: String, songId: String) {
        viewModelScope.launch {
            libraryRepository.addSongToPlaylist(playlistId, songId)
        }
    }
}
