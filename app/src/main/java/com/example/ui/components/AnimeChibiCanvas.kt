package com.example.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import com.example.domain.model.ProgressBarSkin
import kotlin.math.sin

/**
 * Draws the custom chibi anime runner character wearing headphones.
 * Supports skin theming (Sakura Run, Neon Cyber, Spirit Fox), running stride phase,
 * jump arc while seeking, and beat pulse reaction.
 */
fun DrawScope.drawAnimeChibi(
    center: Offset,
    scale: Float,
    skin: ProgressBarSkin,
    runPhase: Float,
    isPlaying: Boolean,
    jumpOffsetNorm: Float,
    beatPulse: Float,
) {
    val stride = if (isPlaying) sin(runPhase * Math.PI.toFloat() * 2f) else 0f
    val bobY = if (isPlaying) kotlin.math.abs(stride) * -2.2f else 0f
    val jumpY = -jumpOffsetNorm * 14f
    val hairPrimary = Color(skin.hairPrimaryHex)
    val hairSecondary = Color(skin.hairSecondaryHex)
    val outfitColor = Color(skin.outfitHex)
    val glowColor = Color(skin.glowHex)
    val skinTone = Color(0xFFFFE6D5)
    val shoeColor = Color(0xFF2A1B3D)

    withTransform({
        translate(left = center.x, top = center.y + bobY + jumpY)
        scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
    }) {
        // Flowing scarf / tail ribbon
        val scarfWave = stride * 3.5f
        val scarfPath = Path().apply {
            moveTo(-4f, 16f)
            quadraticTo(-20f, 11f + scarfWave, -33f, 21f - scarfWave * 0.5f)
            quadraticTo(-20f, 22f, -6f, 24f)
            close()
        }
        drawPath(scarfPath, color = outfitColor)

        // Flowing twin hair / ponytail behind head
        val hairTopPath = Path().apply {
            moveTo(-9f, -3f)
            quadraticTo(-30f, -9f - scarfWave * 0.6f, -35f, 8f + scarfWave * 0.4f)
            quadraticTo(-24f, 3f, -11f, 7f)
            close()
        }
        drawPath(hairTopPath, color = hairSecondary)

        val hairLowPath = Path().apply {
            moveTo(-9f, 3f)
            quadraticTo(-28f, 9f + scarfWave * 0.5f, -30f, 24f - scarfWave * 0.3f)
            quadraticTo(-19f, 15f, -10f, 11f)
            close()
        }
        drawPath(hairLowPath, color = hairPrimary)

        // Back hair crown
        drawCircle(color = hairSecondary, radius = 14.5f, center = Offset.Zero)

        // Back leg (running stride)
        val backLegSwing = stride * 5.5f
        val backLegPath = Path().apply {
            moveTo(-3f, 25f)
            lineTo(-10f + backLegSwing, 31f - kotlin.math.abs(stride) * 2f)
            lineTo(-8f + backLegSwing, 35f)
        }
        drawPath(
            path = backLegPath,
            color = shoeColor,
            style = Stroke(width = 3.6f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        // Back arm
        drawLine(
            color = skinTone,
            start = Offset(-5f, 18f),
            end = Offset(-12f - stride * 4f, 25f),
            strokeWidth = 3.2f,
            cap = StrokeCap.Round,
        )

        // Hoodie body
        drawRoundRect(
            color = outfitColor,
            topLeft = Offset(-6.5f, 14f),
            size = Size(13f, 14f),
            cornerRadius = CornerRadius(5.5f, 5.5f),
        )
        // Collar highlight
        drawRoundRect(
            color = Color(0xFFFFD9D2),
            topLeft = Offset(-6.5f, 14f),
            size = Size(13f, 4f),
            cornerRadius = CornerRadius(2f, 2f),
        )

        // Front leg
        val frontLegSwing = -stride * 5.5f
        val frontLegPath = Path().apply {
            moveTo(3f, 25f)
            lineTo(9f + frontLegSwing, 29f - kotlin.math.abs(stride) * 2f)
            lineTo(14f + frontLegSwing, 34f)
        }
        drawPath(
            path = frontLegPath,
            color = shoeColor,
            style = Stroke(width = 3.6f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        // Front arm raised happily
        val armPath = Path().apply {
            moveTo(5f, 18f)
            lineTo(12f + stride * 3f, 12f)
            lineTo(16f + stride * 3f, 6f - beatPulse * 2f)
        }
        drawPath(
            path = armPath,
            color = skinTone,
            style = Stroke(width = 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        // Head
        drawCircle(color = skinTone, radius = 12.5f, center = Offset.Zero)

        // Front bangs
        val bangsPath = Path().apply {
            moveTo(-13f, -2f)
            quadraticTo(-12f, -15f, 0f, -15f)
            quadraticTo(12f, -15f, 13f, -2f)
            quadraticTo(8f, -9f, 3f, -8f)
            quadraticTo(0f, -3f, -3f, -8f)
            quadraticTo(-8f, -9f, -13f, -2f)
            close()
        }
        drawPath(bangsPath, color = hairPrimary)

        // Hair shine
        val shinePath = Path().apply {
            moveTo(-7f, -11f)
            quadraticTo(-2f, -13f, 3f, -11f)
        }
        drawPath(
            path = shinePath,
            color = glowColor.copy(alpha = 0.85f),
            style = Stroke(width = 1.3f, cap = StrokeCap.Round),
        )

        // Spirit Fox skin adds glowing fox ears on the headband
        if (skin == ProgressBarSkin.SPIRIT_FOX) {
            val leftEar = Path().apply {
                moveTo(-11f, -11f)
                lineTo(-14f, -23f)
                lineTo(-4f, -15f)
                close()
            }
            val rightEar = Path().apply {
                moveTo(11f, -11f)
                lineTo(14f, -23f)
                lineTo(4f, -15f)
                close()
            }
            drawPath(leftEar, color = outfitColor)
            drawPath(rightEar, color = outfitColor)
        }

        // Headphone arc
        val bandPath = Path().apply {
            moveTo(-14f, -3f)
            quadraticTo(0f, -23f, 14f, -3f)
        }
        drawPath(
            path = bandPath,
            color = outfitColor,
            style = Stroke(width = 2.4f, cap = StrokeCap.Round),
        )

        // Headphone earcups (glow subtly with beat)
        if (beatPulse > 0.08f) {
            drawCircle(
                color = glowColor.copy(alpha = (beatPulse * 0.45f).coerceAtMost(0.55f)),
                radius = 6.5f,
                center = Offset(-14f, 1.5f),
            )
            drawCircle(
                color = glowColor.copy(alpha = (beatPulse * 0.45f).coerceAtMost(0.55f)),
                radius = 6.5f,
                center = Offset(14f, 1.5f),
            )
        }
        drawRoundRect(
            color = outfitColor,
            topLeft = Offset(-16.5f, -3f),
            size = Size(5f, 9f),
            cornerRadius = CornerRadius(2.5f, 2.5f),
        )
        drawRoundRect(
            color = outfitColor,
            topLeft = Offset(11.5f, -3f),
            size = Size(5f, 9f),
            cornerRadius = CornerRadius(2.5f, 2.5f),
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.72f),
            topLeft = Offset(-15f, -1f),
            size = Size(1.5f, 5f),
            cornerRadius = CornerRadius(0.75f, 0.75f),
        )

        // Anime eyes
        for (eyeX in listOf(-5f, 5f)) {
            drawOval(
                color = Color.White,
                topLeft = Offset(eyeX - 3.2f, -2f),
                size = Size(6.4f, 8f),
            )
            drawOval(
                color = outfitColor,
                topLeft = Offset(eyeX - 2.4f, -0.7f),
                size = Size(4.8f, 6.6f),
            )
            drawOval(
                color = shoeColor,
                topLeft = Offset(eyeX - 1.3f, 1.1f),
                size = Size(2.6f, 3.8f),
            )
            drawCircle(
                color = Color.White,
                radius = 1.0f,
                center = Offset(eyeX - 1f, 1f),
            )
        }

        // Neon Cyber visor highlight
        if (skin == ProgressBarSkin.NEON_CYBER) {
            drawRoundRect(
                color = Color(0x4400E5FF),
                topLeft = Offset(-10f, -2.5f),
                size = Size(20f, 7.5f),
                cornerRadius = CornerRadius(3.5f, 3.5f),
            )
        }

        // Blush cheeks
        drawOval(
            color = Color(0xFFFFA99B).copy(alpha = 0.75f),
            topLeft = Offset(-10.5f, 6.3f),
            size = Size(4f, 2.4f),
        )
        drawOval(
            color = Color(0xFFFFA99B).copy(alpha = 0.75f),
            topLeft = Offset(6.5f, 6.3f),
            size = Size(4f, 2.4f),
        )

        // Smile
        val smilePath = Path().apply {
            moveTo(-2f, 8.5f)
            quadraticTo(0f, 11.5f, 2f, 8.5f)
            close()
        }
        drawPath(smilePath, color = Color(0xFFC2185B))
    }
}
