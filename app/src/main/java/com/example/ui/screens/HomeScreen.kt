package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ArtworkCacheManager
import com.example.domain.model.AudioTrack
import com.example.domain.model.MoodCategory
import com.example.ui.components.GlassCard
import com.example.ui.components.TrackArtworkImage
import com.example.ui.components.formatDurationMs
import com.example.ui.theme.LocalWavuAccent
import com.example.ui.theme.LocalWavuDarkTheme
import com.example.ui.theme.WavuCardBorder
import com.example.ui.theme.WavuCardWhite
import com.example.ui.theme.WavuCobalt
import com.example.ui.theme.WavuCoral
import com.example.ui.theme.WavuCyan
import com.example.ui.theme.WavuDeepNavy
import com.example.ui.theme.WavuGlassBorder
import com.example.ui.theme.WavuGlassSurface
import com.example.ui.theme.WavuInk
import com.example.ui.theme.WavuRoyal
import com.example.ui.theme.WavuViolet
import kotlinx.coroutines.launch
import java.util.Calendar

private data class MoodMixStyle(
    val mood: MoodCategory,
    val title: String,
    val gradientStart: Color,
    val gradientEnd: Color,
)

@Composable
fun HomeScreen(
    tracks: List<AudioTrack>,
    recentTracks: List<AudioTrack>,
    currentTrack: AudioTrack?,
    isPlaying: Boolean,
    hasAudioPermission: Boolean,
    isScanning: Boolean,
    sleepTimerRemainingSec: Int?,
    artworkCacheManager: ArtworkCacheManager,
    onRequestPermission: () -> Unit,
    onRescanAudio: () -> Unit,
    onImportFiles: () -> Unit,
    onCreateDemoPack: () -> Unit,
    onPlayMood: (MoodCategory) -> Unit,
    onPlayTrack: (List<AudioTrack>, Int) -> Unit,
    onOpenAnimeMode: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    bottomContentPadding: Dp,
) {
    val haptics = LocalHapticFeedback.current
    val accent = LocalWavuAccent.current
    val isDark = LocalWavuDarkTheme.current
    val scope = rememberCoroutineScope()
    val searchFocusRequester = remember { FocusRequester() }
    val moodRowState = rememberLazyListState()

    var searchQuery by remember { mutableStateOf("") }
    var selectedMoodPill by remember { mutableStateOf(MoodCategory.CHILL) }

    val greeting = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when {
            hour < 12 -> "Good morning"
            hour < 17 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    val moodMixes = remember {
        listOf(
            MoodMixStyle(MoodCategory.CHILL, "Rainy Neon", WavuCobalt, WavuDeepNavy),
            MoodMixStyle(MoodCategory.HYPE, "Sakura Rush", Color(0xFFFF8C6B), WavuCoral),
            MoodMixStyle(MoodCategory.SAD, "Midnight Moon", WavuViolet, WavuDeepNavy),
            MoodMixStyle(MoodCategory.FOCUS, "Spirit Flow", WavuCyan, WavuRoyal),
        )
    }

    val displayedRecentTracks by remember(tracks, recentTracks, searchQuery) {
        derivedStateOf {
            val baseList = if (recentTracks.isNotEmpty()) recentTracks else tracks
            if (searchQuery.isBlank()) {
                baseList.take(20)
            } else {
                tracks.filter {
                    it.title.contains(searchQuery, ignoreCase = true) ||
                        it.artist.contains(searchQuery, ignoreCase = true) ||
                        it.mood.label.contains(searchQuery, ignoreCase = true)
                }.take(30)
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 12.dp,
            bottom = bottomContentPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // Top Brand Header matching Home_2x.png
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(WavuCobalt, WavuCoral),
                                ),
                            )
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onOpenAnimeMode()
                            }
                            .testTag("home_brand_badge"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Headphones,
                            contentDescription = "Open Anime Mode",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Column {
                        Text(
                            text = greeting,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (sleepTimerRemainingSec != null) {
                        IconButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onOpenSleepTimer()
                            },
                            modifier = Modifier.testTag("home_sleep_timer_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bedtime,
                                contentDescription = stringResource(R.string.cd_sleep_timer),
                                tint = accent,
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            searchFocusRequester.requestFocus()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("home_search_icon_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = stringResource(R.string.home_search_hint),
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
        }

        // White Pill Search Bar matching Home_2x.png
        item(key = "search_pill") {
            Surface(
                shape = RoundedCornerShape(50),
                color = if (isDark) WavuGlassSurface.copy(alpha = 0.85f) else WavuCardWhite,
                shadowElevation = if (isDark) 0.dp else 8.dp,
                border = if (isDark) BorderStroke(1.dp, WavuGlassBorder) else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("home_search_bar"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = stringResource(R.string.home_search_hint),
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onBackground,
                            ),
                            cursorBrush = SolidColor(accent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(searchFocusRequester),
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { searchQuery = "" },
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear search",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }

        // 4 Mood Filter Pills Row matching Home_2x.png
        item(key = "mood_pills") {
            val pills = listOf(
                MoodCategory.CHILL,
                MoodCategory.HYPE,
                MoodCategory.SAD,
                MoodCategory.FOCUS,
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                itemsIndexed(pills, key = { _, m -> "pill_${m.name}" }) { index, mood ->
                    val selected = selectedMoodPill == mood
                    val pillShape = RoundedCornerShape(50)
                    Surface(
                        shape = pillShape,
                        color = if (selected) {
                            Color.Transparent
                        } else if (isDark) {
                            WavuGlassSurface.copy(alpha = 0.85f)
                        } else {
                            WavuCardWhite
                        },
                        shadowElevation = if (isDark) 0.dp else 5.dp,
                        border = if (!selected && isDark) BorderStroke(1.dp, WavuGlassBorder) else null,
                        modifier = Modifier
                            .height(40.dp)
                            .clip(pillShape)
                            .then(
                                if (selected) {
                                    Modifier.background(
                                        Brush.linearGradient(
                                            colors = listOf(WavuCobalt, WavuCoral),
                                        ),
                                    )
                                } else {
                                    Modifier
                                },
                            )
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedMoodPill = mood
                                scope.launch {
                                    moodRowState.animateScrollToItem(index)
                                }
                                if (tracks.any { it.mood == mood }) {
                                    onPlayMood(mood)
                                }
                            }
                            .testTag("mood_pill_${mood.name.lowercase()}"),
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 20.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = mood.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                                color = if (selected && isDark) {
                                    Color.White
                                } else if (selected) {
                                    WavuInk
                                } else {
                                    MaterialTheme.colorScheme.onBackground
                                },
                            )
                        }
                    }
                }
            }
        }

        if (!hasAudioPermission) {
            item(key = "permission_card") {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = stringResource(R.string.permission_audio_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.permission_audio_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onRequestPermission,
                                modifier = Modifier.testTag("grant_audio_permission_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = WavuCobalt),
                            ) {
                                Text(stringResource(R.string.permission_grant_cta))
                            }
                            OutlinedButton(
                                onClick = onImportFiles,
                                modifier = Modifier.testTag("import_audio_button"),
                            ) {
                                Text(stringResource(R.string.import_audio_cta))
                            }
                        }
                    }
                }
            }
        }

        // "Made for your mood" horizontal gradient mix cards matching Home_2x.png
        item(key = "made_for_mood_header") {
            Text(
                text = stringResource(R.string.home_made_for_mood),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        item(key = "made_for_mood_row") {
            LazyRow(
                state = moodRowState,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(moodMixes, key = { it.mood.name }) { mix ->
                    val count = tracks.count { it.mood == mix.mood }
                    MoodMixPosterCard(
                        mix = mix,
                        songCount = count,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            selectedMoodPill = mix.mood
                            onPlayMood(mix.mood)
                        },
                    )
                }
            }
        }

        // Empty state or Recently Played track list matching Home_2x.png
        if (tracks.isEmpty()) {
            item(key = "empty_library") {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LibraryMusic,
                            contentDescription = null,
                            tint = WavuCoral,
                            modifier = Modifier.size(40.dp),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = if (isScanning) "Scanning audio files..." else "No local audio files found yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Import MP3, M4A, FLAC, or WAV files from storage, or create playable synth tracks with synced lyrics.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onCreateDemoPack,
                                modifier = Modifier.testTag("create_demo_pack_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = WavuCoral),
                            ) {
                                Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.load_demo_pack_cta))
                            }
                            OutlinedButton(
                                onClick = onImportFiles,
                                modifier = Modifier.testTag("empty_import_button"),
                            ) {
                                Text(stringResource(R.string.import_audio_cta))
                            }
                        }
                    }
                }
            }
        } else {
            item(key = "recent_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (searchQuery.isBlank()) {
                            stringResource(R.string.home_recently_played)
                        } else {
                            "Matching tracks (${displayedRecentTracks.size})"
                        },
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    if (searchQuery.isBlank() && tracks.isNotEmpty()) {
                        Text(
                            text = "Import",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = WavuCobalt,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onImportFiles)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .testTag("quick_import_button"),
                        )
                    }
                }
            }

            if (displayedRecentTracks.isEmpty()) {
                item(key = "no_search_matches") {
                    Text(
                        text = "No matching tracks for \"$searchQuery\"",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                itemsIndexed(
                    items = displayedRecentTracks,
                    key = { _, item -> "home_track_${item.id}" },
                    contentType = { _, _ -> "home_track_row" },
                ) { _, track ->
                    val playIndex = tracks.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                    HomeCleanTrackRow(
                        track = track,
                        isActive = currentTrack?.id == track.id,
                        isPlaying = isPlaying && currentTrack?.id == track.id,
                        artworkCacheManager = artworkCacheManager,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onPlayTrack(tracks, playIndex)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun MoodMixPosterCard(
    mix: MoodMixStyle,
    songCount: Int,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(162.dp)
            .clip(RoundedCornerShape(26.dp))
            .clickable(onClick = onClick)
            .testTag("mood_card_${mix.mood.name.lowercase()}"),
    ) {
        Box(
            modifier = Modifier
                .size(162.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(mix.gradientStart, mix.gradientEnd),
                    ),
                ),
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = mix.title,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = "${mix.mood.label} mix · $songCount songs",
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun HomeCleanTrackRow(
    track: AudioTrack,
    isActive: Boolean,
    isPlaying: Boolean,
    artworkCacheManager: ArtworkCacheManager,
    onClick: () -> Unit,
) {
    val accent = LocalWavuAccent.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
            .testTag("home_track_item_${track.id}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TrackArtworkImage(
            track = track,
            artworkCacheManager = artworkCacheManager,
            modifier = Modifier.size(54.dp),
            cornerRadius = 15.dp,
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = if (isActive) accent else MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = track.artist,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier.size(48.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isActive && isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow,
                contentDescription = stringResource(R.string.cd_play),
                tint = if (isActive) accent else MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
fun TrackListItem(
    track: AudioTrack,
    isActive: Boolean,
    isPlaying: Boolean,
    artworkCacheManager: ArtworkCacheManager,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = LocalWavuAccent.current
    val isDark = LocalWavuDarkTheme.current
    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag("track_item_${track.id}"),
        cornerRadius = 20.dp,
        tintColor = if (isActive) {
            accent.copy(alpha = if (isDark) 0.18f else 0.10f)
        } else if (isDark) {
            WavuGlassSurface.copy(alpha = 0.62f)
        } else {
            WavuCardWhite.copy(alpha = 0.94f)
        },
        borderColor = if (isActive) {
            accent.copy(alpha = 0.55f)
        } else if (isDark) {
            WavuGlassBorder
        } else {
            WavuCardBorder
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TrackArtworkImage(
                track = track,
                artworkCacheManager = artworkCacheManager,
                modifier = Modifier.size(52.dp),
                cornerRadius = 14.dp,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isActive) accent else MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${track.artist} · ${track.mood.label} · ${track.bpmEstimate} BPM",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                if (isActive && isPlaying) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Text(
                    text = formatDurationMs(track.durationMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
