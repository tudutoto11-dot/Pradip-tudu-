package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R

@Composable
fun MayaAvatar(
    size: Dp,
    modifier: Modifier = Modifier,
    isActive: Boolean = false,
    isListening: Boolean = false,
    isSpeaking: Boolean = false,
    audioLevel: Float = 0f,
    showStatusDot: Boolean = false
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val surface = MaterialTheme.colorScheme.background

    val infinite = rememberInfiniteTransition(label = "maya_avatar_aura")
    val spinAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isActive || isListening || isSpeaking) 3200 else 10000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "maya_ring_spin"
    )
    val pulse by infinite.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isSpeaking || isListening) 700 else 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "maya_ring_pulse"
    )
    val ampBoost by animateFloatAsState(
        targetValue = audioLevel.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 120),
        label = "maya_amp_boost"
    )

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_maya_avatar_1798600234476)
    } else {
        null
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val baseRadius = this.size.minDimension / 2f
            val activeFactor = when {
                isListening -> 1f + ampBoost * 0.14f
                isSpeaking -> pulse * 1.03f
                isActive -> pulse
                else -> 1f
            }
            val glowAlpha = if (isActive || isListening || isSpeaking) 0.42f else 0.18f

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primary.copy(alpha = glowAlpha),
                        secondary.copy(alpha = glowAlpha * 0.55f),
                        Color.Transparent
                    )
                ),
                radius = baseRadius * activeFactor
            )

            rotate(degrees = spinAngle) {
                drawCircle(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            primary,
                            secondary,
                            tertiary,
                            primary
                        )
                    ),
                    radius = baseRadius * 0.91f,
                    style = Stroke(width = (baseRadius * 0.055f).coerceAtLeast(2.2f))
                )
            }
        }

        val innerPadding = (size * 0.09f).coerceAtLeast(3.dp)
        AsyncImage(
            model = R.drawable.img_maya_avatar_1798600234476,
            contentDescription = stringResource(R.string.cd_maya_avatar),
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .clip(CircleShape)
                .border(1.dp, secondary.copy(alpha = 0.45f), CircleShape)
        )

        if (showStatusDot) {
            val dotColor = when {
                isListening -> secondary
                isSpeaking -> tertiary
                else -> com.example.ui.theme.MintPulse
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding((size * 0.06f).coerceAtLeast(2.dp))
                    .size((size * 0.2f).coerceIn(10.dp, 18.dp))
                    .clip(CircleShape)
                    .background(surface)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
        }
    }
}
