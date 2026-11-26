package com.v2ray.ang.ui.compose

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import kotlin.math.roundToInt

object GlassColors {
    val Orange = Color(0xFFFF6A00)
    val OrangeLight = Color(0xFFFFB347)
    val Emerald = Color(0xFF2EE59D)
}

/**
 * Pre-blurred snapshot of the full-screen background, shared by every glass element. Each element
 * samples the region matching its on-screen position, which fakes backdrop blur on all supported
 * Android versions (RenderEffect blur needs API 31).
 */
class GlassBackdrop(val bitmap: ImageBitmap, val rootSizePx: Size)

val LocalGlassBackdrop = staticCompositionLocalOf<GlassBackdrop?> { null }

private val GlassTint = Color(0x42000000)

/**
 * The single reusable glass component: aligned blurred backdrop, light dark tint, specular top
 * edge, diagonal shine, floating drop shadow, one gradient rim with a soft outer glow, and an
 * iOS-like spring press animation.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(28.dp),
    rimColors: Pair<Color, Color> = GlassColors.OrangeLight to GlassColors.Orange,
    glowColor: Color = GlassColors.Orange,
    tintColor: Color = GlassTint,
    elevation: Dp = 10.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "glassPressScale"
    )
    val backdrop = LocalGlassBackdrop.current
    var positionInRoot by remember { mutableStateOf(Offset.Zero) }
    var elementSize by remember { mutableStateOf(IntSize.Zero) }

    val clickModifier = if (onClick != null) {
        Modifier
            .semantics(mergeDescendants = true) { role = Role.Button }
            .clickable(interactionSource = interactionSource, indication = null) { onClick() }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(clickModifier)
            .shadow(elevation, shape, clip = false)
            .onGloballyPositioned { coordinates ->
                positionInRoot = coordinates.positionInRoot()
                elementSize = coordinates.size
            }
            .drawBehind {
                // Soft outer glow around the single rim border.
                drawOutline(
                    outline = shape.createOutline(size, layoutDirection, this),
                    brush = Brush.verticalGradient(
                        listOf(glowColor.copy(alpha = 0.30f), glowColor.copy(alpha = 0.08f))
                    ),
                    style = Stroke(width = 5.dp.toPx())
                )
            }
            .clip(shape)
            .drawWithContent {
                drawBackdropRegion(backdrop, positionInRoot, elementSize)
                drawRect(color = tintColor)
                // Diagonal reflection from the top-left.
                drawRect(
                    brush = Brush.linearGradient(
                        listOf(Color(0x2EFFFFFF), Color(0x12FFFFFF), Color.Transparent)
                    ),
                    size = Size(size.width, size.height * 0.7f)
                )
                drawContent()
                // Specular highlight line along the top edge.
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(Color(0x8CFFFFFF), Color.Transparent)
                    ),
                    size = Size(size.width, 2.dp.toPx())
                )
                // Single gradient rim border.
                drawOutline(
                    outline = shape.createOutline(size, layoutDirection, this),
                    brush = Brush.linearGradient(
                        listOf(rimColors.first, rimColors.second, rimColors.first),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height)
                    ),
                    style = Stroke(width = 1.8.dp.toPx())
                )
            },
        content = content
    )
}

internal fun DrawScope.drawBackdropRegion(
    backdrop: GlassBackdrop?,
    positionInRoot: Offset,
    elementSize: IntSize
) {
    val bd = backdrop ?: return
    if (bd.rootSizePx.width <= 0f || bd.rootSizePx.height <= 0f) return
    if (elementSize.width <= 0 || elementSize.height <= 0) return
    val scaleX = bd.bitmap.width / bd.rootSizePx.width
    val scaleY = bd.bitmap.height / bd.rootSizePx.height
    val srcLeft = (positionInRoot.x * scaleX).roundToInt().coerceIn(0, bd.bitmap.width - 1)
    val srcTop = (positionInRoot.y * scaleY).roundToInt().coerceIn(0, bd.bitmap.height - 1)
    val srcWidth = (elementSize.width * scaleX).roundToInt()
        .coerceIn(1, bd.bitmap.width - srcLeft)
    val srcHeight = (elementSize.height * scaleY).roundToInt()
        .coerceIn(1, bd.bitmap.height - srcTop)
    drawImage(
        image = bd.bitmap,
        srcOffset = IntOffset(srcLeft, srcTop),
        srcSize = IntSize(srcWidth, srcHeight),
        dstOffset = IntOffset.Zero,
        dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
        filterQuality = FilterQuality.High
    )
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 28.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    GlassSurface(
        modifier = modifier,
        shape = RoundedCornerShape(cornerRadius),
        onClick = onClick,
        content = content
    )
}

@Composable
fun GlassPill(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    GlassSurface(
        modifier = modifier,
        shape = RoundedCornerShape(percent = 50),
        onClick = onClick,
        content = content
    )
}

@Composable
fun GlassIconButton(
    painter: Painter,
    contentDescription: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    GlassSurface(
        modifier = modifier.size(44.dp),
        shape = CircleShape,
        onClick = onClick
    ) {
        Icon(
            painter = painter,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier
                .align(Alignment.Center)
                .size(22.dp)
        )
    }
}
