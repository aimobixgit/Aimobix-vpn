package com.v2ray.ang.ui.home

import android.app.Activity
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.v2ray.ang.R
import com.v2ray.ang.ui.compose.GlassBackdrop
import com.v2ray.ang.ui.compose.GlassCard
import com.v2ray.ang.ui.compose.GlassColors
import com.v2ray.ang.ui.compose.GlassIconButton
import com.v2ray.ang.ui.compose.GlassPill
import com.v2ray.ang.ui.compose.LocalGlassBackdrop
import com.v2ray.ang.ui.compose.centerCropRect
import com.v2ray.ang.ui.compose.drawBackdropRegion
import com.v2ray.ang.ui.compose.isInsideCircle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.max

@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onAction: (HomeAction) -> Unit,
    onOpenMyConfigs: () -> Unit,
    onOpenTelegram: () -> Unit,
    onOpenGithub: () -> Unit,
    onComingSoon: () -> Unit
) {
    ForceLightSystemBarIcons()
    val context = LocalContext.current
    var rootSizePx by remember { mutableStateOf(IntSize.Zero) }
    val backdrop by produceState<GlassBackdrop?>(null, rootSizePx) {
        if (rootSizePx.width > 0 && rootSizePx.height > 0) {
            value = withContext(Dispatchers.IO) {
                createGlassBackdrop(context.resources, rootSizePx.width, rootSizePx.height)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onGloballyPositioned { rootSizePx = it.size }
    ) {
        Image(
            painter = painterResource(R.drawable.home_bg),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0x66000000), Color(0x26000000), Color(0x99000000))
                    )
                )
        )
        CompositionLocalProvider(LocalGlassBackdrop provides backdrop) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .padding(horizontal = 20.dp)
            ) {
                HomeTopBar(onOpenTelegram = onOpenTelegram, onOpenGithub = onOpenGithub)
                Spacer(Modifier.weight(1f))
                ConnectSection(
                    uiState = uiState,
                    onToggleConnection = { onAction(HomeAction.ToggleConnection) }
                )
                Spacer(Modifier.height(24.dp))
                FeatureGrid(onOpenMyConfigs = onOpenMyConfigs, onComingSoon = onComingSoon)
                Spacer(Modifier.height(16.dp))
                HomeBottomBar(onComingSoon = onComingSoon)
                Spacer(Modifier.height(6.dp))
            }
        }
    }
}

/**
 * Builds the shared pre-blurred backdrop: a heavily downscaled, center-cropped (same math as
 * ContentScale.Crop, so it aligns pixel-perfectly with the on-screen background) and box-blurred
 * copy of the background image.
 */
private fun createGlassBackdrop(resources: Resources, rootWidth: Int, rootHeight: Int): GlassBackdrop? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeResource(resources, R.drawable.home_bg, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= BACKDROP_MAX_DIMENSION) {
        sample *= 2
    }
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    val decoded = BitmapFactory.decodeResource(resources, R.drawable.home_bg, options) ?: return null
    val crop = centerCropRect(decoded.width, decoded.height, rootWidth, rootHeight) ?: return null
    val cropped = Bitmap.createBitmap(decoded, crop.left, crop.top, crop.width, crop.height)
    val blurred = boxBlur(cropped, blurRadius = 2, passes = 2)
    return GlassBackdrop(
        blurred.asImageBitmap(),
        Size(rootWidth.toFloat(), rootHeight.toFloat())
    )
}

private fun boxBlur(source: Bitmap, blurRadius: Int, passes: Int): Bitmap {
    val width = source.width
    val height = source.height
    val pixels = IntArray(width * height)
    source.getPixels(pixels, 0, width, 0, 0, width, height)
    repeat(passes) {
        boxBlurPass(pixels, width, height, blurRadius, horizontal = true)
        boxBlurPass(pixels, width, height, blurRadius, horizontal = false)
    }
    val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    output.setPixels(pixels, 0, width, 0, 0, width, height)
    return output
}

