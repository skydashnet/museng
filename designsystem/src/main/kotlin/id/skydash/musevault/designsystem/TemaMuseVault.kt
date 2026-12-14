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
    val gelap: Boolean,
)

private val TokenTerang = TokenPermukaanMuse(
    latarUtama = Color(0xFFF2F2F7),
    kartuUtama = Color(0xFFFFFFFF),
    kartuSekunder = Color(0xFFE5E5EA),
    kacaLatar = Color(0xEBFFFFFF),
    kacaBatasAtas = Color(0xFFFFFFFF),
    batasHalus = Color(0xFFD1D1D6),
    pemisahIos = Color(0x4D3C3C43),
    teksUtama = Color(0xFF0B0F17),
    teksSekunder = Color(0xFF5C6675),
    aksenUtama = Color(0xFF0062CC),
    aksenTint = Color(0xFF0062CC),
    teksPadaAksen = Color(0xFFFFFFFF),
    hijauTeks = Color(0xFF15803D),
    hijauLatar = Color(0xFFE7F6EC),
    amberTeks = Color(0xFFB45309),
    amberLatar = Color(0xFFFEF3C7),
    merahTeks = Color(0xFFC81E1E),
    merahLatar = Color(0xFFFEE2E2),
    gelap = false,
)

private val TokenGelap = TokenPermukaanMuse(
    latarUtama = Color(0xFF000000),
    kartuUtama = Color(0xFF14161A),
    kartuSekunder = Color(0xFF22252C),
    kacaLatar = Color(0xEA16181D),
    kacaBatasAtas = Color(0x33FFFFFF),
    batasHalus = Color(0xFF2C2F36),
    pemisahIos = Color(0x9938383A),
    teksUtama = Color(0xFFF5F7FA),
    teksSekunder = Color(0xFFA1A8B3),
    aksenUtama = Color(0xFF0B66D4),
    aksenTint = Color(0xFF3B9EFF),
    teksPadaAksen = Color(0xFFFFFFFF),
    hijauTeks = Color(0xFF30D158),
    hijauLatar = Color(0xFF0E2918),
    amberTeks = Color(0xFFFFB340),
    amberLatar = Color(0xFF2B1D07),
    merahTeks = Color(0xFFFF6961),
    merahLatar = Color(0xFF2C1012),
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
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.6).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.3).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.2).sp,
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
        lineHeight = 19.sp,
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
