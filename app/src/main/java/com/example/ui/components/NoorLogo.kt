package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Minimalist Islamic AI geometric emblem (Rub el Hizb eight-pointed star + slender crescent).
 * Uses DrawScope dimensions dynamically and adapts cleanly to both Light and Dark themes.
 */
@Composable
fun NoorGeometricMark(
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    tint: Color = MaterialTheme.colorScheme.primary,
    accentTint: Color = MaterialTheme.colorScheme.tertiary
) {
    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "Deen Sathi Emblem" }
    ) {
        val w = this.size.width
        val h = this.size.height
        val center = Offset(w / 2f, h / 2f)
        val squareSide = w * 0.56f
        val half = squareSide / 2f
        val strokeWidth = (w * 0.065f).coerceAtLeast(1.5f)

        val squarePath = Path().apply {
            moveTo(center.x - half, center.y - half)
            lineTo(center.x + half, center.y - half)
            lineTo(center.x + half, center.y + half)
            lineTo(center.x - half, center.y + half)
            close()
        }

        // First square
        drawPath(
            path = squarePath,
            color = tint,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )

        // Second square rotated 45 degrees (Rub el Hizb octagram)
        rotate(degrees = 45f, pivot = center) {
            drawPath(
                path = squarePath,
                color = tint,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }

        // Subtle crescent / light center dot
        val outerR = w * 0.16f
        drawCircle(
            color = tint.copy(alpha = 0.14f),
            radius = outerR * 1.35f,
            center = center
        )
        drawCircle(
            color = accentTint,
            radius = w * 0.065f,
            center = center
        )
    }
}