private fun boxBlurPass(pixels: IntArray, width: Int, height: Int, blurRadius: Int, horizontal: Boolean) {
    val window = blurRadius * 2 + 1
    val outerCount = if (horizontal) height else width
    val innerCount = if (horizontal) width else height
    val line = IntArray(innerCount)
    fun pixel(outer: Int, inner: Int): Int =
        if (horizontal) pixels[outer * width + inner] else pixels[inner * width + outer]

    for (outer in 0 until outerCount) {
        var sumR = 0
        var sumG = 0
        var sumB = 0
        for (inner in -blurRadius..blurRadius) {
            val p = pixel(outer, inner.coerceIn(0, innerCount - 1))
            sumR += (p shr 16) and 0xFF
            sumG += (p shr 8) and 0xFF
            sumB += p and 0xFF
        }
        for (inner in 0 until innerCount) {
            line[inner] = (0xFF shl 24) or ((sumR / window) shl 16) or
                ((sumG / window) shl 8) or (sumB / window)
            val dropped = pixel(outer, (inner - blurRadius).coerceIn(0, innerCount - 1))
            val added = pixel(outer, (inner + blurRadius + 1).coerceIn(0, innerCount - 1))
            sumR += ((added shr 16) and 0xFF) - ((dropped shr 16) and 0xFF)
            sumG += ((added shr 8) and 0xFF) - ((dropped shr 8) and 0xFF)
            sumB += (added and 0xFF) - (dropped and 0xFF)
        }
        if (horizontal) {
            System.arraycopy(line, 0, pixels, outer * width, width)
        } else {
            for (inner in 0 until innerCount) {
                pixels[inner * width + outer] = line[inner]
            }
        }
    }
}

private const val BACKDROP_MAX_DIMENSION = 160

@Composable
private fun ForceLightSystemBarIcons() {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = false
                isAppearanceLightNavigationBars = false
            }
        }
    }
}

@Composable
private fun HomeTopBar(
    onOpenTelegram: () -> Unit,
    onOpenGithub: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
    ) {
        Image(
            painter = painterResource(R.drawable.ic_aimobix_logo),
            contentDescription = null,
            modifier = Modifier.size(36.dp)
        )
        Spacer(Modifier.width(10.dp))
        Row {
            Text(
                text = stringResource(R.string.home_title_aimobix),
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = " " + stringResource(R.string.home_title_vpn),
                color = GlassColors.Orange,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.weight(1f))
        GlassIconButton(
            painter = painterResource(R.drawable.ic_telegram_24dp),
            contentDescription = stringResource(R.string.home_open_telegram),
            onClick = onOpenTelegram
        )
        Spacer(Modifier.width(12.dp))
        GlassIconButton(
            painter = painterResource(R.drawable.ic_github_24dp),
            contentDescription = stringResource(R.string.home_open_github),
            onClick = onOpenGithub
        )
    }
}

// Sphere position and radius inside the connect button PNGs, as fractions of image size.
private const val SPHERE_CENTER_X_FRACTION = 0.52f
private const val SPHERE_CENTER_Y_FRACTION = 0.575f
private const val SPHERE_RADIUS_FRACTION = 0.28f
private val ConnectImageSize: Dp = 340.dp
private val ConnectInfoAreaHeight: Dp = 92.dp
private val SphereTint = Color(0x33000000)

@Composable
private fun ConnectSection(
    uiState: HomeUiState,
    onToggleConnection: () -> Unit
) {
    val stateLabel = stringResource(
        if (uiState.isRunning) R.string.home_connected else R.string.home_connect
    )
    val connectLabel = stringResource(R.string.home_connect_button)
    val breathing = rememberInfiniteTransition(label = "connectBreathing")
    val breathPhase by breathing.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1300), RepeatMode.Reverse),
        label = "connectBreathPhase"
    )
    val breathScale = if (uiState.isConnecting) 1f + 0.035f * breathPhase else 1f
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .size(ConnectImageSize)
                .graphicsLayer {
                    scaleX = breathScale
                    scaleY = breathScale
                }
        ) {
            ConnectGlassSphere(
                stateLabel = stateLabel,
                connectLabel = connectLabel,
                onToggle = onToggleConnection
            )
            Crossfade(
                targetState = uiState.isRunning,
                animationSpec = tween(450),
                label = "connectImage"
            ) { running ->
                // Screen blend keeps the sphere interior see-through while rings and
                // highlights still glow over the frosted glass disc.
                Image(
                    painter = painterResource(
                        if (running) R.drawable.connected_green else R.drawable.connect_orange
                    ),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { blendMode = BlendMode.Screen }
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        // Fixed-height area so connect-state changes never shift the layout.
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxWidth()
                .height(ConnectInfoAreaHeight)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                GlassPill {
                    Text(
                        text = uiState.serverLabel
                            ?: stringResource(R.string.home_no_server_selected),
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 14.sp,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                    )
                }
                ExitInfoPill(uiState)
            }
        }
    }
}

