package com.reimp.music.ui.theme

import android.content.Context
import android.graphics.drawable.BitmapDrawable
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

val DefaultDarkScheme = darkColorScheme(
    primary = Color(0xFFD0BCFF),
    onPrimary = Color(0xFF381E72),
    primaryContainer = Color(0xFF4F378B),
    onPrimaryContainer = Color(0xFFEADDFF),
    secondary = Color(0xFFCCC2DC),
    onSecondary = Color(0xFF332D41),
    secondaryContainer = Color(0xFF4A4458),
    onSecondaryContainer = Color(0xFFE8DEF8),
    tertiary = Color(0xFFEFB8C8),
    onTertiary = Color(0xFF492532),
    tertiaryContainer = Color(0xFF633B48),
    onTertiaryContainer = Color(0xFFFFD8E4),
    background = Color(0xFF121016),
    onBackground = Color(0xFFE6E0E9),
    surface = Color(0xFF121016),
    onSurface = Color(0xFFE6E0E9),
    surfaceVariant = Color(0xFF211D28),
    onSurfaceVariant = Color(0xFFCAC4D0),
    surfaceContainerLow = Color(0xFF1A1720),
    surfaceContainer = Color(0xFF211D28),
    surfaceContainerHigh = Color(0xFF2B2634),
    surfaceContainerHighest = Color(0xFF363041),
    outlineVariant = Color(0xFF49454F),
)

private val ExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

private val ExpressiveTypography = Typography(
    displaySmall = TextStyle(fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.3).sp),
    headlineSmall = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
    titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold),
    labelMedium = TextStyle(fontSize = 11.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold),
    labelSmall = TextStyle(fontSize = 10.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold),
)

private suspend fun extractSchemeFromArtwork(context: Context, artworkUrl: String): ColorScheme =
    withContext(Dispatchers.IO) {
        if (artworkUrl.isBlank()) return@withContext DefaultDarkScheme
        try {
            val loader = ImageLoader(context)
            val req = ImageRequest.Builder(context)
                .data(artworkUrl)
                .allowHardware(false)
                .size(128)
                .build()
            val result = loader.execute(req) as? SuccessResult ?: return@withContext DefaultDarkScheme
            val bitmap = (result.drawable as? BitmapDrawable)?.bitmap ?: return@withContext DefaultDarkScheme
            val palette = Palette.from(bitmap).generate()
            val seed = palette.getVibrantColor(
                palette.getLightVibrantColor(
                    palette.getDominantColor(DefaultDarkScheme.primary.toArgb()),
                ),
            )
            val hsl = FloatArray(3)
            ColorUtils.colorToHSL(seed, hsl)
            val hue = hsl[0]
            val sat = hsl[1].coerceIn(0.42f, 0.85f)

            fun hslColor(h: Float, s: Float, l: Float): Color =
                Color(ColorUtils.HSLToColor(floatArrayOf((h + 360f) % 360f, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))))

            DefaultDarkScheme.copy(
                primary = hslColor(hue, sat, 0.78f),
                onPrimary = hslColor(hue, sat, 0.18f),
                primaryContainer = hslColor(hue, sat * 0.85f, 0.30f),
                onPrimaryContainer = hslColor(hue, 0.90f, 0.92f),
                secondary = hslColor(hue + 28f, sat * 0.55f, 0.76f),
                secondaryContainer = hslColor(hue + 28f, sat * 0.45f, 0.27f),
                onSecondaryContainer = hslColor(hue + 28f, 0.65f, 0.90f),
                tertiary = hslColor(hue + 68f, sat * 0.65f, 0.80f),
                tertiaryContainer = hslColor(hue + 68f, sat * 0.55f, 0.29f),
                onTertiaryContainer = hslColor(hue + 68f, 0.75f, 0.92f),
                background = hslColor(hue, 0.20f, 0.06f),
                surface = hslColor(hue, 0.20f, 0.06f),
                surfaceContainerLow = hslColor(hue, 0.20f, 0.09f),
                surfaceContainer = hslColor(hue, 0.20f, 0.12f),
                surfaceContainerHigh = hslColor(hue, 0.20f, 0.16f),
                surfaceContainerHighest = hslColor(hue, 0.20f, 0.21f),
            )
        } catch (_: Exception) {
            DefaultDarkScheme
        }
    }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ReiMPTheme(
    artworkUrl: String? = null,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    var targetScheme by remember { mutableStateOf(DefaultDarkScheme) }

    LaunchedEffect(artworkUrl) {
        if (!artworkUrl.isNullOrBlank()) {
            targetScheme = extractSchemeFromArtwork(context, artworkUrl)
        } else {
            targetScheme = DefaultDarkScheme
        }
    }

    val animSpec = tween<Color>(durationMillis = 500)
    val primary by animateColorAsState(targetScheme.primary, animSpec, label = "primary")
    val primaryContainer by animateColorAsState(targetScheme.primaryContainer, animSpec, label = "primaryContainer")
    val background by animateColorAsState(targetScheme.background, animSpec, label = "background")
    val surfaceContainer by animateColorAsState(targetScheme.surfaceContainer, animSpec, label = "surfaceContainer")
    val surfaceContainerHigh by animateColorAsState(targetScheme.surfaceContainerHigh, animSpec, label = "surfaceContainerHigh")

    val animatedScheme = targetScheme.copy(
        primary = primary,
        primaryContainer = primaryContainer,
        background = background,
        surface = background,
        surfaceContainer = surfaceContainer,
        surfaceContainerHigh = surfaceContainerHigh,
    )

    MaterialExpressiveTheme(
        colorScheme = animatedScheme,
        motionScheme = MotionScheme.expressive(),
        shapes = ExpressiveShapes,
        typography = ExpressiveTypography,
        content = content,
    )
}
