package com.gabedev.mangako.ui.screens.detail

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

enum class MangaMomentScene {
    MOONRISE,
    SPELL_GLYPH,
    IMPACT_BURST,
}

@Composable
fun MangaMomentOverlay(
    scene: MangaMomentScene,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val progress = remember(scene) { Animatable(0f) }
    LaunchedEffect(scene) {
        progress.snapTo(0f)
        progress.animateTo(1f, animationSpec = tween(durationMillis = 1_250))
        onFinished()
    }

    Box(
        modifier = modifier
            .size(width = 184.dp, height = 154.dp)
            .graphicsLayer {
                alpha = (1f - progress.value).coerceIn(0f, 1f)
                scaleX = 0.72f + progress.value * 0.34f
                scaleY = 0.72f + progress.value * 0.34f
            }
            .semantics { hideFromAccessibility() },
    ) {
        Canvas(Modifier.size(width = 184.dp, height = 154.dp)) {
            val center = this.center
            val travel = progress.value
            val accent = Color(0xFFFFD166)
            val secondary = Color(0xFF9B8CFF)
            val radius = size.minDimension * (0.12f + 0.25f * travel)

            when (scene) {
                MangaMomentScene.MOONRISE -> {
                    // Original celestial motif: a rising moon and manga speed lines.
                    repeat(5) { index ->
                        val y = center.y + (index - 2) * 15f
                        drawLine(
                            color = Color.White.copy(alpha = 0.7f * (1f - travel)),
                            start = androidx.compose.ui.geometry.Offset(center.x - 78f, y + 25f),
                            end = androidx.compose.ui.geometry.Offset(center.x - 28f - travel * 18f, y),
                            strokeWidth = 2.5f,
                        )
                    }
                    drawCircle(accent, radius = radius, center = center, style = Stroke(width = 3f))
                    drawCircle(
                        color = accent.copy(alpha = 0.18f),
                        radius = radius * 0.72f,
                        center = center,
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 3f,
                        center = androidx.compose.ui.geometry.Offset(center.x + radius * 0.42f, center.y - radius * 0.2f),
                    )
                }

                MangaMomentScene.SPELL_GLYPH -> {
                    drawCircle(
                        color = secondary.copy(alpha = 0.75f),
                        radius = radius,
                        center = center,
                        style = Stroke(width = 2.5f),
                    )
                    drawCircle(
                        color = accent.copy(alpha = 0.55f),
                        radius = radius * 0.62f,
                        center = center,
                        style = Stroke(width = 2f),
                    )
                    repeat(6) { index ->
                        val angle = index * 60f + travel * 90f
                        rotate(angle, pivot = center) {
                            val point = androidx.compose.ui.geometry.Offset(center.x, center.y - radius * 1.28f)
                            drawCircle(accent, radius = 3f + (1f - travel) * 2f, center = point)
                            drawLine(
                                color = secondary,
                                start = androidx.compose.ui.geometry.Offset(center.x, center.y - radius * 0.72f),
                                end = point,
                                strokeWidth = 1.5f,
                            )
                        }
                    }
                }

                MangaMomentScene.IMPACT_BURST -> {
                    repeat(12) { index ->
                        val angle = index * 30f
                        rotate(angle, pivot = center) {
                            drawLine(
                                color = if (index % 2 == 0) accent else Color.White,
                                start = androidx.compose.ui.geometry.Offset(center.x, center.y - radius * 0.7f),
                                end = androidx.compose.ui.geometry.Offset(center.x, center.y - radius * (1.1f + 0.3f * (index % 3))),
                                strokeWidth = if (index % 3 == 0) 3f else 1.8f,
                            )
                        }
                    }
                    drawCircle(secondary.copy(alpha = 0.6f), radius * 0.55f, center)
                    drawCircle(Color.White, radius * 0.2f, center)
                }
            }
        }
    }
}
