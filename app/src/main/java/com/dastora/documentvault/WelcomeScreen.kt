package com.dastora.documentvault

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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Welcome screen (same Mint background as the lock screen):
 * colorful rotating wheel in the middle, the Dastora logo + name below it
 * for a few seconds, and a small credit line in the footer.
 * Calls onFinished() after about 3.5 seconds.
 */
@Composable
fun WelcomeScreen(onFinished: () -> Unit) {
    val wheelScale = remember { Animatable(0.5f) }
    val lockup = remember { Animatable(0f) }
    val footer = remember { Animatable(0f) }
    val screenAlpha = remember { Animatable(1f) }
    val finished = rememberUpdatedState(onFinished)

    LaunchedEffect(Unit) {
        launch {
            wheelScale.animateTo(
                1f,
                spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
            )
        }
        launch {
            delay(300)
            footer.animateTo(1f, tween(600))
        }
        delay(600)
        lockup.animateTo(1f, tween(600))
        delay(2000)
        screenAlpha.animateTo(0f, tween(350))
        finished.value.invoke()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = screenAlpha.value }
            .background(Brush.verticalGradient(listOf(Color(0xFFEAFCF5), Color(0xFFD3F5E8))))
    ) {
        WelcomeBackdrop()

        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ColorWheel(
                modifier = Modifier
                    .size(110.dp)
                    .graphicsLayer {
                        scaleX = wheelScale.value
                        scaleY = wheelScale.value
                    }
            )

            Spacer(modifier = Modifier.height(36.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.graphicsLayer {
                    alpha = lockup.value
                    translationY = (1f - lockup.value) * 16.dp.toPx()
                }
            ) {
                DastoraLogo(modifier = Modifier.size(58.dp))
                Column {
                    Text(
                        text = "Dastora",
                        color = Color(0xFF0288D1),
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "DOCUMENT VAULT",
                        color = Color(0xFF6A7B86),
                        fontSize = 11.sp,
                        letterSpacing = 2.4.sp
                    )
                }
            }
        }

        Text(
            text = "Design and developed by Naeem Sidhu",
            color = Color(0xFF4F7A6A),
            fontSize = 11.sp,
            letterSpacing = 0.4.sp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
                .graphicsLayer { alpha = footer.value }
        )
    }
}

@Composable
private fun ColorWheel(modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition()
    val outer by inf.animateFloat(
        0f, 360f, infiniteRepeatable(tween(1600, easing = LinearEasing))
    )
    val inner by inf.animateFloat(
        360f, 0f, infiniteRepeatable(tween(2200, easing = LinearEasing))
    )
    val pulse by inf.animateFloat(
        0.85f, 1.1f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse)
    )
    val outerColors = listOf(
        Color(0xFFF9D56E), Color(0xFFFF9F43), Color(0xFFFF6B9D),
        Color(0xFF8E7CFF), Color(0xFF4FC3F7), Color(0xFF47D3AA), Color(0xFFF9D56E)
    )
    val innerColors = listOf(
        Color(0xFF47D3AA), Color(0xFF4FC3F7), Color(0xFF8E7CFF), Color(0xFF47D3AA)
    )

    Canvas(modifier = modifier) {
        val c = center
        val w = 10.dp.toPx()
        val r1 = size.minDimension / 2f - w
        rotate(outer, pivot = c) {
            drawArc(
                brush = Brush.sweepGradient(colors = outerColors, center = c),
                startAngle = 0f,
                sweepAngle = 300f,
                useCenter = false,
                topLeft = Offset(c.x - r1, c.y - r1),
                size = Size(r1 * 2f, r1 * 2f),
                style = Stroke(width = w, cap = StrokeCap.Round)
            )
        }
        val r2 = r1 - w * 1.9f
        rotate(inner, pivot = c) {
            drawArc(
                brush = Brush.sweepGradient(colors = innerColors, center = c),
                startAngle = 0f,
                sweepAngle = 240f,
                useCenter = false,
                topLeft = Offset(c.x - r2, c.y - r2),
                size = Size(r2 * 2f, r2 * 2f),
                style = Stroke(width = w * 0.7f, cap = StrokeCap.Round)
            )
        }
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFF9D56E), Color(0xFFFF9F43)),
                center = c,
                radius = r2 * 0.45f
            ),
            radius = r2 * 0.4f * pulse,
            center = c
        )
    }
}

@Composable
private fun WelcomeBackdrop() {
    val inf = rememberInfiniteTransition()
    val p by inf.animateFloat(
        0f, 1f, infiniteRepeatable(tween(7000, easing = LinearEasing), RepeatMode.Reverse)
    )
    Canvas(modifier = Modifier.fillMaxSize()) {
        val d = 14.dp.toPx() * p
        drawCircle(
            Color(0xFF8FE6C6).copy(alpha = 0.55f),
            105.dp.toPx(),
            Offset(size.width + 10.dp.toPx() - d, 40.dp.toPx() + d)
        )
        drawCircle(
            Color(0xFF7FDCBB).copy(alpha = 0.5f),
            125.dp.toPx(),
            Offset(-10.dp.toPx() + d, size.height + 10.dp.toPx() - d)
        )
        drawCircle(
            Color(0xFFF9D56E).copy(alpha = 0.45f),
            34.dp.toPx(),
            Offset(48.dp.toPx(), size.height * 0.22f + d)
        )
    }
}