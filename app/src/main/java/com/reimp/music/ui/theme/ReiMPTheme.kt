package com.reimp.music.ui.theme

import android.content.Context
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextGeometricTransform
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.reimp.music.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Bundled Google Sans Flex variable font configured with rounded (`ROND = 100`) axis,
 * matching PixelPlayer's signature Google Sans Rounded aesthetic cleanly offline.
 */
@OptIn(ExperimentalTextApi::class)
val GoogleSansFlexRounded = FontFamily(
    Font(
        resId = R.font.google_sans_flex,
        weight = FontWeight.Light,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(FontWeight.Light.weight),
            FontVariation.Setting("ROND", 100f),
        ),
    ),
    Font(
        resId = R.font.google_sans_flex,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(FontWeight.Normal.weight),
            FontVariation.Setting("ROND", 100f),
        ),
    ),
    Font(
        resId = R.font.google_sans_flex,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(FontWeight.Medium.weight),
            FontVariation.Setting("ROND", 100f),
        ),
    ),
    Font(
        resId = R.font.google_sans_flex,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(FontWeight.SemiBold.weight),
            FontVariation.Setting("ROND", 100f),
        ),
    ),
    Font(
        resId = R.font.google_sans_flex,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(FontWeight.Bold.weight),
            FontVariation.Setting("ROND", 100f),
        ),
    ),
    Font(
        resId = R.font.google_sans_flex,
        weight = FontWeight.ExtraBold,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(FontWeight.ExtraBold.weight),
            FontVariation.Setting("ROND", 100f),
        ),
    ),
)

@OptIn(ExperimentalTextApi::class)
val GoogleSansFlexWide = FontFamily(
    Font(
        resId = R.font.google_sans_flex,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(700),
            FontVariation.width(125f),
            FontVariation.Setting("ROND", 100f),
        ),
    ),
)

/**
 * PixelPlayer-style wide-extended Google Sans Flex display title ("Your\nMix").
 */
val HeroMixTextStyle = TextStyle(
    fontFamily = GoogleSansFlexWide,
    fontWeight = FontWeight.Bold,
    fontSize = 52.sp,
    textGeometricTransform = TextGeometricTransform(scaleX = 1.24f),
    letterSpacing = (-0.025).em,
    lineHeight = 0.94.em,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
)

@Immutable
data class PlayerColors(
    val surface: Color,
    val accent: Color,
    val onAccent: Color,
    val controlContainer: Color,
    val dockContainer: Color,
    val tertiaryAccent: Color,
    val onTertiaryAccent: Color,
    val onSurface: Color,
    val onSurfaceMuted: Color,
)

val DefaultPlayerColors = PlayerColors(
    surface = Color(0xFF56263E),
    accent = Color(0xFFE7BDCE),
    onAccent = Color(0xFF3E192B),
    controlContainer = Color(0xFF723E58),
    dockContainer = Color(0xFF3B182A),
    tertiaryAccent = Color(0xFFC9D7B7),
    onTertiaryAccent = Color(0xFF223018),
    onSurface = Color(0xFFFDF2F6),
    onSurfaceMuted = Color(0xCCFAEAF0),
)

val LocalPlayerColors = staticCompositionLocalOf { DefaultPlayerColors }

val PixelObsidianDarkScheme = darkColorScheme(
    primary = Color(0xFFBAC8FF),
    onPrimary = Color(0xFF14275B),
    primaryContainer = Color(0xFF283D78),
    onPrimaryContainer = Color(0xFFDEE4FF),
    secondary = Color(0xFFC2C6DC),
    onSecondary = Color(0xFF2B3042),
    secondaryContainer = Color(0xFF393E58),
    onSecondaryContainer = Color(0xFFE0E4FA),
    tertiary = Color(0xFFE5BAD8),
    onTertiary = Color(0xFF44263D),
    tertiaryContainer = Color(0xFF5C3D54),
    onTertiaryContainer = Color(0xFFFFD8F1),
    background = Color(0xFF0D0F16),
    onBackground = Color(0xFFE6E8F2),
    surface = Color(0xFF0D0F16),
    onSurface = Color(0xFFE6E8F2),
    surfaceVariant = Color(0xFF1D202C),
    onSurfaceVariant = Color(0xFF9EA4B8),
    surfaceContainerLowest = Color(0xFF090B10),
    surfaceContainerLow = Color(0xFF141721),
    surfaceContainer = Color(0xFF181B26),
    surfaceContainerHigh = Color(0xFF212533),
    surfaceContainerHighest = Color(0xFF2C3142),
    outline = Color(0xFF6B7186),
    outlineVariant = Color(0xFF34394B),
)

private val ExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

