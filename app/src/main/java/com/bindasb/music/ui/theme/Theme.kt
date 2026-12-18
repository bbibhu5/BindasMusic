package com.bindasb.music.ui.theme

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bindasb.music.data.MusicSettings
import com.bindasb.music.data.ThemeMode

val ExpressiveCyan = Color(0xFF38BDF8)
val ExpressivePink = Color(0xFFF472B6)
val ExpressiveViolet = Color(0xFFA78BFA)
val ExpressiveEmerald = Color(0xFF34D399)
val ExpressiveAmber = Color(0xFFFBBF24)

val LocalMusicSettings = compositionLocalOf { MusicSettings() }

private val DarkFallback = darkColorScheme(
    primary = Color(0xFFD0BCFF),
    onPrimary = Color(0xFF21005D),
    secondary = Color(0xFF38BDF8),
    tertiary = Color(0xFFF472B6),
    background = Color(0xFF0A0D18),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF13182A),
    onSurface = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF94A3B8)
)

private val LightFallback = lightColorScheme(
    primary = Color(0xFF6750A4),
    onPrimary = Color.White,
    secondary = Color(0xFF0284C7),
    tertiary = Color(0xFFDB2777),
    background = Color(0xFFF5F7FC),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    onSurfaceVariant = Color(0xFF475569)
)

private val ExpressiveTypography = Typography(
    headlineLarge = TextStyle(fontWeight = FontWeight.ExtraBold, fontSize = 30.sp, lineHeight = 36.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 19.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 18.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 15.sp)
)

@Composable
fun BindasMusicTheme(
    settings: MusicSettings,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val dark = when (settings.themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    var scheme = when {
        settings.dynamicMonet && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        dark -> DarkFallback
        else -> LightFallback
    }
    if (settings.themeMode == ThemeMode.AMOLED) {
        scheme = scheme.copy(background = Color.Black, surface = Color(0xFF0A0A0F))
    }

    CompositionLocalProvider(
        LocalMusicSettings provides settings,
        LocalContentColor provides scheme.onSurface
    ) {
        MaterialTheme(colorScheme = scheme, typography = ExpressiveTypography, content = content)
    }
}

@Composable
fun WavefoldBackdrop(content: @Composable BoxScope.() -> Unit) {
    val bg = MaterialTheme.colorScheme.background
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val amoled = LocalMusicSettings.current.themeMode == ThemeMode.AMOLED

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
            .drawWithCache {
                val topGlow = Brush.radialGradient(
                    colors = listOf(primary.copy(alpha = if (amoled) 0.08f else 0.22f), Color.Transparent),
                    center = Offset(size.width * 0.15f, size.height * 0.12f),
                    radius = size.maxDimension * 0.65f
                )
                val bottomGlow = Brush.radialGradient(
                    colors = listOf(tertiary.copy(alpha = if (amoled) 0.06f else 0.16f), Color.Transparent),
                    center = Offset(size.width * 0.85f, size.height * 0.78f),
                    radius = size.maxDimension * 0.55f
                )
                onDrawBehind {
                    drawRect(topGlow)
                    drawRect(bottomGlow)
                }
            },
        content = content
    )
}

@Composable
fun FrostedCard(
    modifier: Modifier = Modifier,
    shape: Shape? = null,
    tint: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val settings = LocalMusicSettings.current
    val resolvedShape = shape ?: RoundedCornerShape(settings.cornerRadiusDp.dp)
    val base = MaterialTheme.colorScheme.surface
    val alpha = (0.58f + settings.glassIntensity * 0.30f).coerceIn(0.45f, 0.92f)
    val fill = if (tint != null) {
        Brush.linearGradient(
            listOf(tint.copy(alpha = 0.24f), base.copy(alpha = alpha))
        )
    } else {
        Brush.linearGradient(
            listOf(base.copy(alpha = alpha), base.copy(alpha = (alpha - 0.12f).coerceAtLeast(0.35f)))
        )
    }

    val clickableMod = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    Box(
        modifier = modifier
            .clip(resolvedShape)
            .background(fill)
            .then(clickableMod),
        content = {
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
                content()
            }
        }
    )
}
