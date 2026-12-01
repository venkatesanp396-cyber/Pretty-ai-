package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.GeminiSparkleBlue
import com.example.ui.theme.GeminiSparkleRose
import com.example.ui.theme.GeminiSparkleTeal
import com.example.ui.theme.GeminiSparkleViolet
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class OrbMode {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING
}

@Composable
fun AuraOrbVisualizer(
    mode: OrbMode,
    rmsNormalized: Float,
    modifier: Modifier = Modifier
) {
    val primaryColor = GeminiSparkleBlue
    val secondaryColor = GeminiSparkleViolet
    val tertiaryColor = GeminiSparkleRose
    val themePrimary = MaterialTheme.colorScheme.primary

    val transition = rememberInfiniteTransition(label = "orb_transition")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_pulse"
    )
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_rotation"
    )

    val animatedRms by animateFloatAsState(
        targetValue = when (mode) {
            OrbMode.LISTENING -> rmsNormalized.coerceIn(0.08f, 1f)
            OrbMode.SPEAKING -> 0.48f + 0.38f * pulse
            OrbMode.THINKING -> 0.36f
            OrbMode.IDLE -> 0.1f * pulse
        },
        animationSpec = spring(stiffness = 280f),
        label = "orb_rms"
    )

    Box(
        modifier = modifier.aspectRatio(1f),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxRadius = size.minDimension / 2f

            val activeColor = when (mode) {
                OrbMode.IDLE -> primaryColor
                OrbMode.LISTENING -> tertiaryColor
                OrbMode.THINKING -> secondaryColor
                OrbMode.SPEAKING -> GeminiSparkleTeal
            }

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        activeColor.copy(alpha = 0.28f + 0.18f * animatedRms),
                        secondaryColor.copy(alpha = 0.12f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxRadius
                ),
                radius = maxRadius,
                center = center
            )

            val ringRadius1 = maxRadius * (0.64f + 0.10f * animatedRms)
            drawCircle(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        GeminiSparkleBlue.copy(alpha = 0.42f),
                        GeminiSparkleViolet.copy(alpha = 0.42f),
                        GeminiSparkleRose.copy(alpha = 0.42f),
                        GeminiSparkleTeal.copy(alpha = 0.42f),
                        GeminiSparkleBlue.copy(alpha = 0.42f)
                    ),
                    center = center
                ),
                radius = ringRadius1,
                center = center,
                style = Stroke(width = 2.5.dp.toPx())
            )

            val ringRadius2 = maxRadius * (0.76f + 0.14f * animatedRms)
            drawCircle(
                color = themePrimary.copy(alpha = 0.18f),
                radius = ringRadius2,
                center = center,
                style = Stroke(width = 1.5.dp.toPx())
            )

            val barCount = 36
            val baseBarRadius = maxRadius * 0.56f
            for (i in 0 until barCount) {
                val angleDeg = (i * (360f / barCount)) + if (mode == OrbMode.THINKING) rotation else 0f
                val angleRad = angleDeg * (PI / 180.0)
                val harmonic = sin((i * 0.65) + (pulse * PI * 2)).toFloat()
                val amplitude = when (mode) {
                    OrbMode.IDLE -> 3.dp.toPx()
                    OrbMode.LISTENING -> (6.dp.toPx() + 26.dp.toPx() * animatedRms * (0.5f + 0.5f * harmonic))
                    OrbMode.THINKING -> (6.dp.toPx() + 14.dp.toPx() * (0.5f + 0.5f * harmonic))
                    OrbMode.SPEAKING -> (8.dp.toPx() + 22.dp.toPx() * (0.5f + 0.5f * harmonic))
                }
                val start = Offset(
                    x = center.x + (baseBarRadius * cos(angleRad)).toFloat(),
                    y = center.y + (baseBarRadius * sin(angleRad)).toFloat()
                )
                val end = Offset(
                    x = center.x + ((baseBarRadius + amplitude) * cos(angleRad)).toFloat(),
                    y = center.y + ((baseBarRadius + amplitude) * sin(angleRad)).toFloat()
                )
                val barColor = when (i % 3) {
                    0 -> GeminiSparkleBlue
                    1 -> GeminiSparkleViolet
                    else -> activeColor
                }
                drawLine(
                    color = barColor.copy(alpha = if (mode == OrbMode.IDLE) 0.35f else 0.88f),
                    start = start,
                    end = end,
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        Image(
            painter = painterResource(id = R.drawable.img_pretty_ai_logo),
            contentDescription = stringResource(R.string.pretty_ai_logo_desc),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize(0.50f)
                .padding(4.dp)
                .clip(CircleShape)
        )
    }
}
