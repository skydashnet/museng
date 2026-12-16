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
    val pemisahIos: Color,
    val teksUtama: Color,
    val teksSekunder: Color,
    val aksenUtama: Color,
    val aksenTint: Color,
    val teksPadaAksen: Color,
    val hijauTeks: Color,
    val hijauLatar: Color,
    val amberTeks: Color,
    val amberLatar: Color,
    val merahTeks: Color,
    val merahLatar: Color,
    val tintaPanel: Color,
    val bayanganManga: Color,
    val gelap: Boolean,
)

private val TokenTerang = TokenPermukaanMuse(
    latarUtama = Color(0xFFF3EDE0),
    kartuUtama = Color(0xFFFFFCF4),
    kartuSekunder = Color(0xFFE7DFCD),
    kacaLatar = Color(0xFFFFFCF4),
    kacaBatasAtas = Color(0xFF0B0B0E),
    batasHalus = Color(0xFFCBBFA6),
    pemisahIos = Color(0x450B0B0E),
    teksUtama = Color(0xFF0B0B0E),
    teksSekunder = Color(0xFF4A463E),
    aksenUtama = Color(0xFFD62828),
    aksenTint = Color(0xFF1D4E89),
    teksPadaAksen = Color(0xFFFFFFFF),
    hijauTeks = Color(0xFF1B6B3A),
    hijauLatar = Color(0xFFE4F2E7),
    amberTeks = Color(0xFFB45309),
    amberLatar = Color(0xFFFBF0D9),
    merahTeks = Color(0xFFC1121F),
    merahLatar = Color(0xFFFCE4E4),
    tintaPanel = Color(0xFF0B0B0E),
    bayanganManga = Color(0xFF0B0B0E),
    gelap = false,
)

private val TokenGelap = TokenPermukaanMuse(
    latarUtama = Color(0xFF000000),
    kartuUtama = Color(0xFF101014),
    kartuSekunder = Color(0xFF1A1A20),
    kacaLatar = Color(0xFF101014),
    kacaBatasAtas = Color(0xFFF2ECE0),
    batasHalus = Color(0xFF3A3834),
    pemisahIos = Color(0x55F2ECE0),
    teksUtama = Color(0xFFF5F0E4),
    teksSekunder = Color(0xFFB3ACA0),
    aksenUtama = Color(0xFFE63946),
    aksenTint = Color(0xFF6CA6CD),
    teksPadaAksen = Color(0xFFFFFFFF),
    hijauTeks = Color(0xFF4CAF76),
    hijauLatar = Color(0xFF0F2618),
    amberTeks = Color(0xFFE9B44C),
    amberLatar = Color(0xFF291E09),
    merahTeks = Color(0xFFFF6B6B),
    merahLatar = Color(0xFF2E1113),
    tintaPanel = Color(0xFFF0EAE0),
    bayanganManga = Color(0xFF2D2B27),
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
        fontWeight = FontWeight.ExtraBold,
        fontSize = 32.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.8).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 22.sp,
        lineHeight = 27.sp,
        letterSpacing = (-0.4).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 17.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.2).sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 19.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
)

private val BentukMuse = Shapes(
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(6.dp),
    large = RoundedCornerShape(8.dp),
    extraLarge = RoundedCornerShape(10.dp),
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
