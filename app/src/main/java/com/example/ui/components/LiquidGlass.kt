package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Full-bleed Liquid Glass ambient canvas with soft radial specular orbs behind frosted surfaces.
 */
@Composable
fun LiquidGlassBackground(
    modifier: Modifier = Modifier,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable BoxScope.() -> Unit,
) {
    val baseBrush = if (darkTheme) {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFF040914),
                Color(0xFF081427),
                Color(0xFF060E1D),
            ),
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFFE9F3FF),
                Color(0xFFF3F6FD),
                Color(0xFFE6EEFB),
            ),
        )
    }

    val orbCyan = if (darkTheme) Color(0x3D38BDF8) else Color(0x400EA5E9)
    val orbIndigo = if (darkTheme) Color(0x386366F1) else Color(0x336366F1)
    val orbMist = if (darkTheme) Color(0x1EE0F2FE) else Color(0x88FFFFFF)
    val orbAqua = if (darkTheme) Color(0x2834D399) else Color(0x2610B981)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseBrush)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(orbCyan, Color.Transparent),
                        center = Offset(size.width * 0.85f, size.height * 0.12f),
                        radius = size.maxDimension * 0.55f,
                    ),
                    radius = size.maxDimension * 0.55f,
                    center = Offset(size.width * 0.85f, size.height * 0.12f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(orbIndigo, Color.Transparent),
                        center = Offset(size.width * 0.12f, size.height * 0.42f),
                        radius = size.maxDimension * 0.52f,
                    ),
                    radius = size.maxDimension * 0.52f,
                    center = Offset(size.width * 0.12f, size.height * 0.42f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(orbAqua, Color.Transparent),
                        center = Offset(size.width * 0.78f, size.height * 0.88f),
                        radius = size.maxDimension * 0.46f,
                    ),
                    radius = size.maxDimension * 0.46f,
                    center = Offset(size.width * 0.78f, size.height * 0.88f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(orbMist, Color.Transparent),
                        center = Offset(size.width * 0.28f, size.height * 0.08f),
                        radius = size.maxDimension * 0.35f,
                    ),
                    radius = size.maxDimension * 0.35f,
                    center = Offset(size.width * 0.28f, size.height * 0.08f),
                )
            },
        content = content,
    )
}

/**
 * Applies a layered Liquid Glass surface: translucent frosted gradient fill,
 * soft top-edge inner sheen, and luminous diagonal specular rim border.
 */
@Composable
fun Modifier.liquidGlass(
    shape: Shape = RoundedCornerShape(22.dp),
    accentTint: Color? = null,
    elevated: Boolean = false,
    borderWidth: Dp = 1.dp,
): Modifier {
    val dark = isSystemInDarkTheme()
    val fillColors = if (dark) {
        val topAlpha = if (elevated) 0.16f else 0.11f
        val midAlpha = if (elevated) 0.08f else 0.05f
        val botAlpha = if (elevated) 0.12f else 0.07f
        if (accentTint != null) {
            listOf(
                accentTint.copy(alpha = 0.24f),
                Color(0xFF0E1B33).copy(alpha = 0.62f),
                accentTint.copy(alpha = 0.10f),
            )
        } else {
            listOf(
                Color.White.copy(alpha = topAlpha),
                Color(0xFF0D182C).copy(alpha = 0.56f),
                Color(0xFF93C5FD).copy(alpha = botAlpha),
            )
        }
    } else {
        if (accentTint != null) {
            listOf(
                Color.White.copy(alpha = 0.78f),
                accentTint.copy(alpha = 0.18f),
                Color.White.copy(alpha = 0.60f),
            )
        } else {
            listOf(
                Color.White.copy(alpha = if (elevated) 0.84f else 0.72f),
                Color.White.copy(alpha = if (elevated) 0.54f else 0.44f),
                Color(0xFFBAE6FD).copy(alpha = 0.28f),
            )
        }
    }

    val rimBrush = if (dark) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = if (elevated) 0.42f else 0.30f),
                (accentTint ?: Color(0xFF7DD3FC)).copy(alpha = if (elevated) 0.38f else 0.20f),
                Color.White.copy(alpha = 0.08f),
                Color(0xFF818CF8).copy(alpha = 0.22f),
            ),
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.95f),
                (accentTint ?: Color(0xFF0284C7)).copy(alpha = 0.26f),
                Color.White.copy(alpha = 0.75f),
            ),
        )
    }

    return this
        .clip(shape)
        .background(Brush.linearGradient(fillColors), shape)
        .drawBehind {
            // Subtle inner specular highlight along top curve
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (dark) 0.09f else 0.38f),
                        Color.Transparent,
                    ),
                    endY = size.height * 0.42f,
                ),
            )
        }
        .border(width = borderWidth, brush = rimBrush, shape = shape)
}
