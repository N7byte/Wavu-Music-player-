package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.AudioTrack
import com.example.domain.model.LrcLine
import com.example.domain.model.LrcParser
import com.example.domain.model.ProgressBarSkin
import com.example.domain.model.SpectrumSnapshot
import com.example.ui.components.AnimeProgressBar
import com.example.ui.components.drawAnimeChibi
import com.example.ui.components.formatDurationMs
import com.example.ui.theme.AnimeDayInk
import com.example.ui.theme.AnimeDayMuted
import com.example.ui.theme.AnimeDaySkyBottom
import com.example.ui.theme.AnimeDaySkyTop
import com.example.ui.theme.LocalWavuDarkTheme
import com.example.ui.theme.WavuDarkBg
import com.example.ui.theme.WavuDarkBgElevated
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnimeModeScreen(
    currentTrack: AudioTrack?,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    spectrum: SpectrumSnapshot,
    selectedSkin: ProgressBarSkin,
    daylightStage: Boolean,
    sleepTimerRemainingSec: Int?,
    onBack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSelectSkin: (ProgressBarSkin) -> Unit,
    onSharePoster: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    bottomContentPadding: Dp,
) {
    val haptics = LocalHapticFeedback.current
    val isDarkTheme = LocalWavuDarkTheme.current
    val useDaylight = daylightStage && !isDarkTheme
    var showFullLyricsSheet by remember { mutableStateOf(false) }
    var horizontalDragAccum by remember { mutableFloatStateOf(0f) }

    val stageBgBrush = if (useDaylight) {
        Brush.verticalGradient(
            colors = listOf(AnimeDaySkyTop, AnimeDaySkyBottom),
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(WavuDarkBgElevated, WavuDarkBg),
        )
    }
    val inkColor = if (useDaylight) AnimeDayInk else Color(0xFFF7FAFF)
    val mutedColor = if (useDaylight) AnimeDayMuted else Color(0xFF93A5C9)

    val defaultDemoLyrics = remember {
        listOf(
            LrcLine(0L, "When the petals fall tonight"),
            LrcLine(4_000L, "Hold my hand, I will not leave"),
            LrcLine(8_000L, "Under the silver moon"),
        )
    }
    val lyrics = currentTrack?.lrcLyrics?.takeIf { it.isNotEmpty() } ?: defaultDemoLyrics
    val activeIdx = remember(lyrics, positionMs) {
        LrcParser.activeLineIndex(lyrics, positionMs)
    }
    val prevLine = lyrics.getOrNull(activeIdx - 1)?.text ?: " "
    val activeLine = lyrics.getOrNull(activeIdx)?.text ?: (currentTrack?.title ?: "Tap stage to play")
    val nextLine = lyrics.getOrNull(activeIdx + 1)?.text ?: " "

    val infiniteTransition = rememberInfiniteTransition(label = "anime_stage")
    val stagePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "stage_phase",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(stageBgBrush)
            .verticalScroll(rememberScrollState())
            .padding(
                start = 22.dp,
                end = 22.dp,
                top = 12.dp,
                bottom = bottomContentPadding,
            ),
    ) {
        // Header bar matching Anime_Mode_2x.png
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("anime_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = inkColor,
                    modifier = Modifier.size(28.dp),
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.anime_mode_header),
                    style = MaterialTheme.typography.labelMedium.copy(
                        letterSpacing = 2.2.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = mutedColor,
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (sleepTimerRemainingSec != null) {
                    IconButton(
                        onClick = onOpenSleepTimer,
                        modifier = Modifier.size(44.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bedtime,
                            contentDescription = stringResource(R.string.cd_sleep_timer),
                            tint = Color(selectedSkin.endHex),
                        )
                    }
                }
                IconButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSharePoster()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("anime_share_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = stringResource(R.string.cd_share_card),
                        tint = inkColor,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 300dp Rounded Interactive Anime Stage Card (tap Play/Pause, swipe Next/Prev)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(296.dp)
                .clip(RoundedCornerShape(32.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(selectedSkin.endHex).copy(alpha = 0.72f),
                            Color(selectedSkin.startHex),
                        ),
                    ),
                )
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragEnd = { horizontalDragAccum = 0f },
                        onHorizontalDrag = { _, dragAmount ->
                            horizontalDragAccum += dragAmount
                            if (horizontalDragAccum < -120f) {
                                horizontalDragAccum = 0f
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onNext()
                            } else if (horizontalDragAccum > 120f) {
                                horizontalDragAccum = 0f
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onPrevious()
                            }
                        },
                    )
                }
                .clickable {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onTogglePlayPause()
                }
                .testTag("anime_play_pause_button"),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height

                // Sun / Moon orb
                drawCircle(
                    color = Color(0xFFFFF1EC).copy(alpha = 0.85f),
                    radius = w * 0.115f,
                    center = Offset(w * 0.78f, h * 0.22f),
                )
                // Soft center halo pulsing with beat
                drawCircle(
                    color = Color.White.copy(alpha = 0.14f + spectrum.beatPulse * 0.12f),
                    radius = w * (0.29f + spectrum.beatPulse * 0.04f),
                    center = Offset(w * 0.50f, h * 0.46f),
                )

                // Drifting petals / cyber sparks / spirit orbs
                val petalSpots = listOf(
                    Offset(0.12f, 0.17f) to 30f,
                    Offset(0.88f, 0.50f) to -25f,
                    Offset(0.20f, 0.43f) to 12f,
                    Offset(0.90f, 0.14f) to 48f,
                )
                petalSpots.forEachIndexed { i, (pt, rot) ->
                    val dy = sin((stagePhase + i * 0.27f) * Math.PI.toFloat() * 2f) * 10f
                    withTransform({
                        translate(w * pt.x, h * pt.y + dy)
                        rotate(rot, Offset.Zero)
                    }) {
                        drawOval(
                            color = Color.White.copy(alpha = 0.70f),
                            topLeft = Offset(-9f, -5f),
                            size = Size(18f, 10f),
                        )
                    }
                }

                // Floating music notes
                for ((nx, ny) in listOf(0.12f to 0.37f, 0.85f to 0.76f)) {
                    val bounce = sin((stagePhase + nx) * Math.PI.toFloat() * 2f) * 6f
                    val bx = w * nx
                    val by = h * ny + bounce
                    drawLine(
                        color = Color.White,
                        start = Offset(bx, by),
                        end = Offset(bx, by - 24f),
                        strokeWidth = 3.5f,
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = Color.White,
                        start = Offset(bx, by - 24f),
                        end = Offset(bx + 15f, by - 28f),
                        strokeWidth = 3.5f,
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = Color.White,
                        start = Offset(bx + 15f, by - 28f),
                        end = Offset(bx + 15f, by - 4f),
                        strokeWidth = 3.5f,
                        cap = StrokeCap.Round,
                    )
                    drawCircle(Color.White, radius = 5.5f, center = Offset(bx - 4f, by))
                    drawCircle(Color.White, radius = 5.5f, center = Offset(bx + 11f, by - 4f))
                }

                // 18-bar amplitude visualizer along the bottom edge
                val barCount = spectrum.bands.size.coerceAtLeast(18)
                val barSlot = w / (barCount + 1)
                val barW = (barSlot * 0.54f).coerceAtLeast(6f)
                val maxBarH = h * 0.28f
                for (i in 0 until barCount) {
                    val level = if (isPlaying) spectrum.bands.getOrElse(i) { 0.15f } else 0.10f
                    val barH = (maxBarH * level).coerceAtLeast(12f)
                    val bx = barSlot * (i + 0.72f)
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.White.copy(alpha = 0.80f), Color(selectedSkin.endHex).copy(alpha = 0.55f)),
                            startY = h - barH,
                            endY = h,
                        ),
                        topLeft = Offset(bx, h - barH),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                    )
                }

                // Large animated anime chibi reacting to the music
                drawAnimeChibi(
                    center = Offset(w * 0.50f, h * 0.34f),
                    scale = (h / 300f) * 3.9f,
                    skin = selectedSkin,
                    runPhase = stagePhase,
                    isPlaying = isPlaying,
                    jumpOffsetNorm = spectrum.beatPulse * 0.45f,
                    beatPulse = spectrum.beatPulse,
                )
            }

            // Discreet paused badge so tapping stage to Play/Pause is discoverable
            androidx.compose.animation.AnimatedVisibility(
                visible = !isPlaying && currentTrack != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(14.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.24f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(R.string.cd_play),
                            tint = Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Tap stage",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Synced Lyrics (LRC) block matching Anime_Mode_2x.png
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable { showFullLyricsSheet = true }
                .padding(vertical = 6.dp)
                .testTag("anime_lyrics_block"),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = prevLine,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                color = mutedColor,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(3.dp))
            AnimatedContent(targetState = activeLine, label = "active_lrc") { line ->
                Text(
                    text = line,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = inkColor,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = nextLine,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                color = mutedColor,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Signature Anime-Style Progress Bar
        AnimeProgressBar(
            positionMs = positionMs,
            durationMs = durationMs,
            isPlaying = isPlaying,
            beatPulse = spectrum.beatPulse,
            skin = selectedSkin,
            onSeekTo = onSeekTo,
            lightTrackInk = useDaylight,
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Progress Bar Skins picker right below seekbar matching Anime_Mode_2x.png
        Text(
            text = stringResource(R.string.progress_skins_label),
            style = MaterialTheme.typography.labelMedium,
            color = mutedColor,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ProgressBarSkin.entries.forEach { skin ->
                val selected = skin == selectedSkin
                val cardGradient = when (skin) {
                    ProgressBarSkin.SAKURA_RUN -> Brush.linearGradient(listOf(Color(0xFFFF7A66), Color(0xFFFF9A62)))
                    ProgressBarSkin.NEON_CYBER -> Brush.linearGradient(listOf(Color(0xFF00C2FF), Color(0xFF4C8DFF)))
                    ProgressBarSkin.SPIRIT_FOX -> Brush.linearGradient(listOf(Color(0xFFFFB86B), Color(0xFFFF7A66)))
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(72.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(cardGradient)
                        .then(
                            if (selected) {
                                Modifier.border(2.dp, inkColor, RoundedCornerShape(20.dp))
                            } else {
                                Modifier
                            },
                        )
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectSkin(skin)
                        }
                        .padding(10.dp)
                        .testTag("skin_card_${skin.id}"),
                    contentAlignment = Alignment.BottomStart,
                ) {
                    Text(
                        text = skin.displayName,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = AnimeDayInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }

    if (showFullLyricsSheet) {
        ModalBottomSheet(onDismissRequest = { showFullLyricsSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
            ) {
                Text(
                    text = "Synced Lyrics (Tap line to jump)",
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    itemsIndexed(lyrics, key = { idx, line -> "${idx}_${line.timestampMs}" }) { idx, line ->
                        val isCurrent = idx == activeIdx
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onSeekTo(line.timestampMs)
                                    showFullLyricsSheet = false
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = formatDurationMs(line.timestampMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(46.dp),
                            )
                            Text(
                                text = line.text,
                                style = if (isCurrent) {
                                    MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                } else {
                                    MaterialTheme.typography.bodyLarge
                                },
                                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
