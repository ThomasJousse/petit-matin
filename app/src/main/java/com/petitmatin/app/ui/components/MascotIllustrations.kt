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
 * Mascotte évolutive de Cocon : Petit Soleil en journée, Petite Lune souriante le soir.
 */
@Composable
fun CoconMascot(
    mood: SunMood,
    isEvening: Boolean = false,
    size: Dp = 88.dp,
    modifier: Modifier = Modifier,
) {
    if (isEvening) {
        LittleMoonMascot(mood = mood, size = size, modifier = modifier)
    } else {
        LittleSunMascot(mood = mood, size = size, modifier = modifier)
    }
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

        drawCircle(
            color = haloColor,
            radius = sunRadius * 1.38f * rayPulse,
            center = center,
        )

        val rayCount = if (mood == SunMood.CELEBRATING) 10 else 8
        val rayInner = sunRadius * 1.18f
        val rayOuter = sunRadius * (if (mood == SunMood.CELEBRATING) 1.54f else 1.40f) * rayPulse
        for (i in 0 until rayCount) {
            val angle = (i * (360f / rayCount) - 90f) * (PI / 180.0)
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

        drawCircle(
            color = sunColor,
            radius = sunRadius,
            center = center,
        )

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
                drawCircle(Color.White, radius = sunRadius * 0.032f, center = Offset(center.x - eyeX - 1.5f, eyeY - 1.5f))
                drawCircle(Color.White, radius = sunRadius * 0.032f, center = Offset(center.x + eyeX - 1.5f, eyeY - 1.5f))
            }

            SunMood.CELEBRATING -> {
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

                drawCircle(Color(0xFFE7AF5B), radius = w * 0.025f, center = Offset(w * 0.16f, h * 0.24f - bob))
                drawCircle(Color(0xFF8BB8A2), radius = w * 0.022f, center = Offset(w * 0.85f, h * 0.22f + bob))
                drawCircle(Color(0xFFE58B73), radius = w * 0.02f, center = Offset(w * 0.82f, h * 0.72f - bob))
            }
        }

        val smileY = center.y + sunRadius * 0.20f
        val smilePath = Path().apply {
            moveTo(center.x - sunRadius * 0.18f, smileY)
            quadraticTo(center.x, smileY + sunRadius * 0.20f, center.x + sunRadius * 0.18f, smileY)
        }
        drawPath(smilePath, faceColor, style = Stroke(width = strokeW, cap = StrokeCap.Round))

        if (mood == SunMood.SLEEPY || mood == SunMood.CHEERFUL) {
            val cloudY = h * 0.72f
            val r1 = w * 0.11f
            val r2 = w * 0.14f
            val r3 = w * 0.105f
            drawCircle(cloudShadow, radius = r1, center = Offset(w * 0.34f, cloudY + 2.5f))
            drawCircle(cloudShadow, radius = r2, center = Offset(w * 0.50f, cloudY - r1 * 0.25f + 2.5f))
            drawCircle(cloudShadow, radius = r3, center = Offset(w * 0.66f, cloudY + 2.5f))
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

/**
 * Petite mascotte « Petite Lune » toute douce pour les routines du soir.
 */
@Composable
fun LittleMoonMascot(
    mood: SunMood,
    size: Dp = 88.dp,
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "moon_breathing")
    val bob by infinite.animateFloat(
        initialValue = -2.5f,
        targetValue = 2.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "moon_bob",
    )
    val twinkle by infinite.animateFloat(
        initialValue = 0.65f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "star_twinkle",
    )

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val center = Offset(w * 0.5f, h * 0.46f + bob)
        val moonRadius = w * 0.25f

        val moonColor = Color(0xFFF6DFB0)
        val haloColor = Color(0x2EB7A8D9)
        val craterColor = Color(0x33D6B376)
        val faceColor = Color(0xFF4D3B32)
        val cheekColor = Color(0x88E58B73)
        val starColor = Color(0xFFEBC16B)
        val cloudColor = Color(0xFFFFFDF9)
        val cloudShadow = Color(0xFFEBE1D8)

        // Soft evening lavender-cream halo
        drawCircle(
            color = haloColor,
            radius = moonRadius * 1.48f,
            center = center,
        )

        // Floating little stars
        drawCircle(
            color = starColor.copy(alpha = twinkle),
            radius = w * 0.032f,
            center = Offset(w * 0.20f, h * 0.25f - bob * 0.6f),
        )
        drawCircle(
            color = starColor.copy(alpha = (1.65f - twinkle).coerceIn(0f, 1f)),
            radius = w * 0.024f,
            center = Offset(w * 0.82f, h * 0.22f + bob * 0.6f),
        )
        drawCircle(
            color = Color(0xFFB7A8D9).copy(alpha = twinkle),
            radius = w * 0.020f,
            center = Offset(w * 0.85f, h * 0.52f - bob * 0.5f),
        )

        // Main warm butter moon body
        drawCircle(
            color = moonColor,
            radius = moonRadius,
            center = center,
        )

        // Subtle soft moon craters
        drawCircle(craterColor, radius = moonRadius * 0.16f, center = Offset(center.x - moonRadius * 0.45f, center.y - moonRadius * 0.35f))
        drawCircle(craterColor, radius = moonRadius * 0.11f, center = Offset(center.x + moonRadius * 0.42f, center.y - moonRadius * 0.42f))

        // Rosy cheeks
        val cheekOffsetX = moonRadius * 0.46f
        val cheekOffsetY = moonRadius * 0.15f
        drawOval(
            color = cheekColor,
            topLeft = Offset(center.x - cheekOffsetX - moonRadius * 0.15f, center.y + cheekOffsetY),
            size = Size(moonRadius * 0.28f, moonRadius * 0.17f),
        )
        drawOval(
            color = cheekColor,
            topLeft = Offset(center.x + cheekOffsetX - moonRadius * 0.13f, center.y + cheekOffsetY),
            size = Size(moonRadius * 0.28f, moonRadius * 0.17f),
        )

        val eyeX = moonRadius * 0.30f
        val eyeY = center.y - moonRadius * 0.04f
        val strokeW = w * 0.024f

        when (mood) {
            SunMood.CELEBRATING -> {
                val leftEye = Path().apply {
                    moveTo(center.x - eyeX - moonRadius * 0.13f, eyeY + moonRadius * 0.04f)
                    quadraticTo(center.x - eyeX, eyeY - moonRadius * 0.14f, center.x - eyeX + moonRadius * 0.13f, eyeY + moonRadius * 0.04f)
                }
                val rightEye = Path().apply {
                    moveTo(center.x + eyeX - moonRadius * 0.13f, eyeY + moonRadius * 0.04f)
                    quadraticTo(center.x + eyeX, eyeY - moonRadius * 0.14f, center.x + eyeX + moonRadius * 0.13f, eyeY + moonRadius * 0.04f)
                }
                drawPath(leftEye, faceColor, style = Stroke(width = strokeW, cap = StrokeCap.Round))
                drawPath(rightEye, faceColor, style = Stroke(width = strokeW, cap = StrokeCap.Round))
            }

            else -> {
                // Peaceful half-closed cozy evening eyes
                val leftEye = Path().apply {
                    moveTo(center.x - eyeX - moonRadius * 0.12f, eyeY)
                    quadraticTo(center.x - eyeX, eyeY + moonRadius * 0.13f, center.x - eyeX + moonRadius * 0.12f, eyeY)
                }
                val rightEye = Path().apply {
                    moveTo(center.x + eyeX - moonRadius * 0.12f, eyeY)
                    quadraticTo(center.x + eyeX, eyeY + moonRadius * 0.13f, center.x + eyeX + moonRadius * 0.12f, eyeY)
                }
                drawPath(leftEye, faceColor, style = Stroke(width = strokeW, cap = StrokeCap.Round))
                drawPath(rightEye, faceColor, style = Stroke(width = strokeW, cap = StrokeCap.Round))
            }
        }

        // Gentle smile
        val smileY = center.y + moonRadius * 0.20f
        val smilePath = Path().apply {
            moveTo(center.x - moonRadius * 0.17f, smileY)
            quadraticTo(center.x, smileY + moonRadius * 0.18f, center.x + moonRadius * 0.17f, smileY)
        }
        drawPath(smilePath, faceColor, style = Stroke(width = strokeW, cap = StrokeCap.Round))

        if (mood != SunMood.CELEBRATING) {
            val cloudY = h * 0.72f
            val r1 = w * 0.11f
            val r2 = w * 0.14f
            val r3 = w * 0.105f
            drawCircle(cloudShadow, radius = r1, center = Offset(w * 0.34f, cloudY + 2.5f))
            drawCircle(cloudShadow, radius = r2, center = Offset(w * 0.50f, cloudY - r1 * 0.25f + 2.5f))
            drawCircle(cloudShadow, radius = r3, center = Offset(w * 0.66f, cloudY + 2.5f))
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
