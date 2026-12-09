package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.unit.dp
import com.example.domain.model.ProgressBarSkin
import kotlinx.coroutines.launch
import kotlin.math.sin

/**
 * Signature Anime-Style Custom Painter Seekbar:
 * - Animated chibi character running along the progress track
 * - Stops smoothly when paused, performs a spring jump when seeking
 * - Sakura petals / cyber speed streaks / fox-fire wisps trailing behind
 * - Glowing track pulsing with live beat amplitude
 */
@Composable
fun AnimeProgressBar(
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    beatPulse: Float,
    skin: ProgressBarSkin,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier,
    lightTrackInk: Boolean = false,
) {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val safeDuration = durationMs.coerceAtLeast(1L)
    val playbackFraction = (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    val displayedFraction = if (isDragging) dragFraction else playbackFraction

    // Continuous running phase when playing
    val infiniteTransition = rememberInfiniteTransition(label = "chibi_run")
    val runCycle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 560, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "run_cycle",
    )

    // Spring jump animation when user seeks
    val jumpAnim = remember { Animatable(0f) }
    val triggerJump: () -> Unit = {
        scope.launch {
            jumpAnim.snapTo(1f)
            jumpAnim.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
        }
    }

    val trackBgColor = if (lightTrackInk) Color(0x1F1B2540) else Color.White.copy(alpha = 0.16f)
    val dotColor = if (lightTrackInk) Color(0x401B2540) else Color.White.copy(alpha = 0.30f)
    val labelColor = if (lightTrackInk) Color(0xFF5A6785) else MaterialTheme.colorScheme.onSurfaceVariant

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(74.dp)
                .testTag("anime_seekbar")
                .pointerInput(safeDuration) {
                    detectTapGestures { offset ->
                        val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        triggerJump()
                        onSeekTo((frac * safeDuration).toLong())
                    }
                }
                .pointerInput(safeDuration) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            dragFraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            triggerJump()
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            dragFraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        },
                        onDragEnd = {
                            isDragging = false
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSeekTo((dragFraction * safeDuration).toLong())
                        },
                        onDragCancel = {
                            isDragging = false
                        },
                    )
                },
        ) {
            val densityScale = size.height / 74f
            val hPad = 16f * densityScale
            val trackLeft = hPad
            val trackRight = (size.width - hPad).coerceAtLeast(trackLeft + 1f)
            val trackWidth = trackRight - trackLeft
            val trackY = size.height - 16f * densityScale
            val activeX = trackLeft + trackWidth * displayedFraction
            val barThickness = (7.5f + beatPulse * 3.5f) * densityScale

            val startColor = Color(skin.startHex)
            val endColor = Color(skin.endHex)
            val glowColor = Color(skin.glowHex)

            // Base inactive track
            drawRoundRect(
                color = trackBgColor,
                topLeft = Offset(trackLeft, trackY - barThickness / 2f),
                size = Size(trackWidth, barThickness),
                cornerRadius = CornerRadius(barThickness / 2f, barThickness / 2f),
            )

            // Dotted trail markers ahead of runner
            var dotX = activeX + 22f * densityScale
            val dotStep = 22f * densityScale
            while (dotX < trackRight - 4f * densityScale) {
                drawCircle(
                    color = dotColor,
                    radius = 1.4f * densityScale,
                    center = Offset(dotX, trackY),
                )
                dotX += dotStep
            }

            // Beat-pulsing glow under active bar
            val glowThickness = barThickness + (8f + beatPulse * 12f) * densityScale
            if (activeX > trackLeft + 2f) {
                drawRoundRect(
                    color = glowColor.copy(alpha = (0.28f + beatPulse * 0.42f).coerceIn(0f, 0.72f)),
                    topLeft = Offset(trackLeft, trackY - glowThickness / 2f),
                    size = Size((activeX - trackLeft).coerceAtLeast(1f), glowThickness),
                    cornerRadius = CornerRadius(glowThickness / 2f, glowThickness / 2f),
                )
            }

            // Active gradient track
            if (activeX > trackLeft + 2f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(startColor, endColor),
                        startX = trackLeft,
                        endX = activeX,
                    ),
                    topLeft = Offset(trackLeft, trackY - barThickness / 2f),
                    size = Size((activeX - trackLeft).coerceAtLeast(1f), barThickness),
                    cornerRadius = CornerRadius(barThickness / 2f, barThickness / 2f),
                )
            }

            // Speed lines & skin-specific particle trail behind character
            if (isPlaying || displayedFraction > 0.05f) {
                val speedAlpha = if (isPlaying) 0.50f else 0.20f
                for (lineIdx in 0..2) {
                    val ly = trackY - (26f + lineIdx * 8f) * densityScale
                    val lxStart = (activeX - (36f + lineIdx * 4f) * densityScale).coerceAtLeast(trackLeft)
                    val lxEnd = (activeX - (18f + lineIdx * 3f) * densityScale).coerceAtLeast(trackLeft)
                    if (lxEnd > lxStart) {
                        drawLine(
                            color = startColor.copy(alpha = speedAlpha),
                            start = Offset(lxStart, ly),
                            end = Offset(lxEnd, ly),
                            strokeWidth = 2f * densityScale,
                            cap = StrokeCap.Round,
                        )
                    }
                }

                // Trailing petals / cyber sparks / spirit wisps
                for (i in 1..5) {
                    val px = activeX - (i * 19f + 22f) * densityScale
                    if (px > trackLeft) {
                        val drift = sin((runCycle + i * 0.23f) * Math.PI.toFloat() * 2f) * 6f * densityScale
                        val py = trackY - (24f + (i % 2) * 10f) * densityScale + drift
                        val alpha = (0.85f - i * 0.14f).coerceAtLeast(0.18f)
                        when (skin) {
                            ProgressBarSkin.SAKURA_RUN -> {
                                withTransform({
                                    translate(px, py)
                                    rotate(if (i % 2 == 0) 28f else -24f, pivot = Offset.Zero)
                                }) {
                                    drawOval(
                                        color = glowColor.copy(alpha = alpha),
                                        topLeft = Offset(-4.5f * densityScale, -2.5f * densityScale),
                                        size = Size(9f * densityScale, 5f * densityScale),
                                    )
                                }
                            }
                            ProgressBarSkin.NEON_CYBER -> {
                                drawRoundRect(
                                    color = glowColor.copy(alpha = alpha),
                                    topLeft = Offset(px - 6f * densityScale, py - 1.5f * densityScale),
                                    size = Size(12f * densityScale, 3f * densityScale),
                                    cornerRadius = CornerRadius(2f, 2f),
                                )
                            }
                            ProgressBarSkin.SPIRIT_FOX -> {
                                drawCircle(
                                    color = glowColor.copy(alpha = alpha * 0.55f),
                                    radius = 5.5f * densityScale,
                                    center = Offset(px, py),
                                )
                                drawCircle(
                                    color = Color.White.copy(alpha = alpha),
                                    radius = 2.4f * densityScale,
                                    center = Offset(px, py),
                                )
                            }
                        }
                    }
                }
            }

            // Progress orb thumb
            drawCircle(
                color = endColor.copy(alpha = 0.36f + beatPulse * 0.25f),
                radius = (12.5f + beatPulse * 3f) * densityScale,
                center = Offset(activeX, trackY),
            )
            drawCircle(
                color = Color.White,
                radius = 6.5f * densityScale,
                center = Offset(activeX, trackY),
            )

            // Chibi character running right above the progress orb
            drawAnimeChibi(
                center = Offset(activeX, trackY - 35f * densityScale),
                scale = 0.88f * densityScale,
                skin = skin,
                runPhase = runCycle,
                isPlaying = isPlaying,
                jumpOffsetNorm = jumpAnim.value,
                beatPulse = beatPulse,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val shownMs = if (isDragging) (dragFraction * safeDuration).toLong() else positionMs
            Text(
                text = formatDurationMs(shownMs),
                style = MaterialTheme.typography.labelSmall,
                color = labelColor,
            )
            Text(
                text = formatDurationMs(durationMs),
                style = MaterialTheme.typography.labelSmall,
                color = labelColor,
            )
        }
    }
}

fun formatDurationMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "%d:%02d".format(mins, secs)
}
