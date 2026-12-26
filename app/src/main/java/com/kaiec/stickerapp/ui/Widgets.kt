package com.kaiec.stickerapp.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kaiec.stickerapp.editor.Swatch

/**
 * For everything that changes: `Modifier.scale(1f)`, `alpha(1f)` and `rotate(0f)` have no layer while other values do.
 * When an animation arrives there, the layer goes, and a button that was just selected can vanish. Here it always stays.
 */
fun Modifier.zoom(factor: Float): Modifier = graphicsLayer { scaleX = factor; scaleY = factor }
fun Modifier.fade(opacity: Float): Modifier = graphicsLayer { alpha = opacity }
fun Modifier.spin(degrees: Float): Modifier = graphicsLayer { rotationZ = degrees }

/** Keeps clear of the system bars and of the camera hole, which is at the side when the screen lies on its side. */
@Composable
fun Modifier.barsPadding(): Modifier = windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout))

/** For lists that scroll on behind the navigation bar. */
@Composable
fun Modifier.topBarPadding(): Modifier = windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))

/** Phones held sideways: too low for things above each other. */
@Composable
fun lowWindow(): Boolean = LocalConfiguration.current.screenHeightDp < 480

/** Squishy press feedback – everything tappable bounces a little. */
@Composable
fun Modifier.bouncyClick(enabled: Boolean = true, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) 0.92f else 1f, spring(dampingRatio = 0.45f, stiffness = 600f), label = "bounce")
    return this
        .zoom(s)
        .clickable(interactionSource = source, indication = null, enabled = enabled, onClick = onClick)
}

@Composable
fun GradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    brush: Brush = Snipp.brand,
    contentColor: Color = Color.White,
    height: Dp = 48.dp,
) {
    Row(
        modifier
            .fade(if (enabled) 1f else 0.45f)
            .height(height)
            .clip(RoundedCornerShape(50))
            .background(brush)
            .bouncyClick(enabled, onClick)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = contentColor, modifier = Modifier.size(20.dp))
            Box(Modifier.size(8.dp))
        }
        Text(text, color = contentColor, style = MaterialTheme.typography.labelLarge)
    }
}

/** Rounded selectable chip with a gradient border when selected. */
@Composable
fun Pill(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    filled: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier
            .fade(if (enabled) 1f else 0.4f)
            .clip(shape)
            .background(if (selected && filled) Snipp.brand else SolidColor(if (selected) Snipp.Surface3 else Snipp.Surface2))
            .border(BorderStroke(2.dp, if (selected && !filled) Snipp.brand else SolidColor(Color.Transparent)), shape)
            .bouncyClick(enabled, onClick)
            .padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        content = content,
    )
}

fun Swatch.brush(): Brush = if (isGradient) Brush.linearGradient(colors.map { Color(it) }) else SolidColor(Color(first))

@Composable
fun SwatchDot(swatch: Swatch?, selected: Boolean, onClick: () -> Unit, size: Dp = 34.dp) {
    Box(
        Modifier
            .size(size + 8.dp)
            .border(2.5.dp, if (selected) SolidColor(Color.White) else SolidColor(Color.Transparent), CircleShape)
            .padding(4.dp)
            .clip(CircleShape)
            .background(swatch?.brush() ?: SolidColor(Snipp.Surface3))
            .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
            .bouncyClick(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (swatch == null) {
            // "none" – a slash through an empty dot
            Box(Modifier.size(size).drawBehind {
                drawLine(Color(0xFFFF5C7A), Offset(size.toPx() * 0.2f, size.toPx() * 0.8f), Offset(size.toPx() * 0.8f, size.toPx() * 0.2f), strokeWidth = 3.dp.toPx())
            })
        }
    }
}

/** Transparent-background checkerboard, tuned for the dark theme. */
fun Modifier.checkerboard(cell: Dp = 14.dp, a: Color = Color(0xFF221A3F), b: Color = Color(0xFF2A2150)) = drawBehind {
    val c = cell.toPx()
    drawRect(a)
    var y = 0
    while (y * c < size.height) {
        var x = 0
        while (x * c < size.width) {
            if ((x + y) % 2 == 0) drawRect(b, Offset(x * c, y * c), Size(c, c))
            x++
        }
        y++
    }
}

/** Soft colour blobs behind screens. */
fun Modifier.blobBackground() = drawBehind {
    drawRect(Snipp.Bg)
    drawCircle(
        Brush.radialGradient(listOf(Snipp.Purple.copy(alpha = 0.35f), Color.Transparent), center = Offset(size.width * 0.1f, size.height * 0.05f), radius = size.width * 0.8f),
        radius = size.width * 0.8f, center = Offset(size.width * 0.1f, size.height * 0.05f),
    )
    drawCircle(
        Brush.radialGradient(listOf(Snipp.Pink.copy(alpha = 0.22f), Color.Transparent), center = Offset(size.width * 1.0f, size.height * 0.45f), radius = size.width * 0.7f),
        radius = size.width * 0.7f, center = Offset(size.width * 1.0f, size.height * 0.45f),
    )
    drawCircle(
        Brush.radialGradient(listOf(Snipp.Cyan.copy(alpha = 0.12f), Color.Transparent), center = Offset(size.width * 0.2f, size.height * 1.0f), radius = size.width * 0.8f),
        radius = size.width * 0.8f, center = Offset(size.width * 0.2f, size.height * 1.0f),
    )
}

val EMOJI_QUICK = listOf("😂", "😍", "😎", "😭", "🔥", "👍", "❤️", "🥳", "😡", "😱", "🙈", "💀")
