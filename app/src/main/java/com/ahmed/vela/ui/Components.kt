package com.ahmed.vela.ui

import android.graphics.Bitmap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 48dp touch target, 24dp icon, press scale 0.92 (100ms) + ripple.
 * Dimmed (30% alpha) instead of hidden when unavailable.
 */
@Composable
fun VelaIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    iconSize: Dp = 24.dp,
    buttonSize: Dp = 48.dp
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.92f else 1f,
        animationSpec = tween(100),
        label = "pressScale"
    )
    Box(
        modifier = modifier
            .size(buttonSize)
            .scale(scale)
            .alpha(if (enabled) 1f else 0.3f)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                enabled = enabled,
                onClick = onClick
            )
            .semantics {
                this.contentDescription = contentDescription
                role = Role.Button
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

/** The Vela "V" mark, drawn geometrically (same shape as the app icon). */
@Composable
fun VelaLogo(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    alpha: Float = 1f
) {
    androidx.compose.foundation.Canvas(modifier = modifier.alpha(alpha)) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.24f
        val path = Path().apply {
            moveTo(w * 0.08f, h * 0.10f)
            lineTo(w * 0.50f, h * 0.92f)
            lineTo(w * 0.92f, h * 0.10f)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(
                width = strokeWidth,
                cap = StrokeCap.Butt,
                join = StrokeJoin.Miter
            )
        )
        // Triangular negative space (sail) inside the V
        val sail = Path().apply {
            moveTo(w * 0.50f, h * 0.34f)
            lineTo(w * 0.62f, h * 0.56f)
            lineTo(w * 0.38f, h * 0.56f)
            close()
        }
        drawPath(path = sail, color = Color.Transparent)
    }
}

/** Favicon image, or a letter avatar in a rounded square when missing. */
@Composable
fun FaviconAvatar(
    host: String,
    bitmap: Bitmap?,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp
) {
    val shape = RoundedCornerShape(size / 4)
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = null,
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = host.firstOrNull()?.uppercase() ?: "V",
                color = MaterialTheme.colorScheme.primary,
                fontSize = (size.value * 0.45f).sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/** 32x4dp drag handle for bottom sheets. */
@Composable
fun SheetHandle(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(width = 32.dp, height = 4.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
    )
}

/** Small colored dot used for the secure-connection indicator. */
@Composable
fun StatusDot(color: Color, modifier: Modifier = Modifier) {
    androidx.compose.foundation.Canvas(modifier = modifier.size(8.dp)) {
        drawCircle(color = color, center = Offset(size.width / 2, size.height / 2), radius = size.width / 2)
    }
}
