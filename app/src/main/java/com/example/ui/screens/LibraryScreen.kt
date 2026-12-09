package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.ArtworkCacheManager
import com.example.domain.model.AudioTrack
import com.example.domain.model.LibraryFilterTab
import com.example.domain.model.MoodCategory
import com.example.domain.model.SortOption
import com.example.ui.components.GlassCard
import com.example.ui.theme.LocalWavuAccent
import com.example.ui.theme.WavuGlassBorder
import com.example.ui.theme.WavuGlassSurface

@Composable
fun LibraryScreen(
    tracks: List<AudioTrack>,
    currentTrack: AudioTrack?,
    isPlaying: Boolean,
    artworkCacheManager: ArtworkCacheManager,
    onPlayTrackList: (List<AudioTrack>, Int) -> Unit,
    bottomContentPadding: Dp,
) {
    val haptics = LocalHapticFeedback.current
    val accent = LocalWavuAccent.current
    val isDark = com.example.ui.theme.LocalWavuDarkTheme.current

    var query by remember { mutableStateOf("") }
    var selectedTab by remember { mutableStateOf(LibraryFilterTab.SONGS) }
    var selectedMood by remember { mutableStateOf(MoodCategory.ALL) }
    var sortOption by remember { mutableStateOf(SortOption.TITLE) }
    var showSortMenu by remember { mutableStateOf(false) }

    val filteredTracks by remember(tracks, query, selectedMood, sortOption) {
        derivedStateOf {
            tracks.asSequence()
                .filter { selectedMood == MoodCategory.ALL || it.mood == selectedMood }
                .filter {
                    query.isBlank() ||
                        it.title.contains(query, ignoreCase = true) ||
                        it.artist.contains(query, ignoreCase = true) ||
                        it.album.contains(query, ignoreCase = true)
                }
                .let { seq ->
                    when (sortOption) {
                        SortOption.TITLE -> seq.sortedBy { it.title.lowercase() }
                        SortOption.ARTIST -> seq.sortedBy { it.artist.lowercase() }
                        SortOption.DURATION -> seq.sortedByDescending { it.durationMs }
                        SortOption.RECENT -> seq.sortedByDescending { it.dateAddedSec }
                    }
                }
                .toList()
        }
    }

    val groupedAlbums by remember(filteredTracks) {
        derivedStateOf { filteredTracks.groupBy { it.album }.entries.toList() }
    }
    val groupedArtists by remember(filteredTracks) {
        derivedStateOf { filteredTracks.groupBy { it.artist }.entries.toList() }
    }
    val groupedFolders by remember(filteredTracks) {
        derivedStateOf { filteredTracks.groupBy { it.folderName }.entries.toList() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Library",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )

            Box {
                IconButton(
                    onClick = { showSortMenu = true },
                    modifier = Modifier.testTag("library_sort_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Sort,
                        contentDescription = "Sort library",
                        tint = accent,
                    )
                }
                DropdownMenu(
                    expanded = showSortMenu,
                    onDismissRequest = { showSortMenu = false },
                ) {
                    SortOption.entries.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.label) },
                            onClick = {
                                sortOption = option
                                showSortMenu = false
                            },
                        )
                    }
                }
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search songs, artists, albums...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(50),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = if (isDark) WavuGlassSurface.copy(alpha = 0.7f) else com.example.ui.theme.WavuCardWhite,
                unfocusedContainerColor = if (isDark) WavuGlassSurface.copy(alpha = 0.5f) else com.example.ui.theme.WavuCardWhite,
                focusedBorderColor = accent,
                unfocusedBorderColor = if (isDark) WavuGlassBorder else com.example.ui.theme.WavuCardBorder,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .testTag("library_search_input"),
        )

        // Category tabs (Songs / Albums / Artists / Folders)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(LibraryFilterTab.entries, key = { it.name }) { tab ->
                FilterChip(
                    selected = selectedTab == tab,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        selectedTab = tab
                    },
                    label = { Text(tab.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = if (isDark) WavuGlassSurface.copy(alpha = 0.6f) else com.example.ui.theme.WavuCardWhite,
                        selectedContainerColor = accent,
                        selectedLabelColor = Color.White,
                    ),
                    modifier = Modifier.testTag("library_tab_${tab.name.lowercase()}"),
                )
            }
        }

        // Mood filter pills
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(MoodCategory.entries, key = { "mood_${it.name}" }) { mood ->
                FilterChip(
                    selected = selectedMood == mood,
                    onClick = { selectedMood = mood },
                    label = { Text(mood.label, style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = if (isDark) WavuGlassSurface.copy(alpha = 0.6f) else com.example.ui.theme.WavuCardWhite,
                        selectedContainerColor = Color(mood.accentHex),
                        selectedLabelColor = Color.White,
                    ),
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 18.dp,
                end = 18.dp,
                top = 8.dp,
                bottom = bottomContentPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (selectedTab) {
                LibraryFilterTab.SONGS -> {
                    itemsIndexed(
                        items = filteredTracks,
                        key = { _, item -> "lib_song_${item.id}" },
                        contentType = { _, _ -> "track_row" },
                    ) { index, track ->
                        TrackListItem(
                            track = track,
                            isActive = currentTrack?.id == track.id,
                            isPlaying = isPlaying && currentTrack?.id == track.id,
                            artworkCacheManager = artworkCacheManager,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onPlayTrackList(filteredTracks, index)
                            },
                        )
                    }
                }
                LibraryFilterTab.ALBUMS -> {
                    items(groupedAlbums, key = { "album_${it.key}" }) { (albumName, albumTracks) ->
                        GroupBucketRow(
                            title = albumName,
                            subtitle = "${albumTracks.size} tracks · ${albumTracks.firstOrNull()?.artist.orEmpty()}",
                            icon = Icons.Rounded.Album,
                            onClick = { onPlayTrackList(albumTracks, 0) },
                        )
                    }
                }
                LibraryFilterTab.ARTISTS -> {
                    items(groupedArtists, key = { "artist_${it.key}" }) { (artistName, artistTracks) ->
                        GroupBucketRow(
                            title = artistName,
                            subtitle = "${artistTracks.size} tracks",
                            icon = Icons.Rounded.Person,
                            onClick = { onPlayTrackList(artistTracks, 0) },
                        )
                    }
                }
                LibraryFilterTab.FOLDERS -> {
                    items(groupedFolders, key = { "folder_${it.key}" }) { (folderName, folderTracks) ->
                        GroupBucketRow(
                            title = folderName,
                            subtitle = "${folderTracks.size} tracks",
                            icon = Icons.Rounded.Folder,
                            onClick = { onPlayTrackList(folderTracks, 0) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupBucketRow(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    val accent = LocalWavuAccent.current
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        cornerRadius = 20.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(32.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
