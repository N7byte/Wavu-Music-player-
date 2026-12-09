package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ArtworkCacheManager
import com.example.domain.model.AudioTrack
import com.example.ui.theme.LocalWavuDarkTheme
import com.example.ui.theme.WavuCardBorder
import com.example.ui.theme.WavuCardWhite
import com.example.ui.theme.WavuCobalt
import com.example.ui.theme.WavuCoral
import com.example.ui.theme.WavuGlassBorder
import com.example.ui.theme.WavuGlassSurface

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    tintColor: Color? = null,
    borderColor: Color? = null,
    shadowElevation: Dp? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val isDark = LocalWavuDarkTheme.current
    val resolvedTint = tintColor ?: if (isDark) {
        WavuGlassSurface.copy(alpha = 0.72f)
    } else {
        WavuCardWhite.copy(alpha = 0.94f)
    }
    val resolvedBorder = borderColor ?: if (isDark) WavuGlassBorder else WavuCardBorder
    val resolvedShadow = shadowElevation ?: if (isDark) 0.dp else 4.dp

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(cornerRadius),
        color = resolvedTint,
        border = BorderStroke(1.dp, resolvedBorder),
        shadowElevation = resolvedShadow,
        tonalElevation = 0.dp,
    ) {
        androidx.compose.foundation.layout.Column(content = content)
    }
}

/**
 * Cached album artwork loader with blur-shimmer placeholder, smooth fade-in,
 * and automatic deterministic gradient cover generation from song title when artwork is absent.
 */
@Composable
fun TrackArtworkImage(
    track: AudioTrack?,
    artworkCacheManager: ArtworkCacheManager,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
) {
    var bitmap by remember(track?.id, track?.albumId) { mutableStateOf<Bitmap?>(null) }
    var loaded by remember(track?.id, track?.albumId) { mutableStateOf(false) }

    LaunchedEffect(track?.id, track?.albumId) {
        loaded = false
        bitmap = if (track != null) artworkCacheManager.loadArtworkBitmap(track) else null
        loaded = true
    }

    val palette = remember(track?.title) {
        ArtworkCacheManager.titleGradientColors(track?.title ?: "Wavu")
    }

    val shimmerTransition = rememberInfiniteTransition(label = "art_shimmer")
    val shimmerOffset by shimmerTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "shimmer_alpha",
    )

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(
                Brush.linearGradient(
                    colors = listOf(palette.start, palette.end),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Crossfade(
            targetState = Pair(loaded, bitmap),
            animationSpec = tween(260),
            label = "art_fade",
        ) { (isLoaded, bmp) ->
            when {
                !isLoaded -> {
                    // Blur-hash inspired soft shimmer placeholder
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        palette.accent.copy(alpha = 0.45f + shimmerOffset * 0.25f),
                                        palette.end.copy(alpha = 0.85f),
                                    ),
                                ),
                            ),
                    )
                }
                bmp != null -> {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = stringResource(R.string.cd_album_art),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                else -> {
                    // Procedural title-based gradient cover + decorative sound wave & monogram
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(palette.start, palette.end),
                                ),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.16f),
                                radius = size.minDimension * 0.38f,
                                center = Offset(size.width * 0.78f, size.height * 0.24f),
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = 0.10f),
                                radius = size.minDimension * 0.26f,
                                center = Offset(size.width * 0.22f, size.height * 0.80f),
                            )
                        }
                        val initial = track?.title?.firstOrNull()?.uppercaseChar()?.toString() ?: "W"
                        Text(
                            text = initial,
                            color = Color.White.copy(alpha = 0.92f),
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(4.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Vector-style minimal headphone with sound-wave forming anime fox/cat ears.
 */
@Composable
fun WavuBrandMark(
    modifier: Modifier = Modifier,
    primaryColor: Color = WavuCoral,
    secondaryColor: Color = WavuCobalt,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeW = (w * 0.085f).coerceAtLeast(2f)

        // Outer headphone band with fox-ear wave peaks
        val outerPath = Path().apply {
            moveTo(w * 0.16f, h * 0.58f)
            quadraticTo(w * 0.16f, h * 0.34f, w * 0.24f, h * 0.22f)
            lineTo(w * 0.28f, h * 0.10f) // left fox ear tip
            lineTo(w * 0.40f, h * 0.22f)
            quadraticTo(w * 0.50f, h * 0.17f, w * 0.60f, h * 0.22f)
            lineTo(w * 0.72f, h * 0.10f) // right fox ear tip
            lineTo(w * 0.76f, h * 0.22f)
            quadraticTo(w * 0.84f, h * 0.34f, w * 0.84f, h * 0.58f)
        }
        drawPath(
            path = outerPath,
            color = primaryColor,
            style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        // Inner sound-wave arch
        val innerWave = Path().apply {
            moveTo(w * 0.28f, h * 0.56f)
            quadraticTo(w * 0.30f, h * 0.32f, w * 0.50f, h * 0.32f)
            quadraticTo(w * 0.70f, h * 0.32f, w * 0.72f, h * 0.56f)
        }
        drawPath(
            path = innerWave,
            color = secondaryColor,
            style = Stroke(width = strokeW * 0.82f, cap = StrokeCap.Round),
        )

        // Left & right earcups
        drawRoundRect(
            color = primaryColor,
            topLeft = Offset(w * 0.11f, h * 0.52f),
            size = Size(w * 0.16f, h * 0.32f),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
        )
        drawRoundRect(
            color = secondaryColor,
            topLeft = Offset(w * 0.73f, h * 0.52f),
            size = Size(w * 0.16f, h * 0.32f),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
        )
    }
}
