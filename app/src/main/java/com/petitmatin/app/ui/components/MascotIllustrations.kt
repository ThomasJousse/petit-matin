package com.petitmatin.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class SunMood {
    SLEEPY,
    CHEERFUL,
    CELEBRATING,
}

/**
 * Petite mascotte « Petit Soleil » en vectoriel minimaliste et mignon.
 */
@Composable
fun LittleSunMascot(
    mood: SunMood,
    size: Dp = 88.dp,
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "sun_breathing")
    val bob by infinite.animateFloat(
        initialValue = -2.5f,
        targetValue = 2.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "sun_bob",
    )
    val rayPulse by infinite.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "ray_pulse",
    )

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val center = Offset(w * 0.5f, h * 0.46f + bob)
        val sunRadius = w * 0.25f

        val sunColor = Color(0xFFF6B56A)
        val haloColor = Color(0x33F6B56A)
        val rayColor = Color(0xFFF2AA6B)
        val faceColor = Color(0xFF5A3B2B)
        val cheekColor = Color(0x99E5836B)
        val cloudColor = Color(0xFFFFFDF9)
        val cloudShadow = Color(0xFFF3E4D5)

        // Soft ambient halo
        drawCircle(
            color = haloColor,
            radius = sunRadius * 1.38f * rayPulse,
            center = center,
        )

        // Gentle sun rays
        val rayCount = if (mood == SunMood.CELEBRATING) 10 else 8
        val rayInner = sunRadius * 1.18f
        val rayOuter = sunRadius * (if (mood == SunMood.CELEBRATING) 1.54f else 1.40f) * rayPulse
        for (i in 0 until rayCount) {
            val angle = (i * (360f / rayCount) - 90f) * (PI / 180.0)
            // Keep lower rays tucked behind cloud for SLEEPY mood
            if (mood == SunMood.SLEEPY && sin(angle) > 0.35) continue
            val start = Offset(
                x = center.x + (cos(angle) * rayInner).toFloat(),
                y = center.y + (sin(angle) * rayInner).toFloat(),
            )
            val end = Offset(
                x = center.x + (cos(angle) * rayOuter).toFloat(),
                y = center.y + (sin(angle) * rayOuter).toFloat(),
            )
            drawLine(
                color = rayColor,
                start = start,
                end = end,
                strokeWidth = w * 0.036f,
                cap = StrokeCap.Round,
            )
        }

        // Main sun circle
        drawCircle(
            color = sunColor,
            radius = sunRadius,
            center = center,
        )

        // Rosy cheeks
        val cheekOffsetX = sunRadius * 0.48f
        val cheekOffsetY = sunRadius * 0.14f
        drawOval(
            color = cheekColor,
            topLeft = Offset(center.x - cheekOffsetX - sunRadius * 0.16f, center.y + cheekOffsetY),
            size = Size(sunRadius * 0.30f, sunRadius * 0.18f),
        )
        drawOval(
            color = cheekColor,
            topLeft = Offset(center.x + cheekOffsetX - sunRadius * 0.14f, center.y + cheekOffsetY),
            size = Size(sunRadius * 0.30f, sunRadius * 0.18f),
        )

        val eyeX = sunRadius * 0.32f
        val eyeY = center.y - sunRadius * 0.06f
        val strokeW = w * 0.024f

        when (mood) {
            SunMood.SLEEPY -> {
                // Cute soft curved closed eyes (happy waking up)
                val leftEye = Path().apply {
                    moveTo(center.x - eyeX - sunRadius * 0.12f, eyeY)
                    quadraticTo(center.x - eyeX, eyeY + sunRadius * 0.13f, center.x - eyeX + sunRadius * 0.12f, eyeY)
                }
                val rightEye = Path().apply {
                    moveTo(center.x + eyeX - sunRadius * 0.12f, eyeY)
                    quadraticTo(center.x + eyeX, eyeY + sunRadius * 0.13f, center.x + eyeX + sunRadius * 0.12f, eyeY)
                }
                drawPath(leftEye, faceColor, style = Stroke(width = strokeW, cap = StrokeCap.Round))
                drawPath(rightEye, faceColor, style = Stroke(width = strokeW, cap = StrokeCap.Round))
            }

            SunMood.CHEERFUL -> {
                drawCircle(faceColor, radius = sunRadius * 0.10f, center = Offset(center.x - eyeX, eyeY))
                drawCircle(faceColor, radius = sunRadius * 0.10f, center = Offset(center.x + eyeX, eyeY))
                // Tiny sparkle in eyes
                drawCircle(Color.White, radius = sunRadius * 0.032f, center = Offset(center.x - eyeX - 1.5f, eyeY - 1.5f))
                drawCircle(Color.White, radius = sunRadius * 0.032f, center = Offset(center.x + eyeX - 1.5f, eyeY - 1.5f))
            }

            SunMood.CELEBRATING -> {
                // Happy arched smiling eyes ^_^
                val leftEye = Path().apply {
                    moveTo(center.x - eyeX - sunRadius * 0.13f, eyeY + sunRadius * 0.04f)
                    quadraticTo(center.x - eyeX, eyeY - sunRadius * 0.14f, center.x - eyeX + sunRadius * 0.13f, eyeY + sunRadius * 0.04f)
                }
                val rightEye = Path().apply {
                    moveTo(center.x + eyeX - sunRadius * 0.13f, eyeY + sunRadius * 0.04f)
                    quadraticTo(center.x + eyeX, eyeY - sunRadius * 0.14f, center.x + eyeX + sunRadius * 0.13f, eyeY + sunRadius * 0.04f)
                }
                drawPath(leftEye, faceColor, style = Stroke(width = strokeW, cap = StrokeCap.Round))
                drawPath(rightEye, faceColor, style = Stroke(width = strokeW, cap = StrokeCap.Round))

                // Soft decorative sparkles around
                val sparkleColor = Color(0xFFE7AF5B)
                drawCircle(sparkleColor, radius = w * 0.025f, center = Offset(w * 0.16f, h * 0.24f - bob))
                drawCircle(Color(0xFF8BB8A2), radius = w * 0.022f, center = Offset(w * 0.85f, h * 0.22f + bob))
                drawCircle(Color(0xFFE58B73), radius = w * 0.02f, center = Offset(w * 0.82f, h * 0.72f - bob))
            }
        }

        // Cute gentle smile
        val smileY = center.y + sunRadius * 0.20f
        val smilePath = Path().apply {
            moveTo(center.x - sunRadius * 0.18f, smileY)
            quadraticTo(center.x, smileY + sunRadius * 0.20f, center.x + sunRadius * 0.18f, smileY)
        }
        drawPath(smilePath, faceColor, style = Stroke(width = strokeW, cap = StrokeCap.Round))

        // Puffy little cloud resting below for SLEEPY and CHEERFUL
        if (mood == SunMood.SLEEPY || mood == SunMood.CHEERFUL) {
            val cloudY = h * 0.72f
            val r1 = w * 0.11f
            val r2 = w * 0.14f
            val r3 = w * 0.105f
            // Subtle shadow
            drawCircle(cloudShadow, radius = r1, center = Offset(w * 0.34f, cloudY + 2.5f))
            drawCircle(cloudShadow, radius = r2, center = Offset(w * 0.50f, cloudY - r1 * 0.25f + 2.5f))
            drawCircle(cloudShadow, radius = r3, center = Offset(w * 0.66f, cloudY + 2.5f))
            // Crisp white puff
            drawCircle(cloudColor, radius = r1, center = Offset(w * 0.34f, cloudY))
            drawCircle(cloudColor, radius = r2, center = Offset(w * 0.50f, cloudY - r1 * 0.25f))
            drawCircle(cloudColor, radius = r3, center = Offset(w * 0.66f, cloudY))
            drawRect(
                color = cloudColor,
                topLeft = Offset(w * 0.34f, cloudY - r1 * 0.1f),
                size = Size(w * 0.32f, r1 * 1.1f),
            )
        }
    }
}