private val ExpressiveTypography = Typography(
    displayLarge = TextStyle(fontFamily = GoogleSansFlexRounded, fontSize = 46.sp, lineHeight = 52.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp),
    displayMedium = TextStyle(fontFamily = GoogleSansFlexRounded, fontSize = 38.sp, lineHeight = 44.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
    displaySmall = TextStyle(fontFamily = GoogleSansFlexRounded, fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
    headlineLarge = TextStyle(fontFamily = GoogleSansFlexRounded, fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.SemiBold),
    headlineMedium = TextStyle(fontFamily = GoogleSansFlexRounded, fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold),
    headlineSmall = TextStyle(fontFamily = GoogleSansFlexRounded, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
    titleLarge = TextStyle(fontFamily = GoogleSansFlexRounded, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontFamily = GoogleSansFlexRounded, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium),
    titleSmall = TextStyle(fontFamily = GoogleSansFlexRounded, fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontFamily = GoogleSansFlexRounded, fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontFamily = GoogleSansFlexRounded, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontFamily = GoogleSansFlexRounded, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontFamily = GoogleSansFlexRounded, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.2.sp),
    labelMedium = TextStyle(fontFamily = GoogleSansFlexRounded, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontFamily = GoogleSansFlexRounded, fontSize = 10.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.4.sp),
)

private fun hslColor(h: Float, s: Float, l: Float): Color =
    Color(ColorUtils.HSLToColor(floatArrayOf((h % 360f + 360f) % 360f, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))))

private suspend fun extractPlayerColorsFromArtwork(context: Context, artworkUrl: String): PlayerColors =
    withContext(Dispatchers.IO) {
        if (artworkUrl.isBlank()) return@withContext DefaultPlayerColors
        try {
            val loader = ImageLoader(context)
            val req = ImageRequest.Builder(context)
                .data(artworkUrl)
                .allowHardware(false)
                .size(128)
                .build()
            val result = loader.execute(req) as? SuccessResult ?: return@withContext DefaultPlayerColors
            val bitmap = (result.drawable as? BitmapDrawable)?.bitmap ?: return@withContext DefaultPlayerColors
            val palette = Palette.from(bitmap).generate()
            val seed = palette.getVibrantColor(
                palette.getDarkVibrantColor(
                    palette.getDominantColor(DefaultPlayerColors.surface.toArgb()),
                ),
            )
            val hsl = FloatArray(3)
            ColorUtils.colorToHSL(seed, hsl)
            val hue = hsl[0]
            val baseSat = hsl[1].coerceIn(0.32f, 0.56f)

            PlayerColors(
                surface = hslColor(hue, baseSat, 0.24f),
                accent = hslColor(hue, (baseSat * 0.95f).coerceIn(0.35f, 0.65f), 0.84f),
                onAccent = hslColor(hue, baseSat, 0.16f),
                controlContainer = hslColor(hue, baseSat * 0.85f, 0.34f),
                dockContainer = hslColor(hue, baseSat * 0.95f, 0.15f),
                tertiaryAccent = hslColor(hue + 145f, 0.34f, 0.80f),
                onTertiaryAccent = hslColor(hue + 145f, 0.40f, 0.14f),
                onSurface = hslColor(hue, 0.22f, 0.96f),
                onSurfaceMuted = hslColor(hue, 0.18f, 0.84f).copy(alpha = 0.78f),
            )
        } catch (_: Exception) {
            DefaultPlayerColors
        }
    }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ReiMPTheme(
    artworkUrl: String? = null,
    useDynamicSystemColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    var targetPlayerColors by remember { mutableStateOf(DefaultPlayerColors) }

    LaunchedEffect(artworkUrl) {
        targetPlayerColors = if (!artworkUrl.isNullOrBlank()) {
            extractPlayerColorsFromArtwork(context, artworkUrl)
        } else {
            DefaultPlayerColors
        }
    }

    val animSpec = tween<Color>(durationMillis = 480)
    val surface by animateColorAsState(targetPlayerColors.surface, animSpec, label = "pSurface")
    val accent by animateColorAsState(targetPlayerColors.accent, animSpec, label = "pAccent")
    val onAccent by animateColorAsState(targetPlayerColors.onAccent, animSpec, label = "pOnAccent")
    val controlContainer by animateColorAsState(targetPlayerColors.controlContainer, animSpec, label = "pControl")
    val dockContainer by animateColorAsState(targetPlayerColors.dockContainer, animSpec, label = "pDock")
    val tertiaryAccent by animateColorAsState(targetPlayerColors.tertiaryAccent, animSpec, label = "pTertiary")

    val animatedPlayerColors = targetPlayerColors.copy(
        surface = surface,
        accent = accent,
        onAccent = onAccent,
        controlContainer = controlContainer,
        dockContainer = dockContainer,
        tertiaryAccent = tertiaryAccent,
    )

    val chromeScheme: ColorScheme = remember(useDynamicSystemColor) {
        if (useDynamicSystemColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                val dyn = dynamicDarkColorScheme(context)
                dyn.copy(
                    background = Color(0xFF0D0F16),
                    surface = Color(0xFF0D0F16),
                    surfaceContainerLowest = Color(0xFF090B10),
                    surfaceContainerLow = Color(0xFF141721),
                    surfaceContainer = Color(0xFF181B26),
                    surfaceContainerHigh = Color(0xFF212533),
                    surfaceContainerHighest = Color(0xFF2C3142),
                )
            }.getOrDefault(PixelObsidianDarkScheme)
        } else {
            PixelObsidianDarkScheme
        }
    }

    CompositionLocalProvider(LocalPlayerColors provides animatedPlayerColors) {
        MaterialExpressiveTheme(
            colorScheme = chromeScheme,
            motionScheme = MotionScheme.expressive(),
            shapes = ExpressiveShapes,
            typography = ExpressiveTypography,
            content = content,
        )
    }
}
