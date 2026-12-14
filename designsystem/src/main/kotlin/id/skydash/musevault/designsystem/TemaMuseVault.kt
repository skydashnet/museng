package id.skydash.musevault.designsystem

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

@Immutable
data class TokenPermukaanMuse(
    val latarUtama: Color,
    val kartuUtama: Color,
    val kartuSekunder: Color,
    val kacaLatar: Color,
    val kacaBatasAtas: Color,
    val batasHalus: Color,
    val teksUtama: Color,
    val teksSekunder: Color,
    val aksenUtama: Color,
    val teksPadaAksen: Color,
    val hijauTeks: Color,
    val hijauLatar: Color,
    val amberTeks: Color,
    val amberLatar: Color,
    val merahTeks: Color,
    val merahLatar: Color,
    val gelap: Boolean,
)

private val TokenTerang = TokenPermukaanMuse(
    latarUtama = Color(0xFFF2F4F7),
    kartuUtama = Color(0xFFFFFFFF),
    kartuSekunder = Color(0xFFE9EEF5),
    kacaLatar = Color(0xECFFFFFF),
    kacaBatasAtas = Color(0xFFFFFFFF),
    batasHalus = Color(0xFFD9E1EC),
    teksUtama = Color(0xFF0F172A),
    teksSekunder = Color(0xFF475569),
    aksenUtama = Color(0xFF0066CC),
    teksPadaAksen = Color(0xFFFFFFFF),
    hijauTeks = Color(0xFF137333),
    hijauLatar = Color(0xFFE6F4EA),
    amberTeks = Color(0xFFB45309),
    amberLatar = Color(0xFFFEF3C7),
    merahTeks = Color(0xFFB91C1C),
    merahLatar = Color(0xFFFEE2E2),
    gelap = false,
)

private val TokenGelap = TokenPermukaanMuse(
    latarUtama = Color(0xFF0B0F14),
    kartuUtama = Color(0xFF141A22),
    kartuSekunder = Color(0xFF1C2430),
    kacaLatar = Color(0xEB18202B),
    kacaBatasAtas = Color(0x28FFFFFF),
    batasHalus = Color(0xFF273242),
    teksUtama = Color(0xFFF8FAFC),
    teksSekunder = Color(0xFF94A3B8),
    aksenUtama = Color(0xFF3898FF),
    teksPadaAksen = Color(0xFF08121E),
    hijauTeks = Color(0xFF4ADE80),
    hijauLatar = Color(0xFF132A1C),
    amberTeks = Color(0xFFFBBF24),
    amberLatar = Color(0xFF2C200D),
    merahTeks = Color(0xFFF87171),
    merahLatar = Color(0xFF2D1418),
    gelap = true,
)

val LocalTokenMuse = staticCompositionLocalOf { TokenTerang }

private val SkemaWarnaTerang = lightColorScheme(
    primary = TokenTerang.aksenUtama,
    onPrimary = TokenTerang.teksPadaAksen,
    background = TokenTerang.latarUtama,
    onBackground = TokenTerang.teksUtama,
    surface = TokenTerang.kartuUtama,
    onSurface = TokenTerang.teksUtama,
    surfaceVariant = TokenTerang.kartuSekunder,
    onSurfaceVariant = TokenTerang.teksSekunder,
    outline = TokenTerang.batasHalus,
    error = TokenTerang.merahTeks,
    onError = Color.White,
)

private val SkemaWarnaGelap = darkColorScheme(
    primary = TokenGelap.aksenUtama,
    onPrimary = TokenGelap.teksPadaAksen,
    background = TokenGelap.latarUtama,
    onBackground = TokenGelap.teksUtama,
    surface = TokenGelap.kartuUtama,
    onSurface = TokenGelap.teksUtama,
    surfaceVariant = TokenGelap.kartuSekunder,
    onSurfaceVariant = TokenGelap.teksSekunder,
    outline = TokenGelap.batasHalus,
    error = TokenGelap.merahTeks,
    onError = Color(0xFF08121E),
)

private val TipografiMuse = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.25).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 22.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
)

private val BentukMuse = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun TemaMuseVault(
    temaGelap: Boolean = isSystemInDarkTheme(),
    konten: @Composable () -> Unit,
) {
    val token = if (temaGelap) TokenGelap else TokenTerang
    val skema = if (temaGelap) SkemaWarnaGelap else SkemaWarnaTerang

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !temaGelap
                    isAppearanceLightNavigationBars = !temaGelap
                }
            }
        }
    }

    CompositionLocalProvider(LocalTokenMuse provides token) {
        MaterialTheme(
            colorScheme = skema,
            typography = TipografiMuse,
            shapes = BentukMuse,
            content = konten,
        )
    }
}
