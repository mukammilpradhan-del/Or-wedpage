package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

@Composable
fun GoogleProviderIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(20.dp)) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.21f
        val inset = strokeWidth / 2f
        val arcSize = Size(w - strokeWidth, h - strokeWidth)
        val topLeft = Offset(inset, inset)

        // Blue top-right + horizontal bar
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -15f,
            sweepAngle = 60f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(w * 0.50f, h * 0.50f),
            end = Offset(w - inset * 0.4f, h * 0.50f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Butt
        )

        // Green bottom-right
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 45f,
            sweepAngle = 100f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )

        // Yellow bottom-left
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 145f,
            sweepAngle = 65f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )

        // Red top-left
        drawArc(
            color = Color(0xFFEA4335),
            startAngle = 210f,
            sweepAngle = 110f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
    }
}

@Composable
fun AppleProviderIcon(
    modifier: Modifier = Modifier,
    tint: Color = Color.White
) {
    Canvas(modifier = modifier.size(20.dp)) {
        val w = size.width
        val h = size.height

        // Apple leaf
        val leafPath = Path().apply {
            moveTo(w * 0.52f, h * 0.25f)
            cubicTo(w * 0.52f, h * 0.14f, w * 0.61f, h * 0.06f, w * 0.69f, h * 0.06f)
            cubicTo(w * 0.69f, h * 0.17f, w * 0.60f, h * 0.25f, w * 0.52f, h * 0.25f)
            close()
        }
        drawPath(path = leafPath, color = tint)

        // Apple body
        val bodyPath = Path().apply {
            moveTo(w * 0.50f, h * 0.30f)
            cubicTo(w * 0.42f, h * 0.27f, w * 0.33f, h * 0.26f, w * 0.26f, h * 0.31f)
            cubicTo(w * 0.16f, h * 0.38f, w * 0.14f, h * 0.56f, w * 0.20f, h * 0.72f)
            cubicTo(w * 0.25f, h * 0.86f, w * 0.33f, h * 0.94f, w * 0.41f, h * 0.93f)
            cubicTo(w * 0.46f, h * 0.93f, w * 0.48f, h * 0.90f, w * 0.52f, h * 0.90f)
            cubicTo(w * 0.56f, h * 0.90f, w * 0.58f, h * 0.93f, w * 0.63f, h * 0.93f)
            cubicTo(w * 0.71f, h * 0.93f, w * 0.79f, h * 0.84f, w * 0.84f, h * 0.71f)
            cubicTo(w * 0.75f, h * 0.67f, w * 0.73f, h * 0.54f, w * 0.82f, h * 0.46f)
            cubicTo(w * 0.77f, h * 0.36f, w * 0.69f, h * 0.28f, w * 0.60f, h * 0.28f)
            cubicTo(w * 0.55f, h * 0.28f, w * 0.53f, h * 0.30f, w * 0.50f, h * 0.30f)
            close()
        }
        drawPath(path = bodyPath, color = tint)
    }
}

@Composable
fun MicrosoftProviderIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(18.dp)) {
        val gap = size.width * 0.10f
        val tile = (size.width - gap) / 2f

        // Top-left Red
        drawRect(
            color = Color(0xFFF25022),
            topLeft = Offset(0f, 0f),
            size = Size(tile, tile)
        )
        // Top-right Green
        drawRect(
            color = Color(0xFF7FBA00),
            topLeft = Offset(tile + gap, 0f),
            size = Size(tile, tile)
        )
        // Bottom-left Blue
        drawRect(
            color = Color(0xFF00A4EF),
            topLeft = Offset(0f, tile + gap),
            size = Size(tile, tile)
        )
        // Bottom-right Yellow
        drawRect(
            color = Color(0xFFFFB900),
            topLeft = Offset(tile + gap, tile + gap),
            size = Size(tile, tile)
        )
    }
}