/**
 * Circular frosted glass disc behind the connect sphere: the aligned blurred backdrop clipped to
 * the sphere circle, plus tint, shine, gradient rim and outer glow. Only taps inside the sphere
 * circle toggle the connection.
 */
@Composable
private fun ConnectGlassSphere(
    stateLabel: String,
    connectLabel: String,
    onToggle: () -> Unit
) {
    val backdrop = LocalGlassBackdrop.current
    var positionInRoot by remember { mutableStateOf(Offset.Zero) }
    var elementSize by remember { mutableStateOf(IntSize.Zero) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coordinates ->
                positionInRoot = coordinates.positionInRoot()
                elementSize = coordinates.size
            }
            .drawBehind {
                val center = Offset(
                    size.width * SPHERE_CENTER_X_FRACTION,
                    size.height * SPHERE_CENTER_Y_FRACTION
                )
                val radius = size.width * SPHERE_RADIUS_FRACTION
                // Soft outer glow around the sphere.
                drawCircle(
                    brush = Brush.verticalGradient(
                        listOf(
                            GlassColors.Orange.copy(alpha = 0.28f),
                            GlassColors.Orange.copy(alpha = 0.06f)
                        )
                    ),
                    center = center,
                    radius = radius + 3.dp.toPx(),
                    style = Stroke(width = 6.dp.toPx())
                )
                // Frosted glass disc: backdrop aligned to this element's screen position,
                // clipped to the sphere circle.
                clipPath(Path().apply { addOval(Rect(center = center, radius = radius)) }) {
                    drawBackdropRegion(backdrop, positionInRoot, elementSize)
                    drawRect(color = SphereTint)
                    drawRect(
                        brush = Brush.linearGradient(
                            listOf(Color(0x2EFFFFFF), Color(0x12FFFFFF), Color.Transparent)
                        ),
                        topLeft = Offset(center.x - radius, center.y - radius),
                        size = Size(radius * 2, radius * 1.4f)
                    )
                }
                // Gradient rim around the sphere.
                drawCircle(
                    brush = Brush.linearGradient(
                        colors = listOf(GlassColors.OrangeLight, GlassColors.Orange),
                        start = Offset(center.x - radius, center.y - radius),
                        end = Offset(center.x + radius, center.y + radius)
                    ),
                    center = center,
                    radius = radius - 1.dp.toPx(),
                    style = Stroke(width = 1.8.dp.toPx())
                )
            }
            .pointerInput(onToggle) {
                detectTapGestures { offset ->
                    val center = Offset(
                        size.width * SPHERE_CENTER_X_FRACTION,
                        size.height * SPHERE_CENTER_Y_FRACTION
                    )
                    if (isInsideCircle(
                            offset.x - center.x,
                            offset.y - center.y,
                            size.width * SPHERE_RADIUS_FRACTION
                        )
                    ) {
                        onToggle()
                    }
                }
            }
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = stateLabel
                onClick(label = connectLabel) {
                    onToggle()
                    true
                }
            }
    )
}

@Composable
private fun ExitInfoPill(uiState: HomeUiState) {
    val exitInfo = uiState.exitInfo ?: return
    val locale = LocalConfiguration.current.locales[0]
    val countryName = remember(exitInfo.country, locale) {
        exitInfo.country?.let { code ->
            Locale("", code).getDisplayCountry(Locale.forLanguageTag(locale.toLanguageTag()))
        }.orEmpty()
    }
    val exitDescription = stringResource(
        R.string.home_exit_location,
        countryName,
        exitInfo.ipAddress.orEmpty()
    )
    Spacer(Modifier.height(10.dp))
    GlassPill(
        modifier = Modifier.semantics(mergeDescendants = true) {
            contentDescription = exitDescription
        }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
        ) {
            Text(
                text = "${countryFlagEmoji(exitInfo.country)} $countryName",
                color = Color.White,
                fontSize = 14.sp
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = exitInfo.ipAddress.orEmpty(),
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 14.sp
            )
        }
    }
}

@Composable
private fun FeatureGrid(
    onOpenMyConfigs: () -> Unit,
    onComingSoon: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FeatureCard(
                painter = painterResource(R.drawable.ic_layers_24dp),
                title = stringResource(R.string.home_card_my_configs),
                modifier = Modifier.weight(1f),
                onClick = onOpenMyConfigs
            )
            FeatureCard(
                painter = painterResource(R.drawable.ic_fox_24dp),
                title = stringResource(R.string.home_card_foxy_vpn),
                modifier = Modifier.weight(1f),
                onClick = onComingSoon
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FeatureCard(
                painter = painterResource(R.drawable.ic_lantern_24dp),
                title = stringResource(R.string.home_card_lantern),
                modifier = Modifier.weight(1f),
                onClick = onComingSoon
            )
            FeatureCard(
                painter = painterResource(R.drawable.ic_shield_check_24dp),
                title = stringResource(R.string.home_card_clean_ip),
                modifier = Modifier.weight(1f),
                onClick = onComingSoon
            )
        }
    }
}

@Composable
private fun FeatureCard(
    painter: androidx.compose.ui.graphics.painter.Painter,
    title: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    GlassCard(
        modifier = modifier.heightIn(min = 90.dp),
        onClick = onClick
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    painter = painter,
                    contentDescription = null,
                    tint = Color.Unspecified,
                    modifier = Modifier.size(26.dp)
                )
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right_24dp),
                contentDescription = null,
                tint = GlassColors.Orange.copy(alpha = 0.8f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun HomeBottomBar(onComingSoon: () -> Unit) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    GlassPill(
        modifier = Modifier
            .fillMaxWidth()
            .height(76.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp)
        ) {
            DockItem(
                painter = painterResource(R.drawable.ic_home_24dp),
                label = stringResource(R.string.home_nav_home),
                index = 0,
                selectedIndex = selectedTab,
                onClick = { selectedTab = 0 },
                modifier = Modifier.weight(1f)
            )
            DockItem(
                painter = painterResource(R.drawable.ic_logcat_24dp),
                label = stringResource(R.string.home_nav_logs),
                index = 1,
                selectedIndex = selectedTab,
                onClick = {
                    selectedTab = 1
                    onComingSoon()
                },
                modifier = Modifier.weight(1f)
            )
            DockItem(
                painter = painterResource(R.drawable.ic_settings_24dp),
                label = stringResource(R.string.home_nav_settings),
                index = 2,
                selectedIndex = selectedTab,
                onClick = {
                    selectedTab = 2
                    onComingSoon()
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun DockItem(
    painter: androidx.compose.ui.graphics.painter.Painter,
    label: String,
    index: Int,
    selectedIndex: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isSelected = index == selectedIndex
    val tint = if (isSelected) GlassColors.Orange else Color.White.copy(alpha = 0.70f)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxHeight()
            .clickable(onClickLabel = label) { onClick() }
            .semantics(mergeDescendants = true) { this.selected = isSelected }
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                painter = painter,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                color = tint,
                fontSize = 11.sp
            )
            Spacer(Modifier.height(3.dp))
            // Always laid out so selection changes never shift the label.
            Box(
                modifier = Modifier
                    .width(18.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (isSelected) GlassColors.Orange else Color.Transparent)
            )
        }
    }
}
