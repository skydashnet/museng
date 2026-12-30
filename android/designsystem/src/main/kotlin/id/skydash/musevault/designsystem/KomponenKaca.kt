package id.skydash.musevault.designsystem

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

class PenangkapLatarBlur internal constructor(
    internal val lapisanLatar: GraphicsLayer,
)

@Composable
fun rememberPenangkapLatarBlur(): PenangkapLatarBlur {
    val lapisan = rememberGraphicsLayer()
    return remember(lapisan) { PenangkapLatarBlur(lapisan) }
}

fun Modifier.tangkapLatarKaca(penangkap: PenangkapLatarBlur): Modifier = this

@Composable
fun ingatBentukKoma(
    potongKananAtas: Dp = 14.dp,
    potongKiriBawah: Dp = 14.dp,
    potongSudutLain: Dp = 2.dp,
): Shape {
    val densitas = LocalDensity.current
    val kaPx = with(densitas) { potongKananAtas.toPx() }
    val kbPx = with(densitas) { potongKiriBawah.toPx() }
    val lainPx = with(densitas) { potongSudutLain.toPx() }
    return remember(kaPx, kbPx, lainPx) {
        GenericShape { size, _ ->
            val w = size.width
            val h = size.height
            val ka = kaPx.coerceAtMost(minOf(w, h) * 0.35f)
            val kb = kbPx.coerceAtMost(minOf(w, h) * 0.35f)
            val kl = lainPx.coerceAtMost(minOf(w, h) * 0.15f)
            moveTo(kl, 0f)
            lineTo(w - ka, 0f)
            lineTo(w, ka)
            lineTo(w, h - kl)
            lineTo(w - kl, h)
            lineTo(kb, h)
            lineTo(0f, h - kb)
            lineTo(0f, kl)
            close()
        }
    }
}

@Composable
fun ingatBentukJajarGenjang(kemiringan: Dp = 9.dp): Shape {
    val densitas = LocalDensity.current
    val miringPx = with(densitas) { kemiringan.toPx() }
    return remember(miringPx) {
        GenericShape { size, _ ->
            val w = size.width
            val h = size.height
            val m = miringPx.coerceAtMost(w * 0.25f)
            moveTo(m, 0f)
            lineTo(w, 0f)
            lineTo(w - m, h)
            lineTo(0f, h)
            close()
        }
    }
}

@Composable
fun ingatBentukSegiDelapan(potong: Dp = 10.dp): Shape {
    val densitas = LocalDensity.current
    val pPx = with(densitas) { potong.toPx() }
    return remember(pPx) {
        GenericShape { size, _ ->
            val w = size.width
            val h = size.height
            val p = pPx.coerceAtMost(minOf(w, h) * 0.34f)
            moveTo(p, 0f)
            lineTo(w - p, 0f)
            lineTo(w, p)
            lineTo(w, h - p)
            lineTo(w - p, h)
            lineTo(p, h)
            lineTo(0f, h - p)
            lineTo(0f, p)
            close()
        }
    }
}

@Composable
fun ingatBentukGelembungBicara(
    potongSudut: Dp = 6.dp,
    tinggiEkor: Dp = 6.dp,
): Shape {
    val densitas = LocalDensity.current
    val pPx = with(densitas) { potongSudut.toPx() }
    val ekorPx = with(densitas) { tinggiEkor.toPx() }
    return remember(pPx, ekorPx) {
        GenericShape { size, _ ->
            val w = size.width
            val hBadan = (size.height - ekorPx).coerceAtLeast(10f)
            val p = pPx.coerceAtMost(minOf(w, hBadan) * 0.3f)
            val ekorMulai = (w * 0.14f).coerceAtLeast(p + 4f)
            val ekorUjung = (ekorMulai - ekorPx * 0.9f).coerceAtLeast(2f)
            val ekorAkhir = (ekorMulai + ekorPx * 1.4f).coerceAtMost(w - p - 4f)

            moveTo(p, 0f)
            lineTo(w - p, 0f)
            lineTo(w, p)
            lineTo(w, hBadan - p)
            lineTo(w - p, hBadan)
            lineTo(ekorAkhir, hBadan)
            lineTo(ekorUjung, size.height)
            lineTo(ekorMulai, hBadan)
            lineTo(p, hBadan)
            lineTo(0f, hBadan - p)
            lineTo(0f, p)
            close()
        }
    }
}

object CachePolaMangaController {
    internal var onTrim: ((Boolean) -> Unit)? = null
    fun bersihkanCacheMemori(hapusSemua: Boolean) {
        onTrim?.invoke(hapusSemua)
    }
}

private object CachePolaManga {
    private val cacheArsir = LruCache<String, ShaderBrush>(10)
    private val cacheHalftone = LruCache<String, ShaderBrush>(10)
    private val cacheAvatar = LruCache<String, ImageBitmap>(12)

    init {
        CachePolaMangaController.onTrim = { hapusSemua ->
            if (hapusSemua) {
                cacheAvatar.evictAll()
                cacheArsir.evictAll()
                cacheHalftone.evictAll()
            } else {
                cacheAvatar.trimToSize(4)
                cacheArsir.trimToSize(4)
                cacheHalftone.trimToSize(4)
            }
        }
    }

    fun ambilAvatarTerskala(path: String, stampModif: Long, targetPx: Int): ImageBitmap? {
        val targetAman = targetPx.coerceIn(72, 160)
        val kunci = "$path:$stampModif:$targetAman"
        cacheAvatar.get(kunci)?.let { return it }

        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, boundsOpts)
        val srcW = boundsOpts.outWidth
        val srcH = boundsOpts.outHeight
        if (srcW <= 0 || srcH <= 0) return null

        var sample = 1
        while ((srcW / (sample * 2)) >= targetAman && (srcH / (sample * 2)) >= targetAman) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        val decoded = BitmapFactory.decodeFile(path, decodeOpts) ?: return null
        val finalBmp = if (decoded.width > targetAman * 2 || decoded.height > targetAman * 2) {
            val scale = targetAman.toFloat() / maxOf(decoded.width, decoded.height).toFloat()
            val nw = (decoded.width * scale).roundToInt().coerceAtLeast(1)
            val nh = (decoded.height * scale).roundToInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(decoded, nw, nh, true)
            if (scaled !== decoded) decoded.recycle()
            scaled
        } else {
            decoded
        }
        val img = finalBmp.asImageBitmap()
        cacheAvatar.put(kunci, img)
        return img
    }

    fun ambilBrushArsir(stepPx: Int, strokePx: Float, warna: Color): ShaderBrush {
        val stepAman = stepPx.coerceIn(6, 64)
        val strokeTenths = (strokePx * 10f).roundToInt().coerceAtLeast(1)
        val argb = warna.toArgb()
        val kunci = "$stepAman:$strokeTenths:$argb"
        cacheArsir.get(kunci)?.let { return it }

        val tile = ImageBitmap(stepAman, stepAman)
        val canvas = Canvas(tile)
        val paint = Paint().apply {
            color = warna
            strokeWidth = strokePx
            style = PaintingStyle.Stroke
            isAntiAlias = true
        }
        val s = stepAman.toFloat()
        canvas.drawLine(Offset(0f, s), Offset(s, 0f), paint)
        canvas.drawLine(Offset(-s, s), Offset(s, -s), paint)
        canvas.drawLine(Offset(0f, s * 2f), Offset(s * 2f, 0f), paint)

        val brush = ShaderBrush(ImageShader(tile, TileMode.Repeated, TileMode.Repeated))
        cacheArsir.put(kunci, brush)
        return brush
    }

    fun ambilBrushHalftone(stepPx: Int, radiusPx: Float, warna: Color): ShaderBrush {
        val stepAman = stepPx.coerceIn(8, 96)
        val radTenths = (radiusPx * 10f).roundToInt().coerceAtLeast(5)
        val argb = warna.toArgb()
        val kunci = "$stepAman:$radTenths:$argb"
        cacheHalftone.get(kunci)?.let { return it }

        val w = stepAman
        val h = stepAman * 2
        val tile = ImageBitmap(w, h)
        val canvas = Canvas(tile)
        val paint = Paint().apply {
            color = warna
            style = PaintingStyle.Fill
            isAntiAlias = true
        }
        val s = stepAman.toFloat()
        canvas.drawCircle(Offset(s * 0.25f, s * 0.5f), radiusPx, paint)
        canvas.drawCircle(Offset(s * 0.75f, s * 1.5f), radiusPx, paint)

        val brush = ShaderBrush(ImageShader(tile, TileMode.Repeated, TileMode.Repeated))
        cacheHalftone.put(kunci, brush)
        return brush
    }
}

fun Modifier.panelManga(
    bentuk: Shape,
    warnaLatar: Color,
    warnaGaris: Color,
    warnaBayangan: Color,
    jarakBayangan: Dp = 4.dp,
    tebalGaris: Dp = 1.8.dp,
    arsirBayangan: Boolean = true,
    klipKonten: Boolean = false,
): Modifier = if (klipKonten) {
    this
        .drawWithCache {
            val jarakPx = if (jarakBayangan > 0.dp) jarakBayangan.toPx() else 0f
            val outline = bentuk.createOutline(size, layoutDirection, this)
            onDrawBehind {
                if (jarakPx > 0f) {
                    translate(left = jarakPx, top = jarakPx) {
                        drawOutline(outline = outline, color = warnaBayangan)
                    }
                }
            }
        }
        .clip(bentuk)
        .drawWithCache {
            val tebalPx = if (tebalGaris > 0.dp) tebalGaris.toPx() else 0f
            val outline = bentuk.createOutline(size, layoutDirection, this)
            val stroke = if (tebalPx > 0f) Stroke(width = tebalPx) else null
            onDrawWithContent {
                drawOutline(outline = outline, color = warnaLatar)
                drawContent()
                if (stroke != null) {
                    drawOutline(outline = outline, color = warnaGaris, style = stroke)
                }
            }
        }
} else {
    this.drawWithCache {
        val jarakPx = if (jarakBayangan > 0.dp) jarakBayangan.toPx() else 0f
        val tebalPx = if (tebalGaris > 0.dp) tebalGaris.toPx() else 0f
        val outline = bentuk.createOutline(size, layoutDirection, this)
        val stroke = if (tebalPx > 0f) Stroke(width = tebalPx) else null
        onDrawWithContent {
            if (jarakPx > 0f) {
                translate(left = jarakPx, top = jarakPx) {
                    drawOutline(outline = outline, color = warnaBayangan)
                }
            }
            drawOutline(outline = outline, color = warnaLatar)
            drawContent()
            if (stroke != null) {
                drawOutline(outline = outline, color = warnaGaris, style = stroke)
            }
        }
    }
}

fun Modifier.garisKecepatanManga(
    warnaGaris: Color,
    jumlahGaris: Int = 34,
    panjangMaksFraksi: Float = 0.28f,
): Modifier = this.drawWithCache {
    if (size.width <= 1f || size.height <= 1f) {
        return@drawWithCache onDrawBehind {}
    }
    val skalaBitmap = 0.5f
    val bw = (size.width * skalaBitmap).roundToInt().coerceAtLeast(2)
    val bh = (size.height * skalaBitmap).roundToInt().coerceAtLeast(2)
    val gambar = ImageBitmap(bw, bh)
    val canvas = Canvas(gambar)
    val cat = Paint().apply {
        isAntiAlias = true
        strokeCap = StrokeCap.Round
        style = PaintingStyle.Stroke
    }
    val cx = bw * 0.54f
    val cy = bh * 0.44f
    val radiusLuar = maxOf(bw, bh) * 0.85f
    val stepSudut = (2.0 * PI) / jumlahGaris.coerceAtLeast(12)
    val warnaTebal = warnaGaris.copy(alpha = 0.16f)
    val warnaTipis = warnaGaris.copy(alpha = 0.09f)
    val tebalPx = (2.2.dp.toPx() * skalaBitmap).coerceAtLeast(1f)
    val tipisPx = (1.1.dp.toPx() * skalaBitmap).coerceAtLeast(0.8f)

    for (i in 0 until jumlahGaris) {
        val sudut = i * stepSudut + (if (i % 3 == 0) 0.04 else -0.02)
        val panjangRatio = when (i % 4) {
            0 -> panjangMaksFraksi
            1 -> panjangMaksFraksi * 0.62f
            2 -> panjangMaksFraksi * 0.84f
            else -> panjangMaksFraksi * 0.48f
        }
        val radiusDalam = radiusLuar * (1f - panjangRatio)
        val cosS = cos(sudut).toFloat()
        val sinS = sin(sudut).toFloat()
        cat.color = if (i % 2 == 0) warnaTebal else warnaTipis
        cat.strokeWidth = if (i % 3 == 0) tebalPx else tipisPx
        canvas.drawLine(
            Offset(cx + radiusDalam * cosS, cy + radiusDalam * sinS),
            Offset(cx + radiusLuar * cosS, cy + radiusLuar * sinS),
            cat,
        )
    }

    val dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt())
    onDrawBehind {
        drawImage(image = gambar, dstSize = dstSize)
    }
}

fun Modifier.halftoneManga(
    warnaTitik: Color,
    jarakTitik: Dp = 9.dp,
    radiusTitik: Dp = 1.1.dp,
    pojokKananAtas: Boolean = false,
): Modifier = this.drawWithCache {
    if (size.width <= 1f || size.height <= 1f) {
        return@drawWithCache onDrawBehind {}
    }
    if (!pojokKananAtas) {
        val brushHalftone = CachePolaManga.ambilBrushHalftone(
            stepPx = jarakTitik.toPx().roundToInt().coerceAtLeast(10),
            radiusPx = radiusTitik.toPx().coerceAtLeast(1f),
            warna = warnaTitik,
        )
        onDrawBehind {
            drawRect(brush = brushHalftone)
        }
    } else {
        val skalaBitmap = 0.5f
        val areaW = size.width * 0.82f
        val areaH = size.height * 0.82f
        val bw = (areaW * skalaBitmap).roundToInt().coerceAtLeast(2)
        val bh = (areaH * skalaBitmap).roundToInt().coerceAtLeast(2)
        val offsetKiriPx = (size.width - areaW).roundToInt().coerceAtLeast(0)

        val gambar = ImageBitmap(bw, bh)
        val canvas = Canvas(gambar)
        val cat = Paint().apply {
            isAntiAlias = true
            style = PaintingStyle.Fill
        }
        val step = jarakTitik.toPx().coerceAtLeast(8f)
        val radiusBase = radiusTitik.toPx().coerceAtLeast(1f)
        val marginPojok = 16.dp.toPx()
        val cols = (size.width / step).toInt() + 1
        val rows = (size.height / step).toInt() + 1
        val asalX = size.width - areaW
        for (r in 0..rows) {
            val y = r * step
            val fy = (1f - (y / size.height)).coerceIn(0f, 1f)
            if (fy <= 0.10f) continue
            val offsetBaris = if (r % 2 == 1) step * 0.5f else 0f
            for (c in 0..cols) {
                val x = c * step + offsetBaris
                if (x < asalX || x > size.width - 2f || y > areaH || y < 2f) continue
                if ((size.width - x) + y < marginPojok) continue
                val fx = (x / size.width).coerceIn(0f, 1f)
                val skala = (fx * fy).coerceIn(0f, 1f)
                if (skala > 0.10f) {
                    cat.color = warnaTitik.copy(alpha = warnaTitik.alpha * skala)
                    canvas.drawCircle(
                        Offset((x - asalX) * skalaBitmap, y * skalaBitmap),
                        radiusBase * (0.55f + 0.65f * skala) * skalaBitmap,
                        cat,
                    )
                }
            }
        }
        val dstOffset = IntOffset(offsetKiriPx, 0)
        val dstSize = IntSize(areaW.roundToInt().coerceAtLeast(1), areaH.roundToInt().coerceAtLeast(1))
        onDrawBehind {
            drawImage(image = gambar, dstOffset = dstOffset, dstSize = dstSize)
        }
    }
}

@Composable
fun Modifier.efekKacaCair(
    bentuk: Shape,
    penangkapLatar: PenangkapLatarBlur? = null,
    radiusBlur: Dp = 24.dp,
    tintOpsional: Color = Color.Transparent,
    elevasiBayangan: Dp = 3.5.dp,
    intensitasKilau: Float = 1f,
    tampilkanBatas: Boolean = true,
    modeGelapPaksa: Boolean? = null,
): Modifier {
    val token = LocalTokenMuse.current
    val gelap = modeGelapPaksa ?: token.gelap
    val warnaLatar = if (tintOpsional != Color.Transparent) {
        tintOpsional
    } else if (gelap) {
        token.kartuUtama
    } else {
        token.kartuUtama
    }
    val jarakBayangan = if (elevasiBayangan > 0.dp) {
        elevasiBayangan.coerceAtMost(4.dp)
    } else {
        0.dp
    }
    return this.panelManga(
        bentuk = bentuk,
        warnaLatar = warnaLatar,
        warnaGaris = if (tampilkanBatas) token.tintaPanel else Color.Transparent,
        warnaBayangan = token.bayanganManga,
        jarakBayangan = jarakBayangan,
        tebalGaris = if (tampilkanBatas) 1.6.dp else 0.dp,
    )
}

@Composable
fun KartuPermukaan(
    modifier: Modifier = Modifier,
    jarakDalam: PaddingValues = PaddingValues(16.dp),
    konten: @Composable ColumnScope.() -> Unit,
) {
    val token = LocalTokenMuse.current
    val bentuk = ingatBentukKoma(potongKananAtas = 14.dp, potongKiriBawah = 14.dp, potongSudutLain = 2.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .panelManga(
                bentuk = bentuk,
                warnaLatar = token.kartuUtama,
                warnaGaris = token.tintaPanel,
                warnaBayangan = token.bayanganManga,
                jarakBayangan = 4.dp,
                tebalGaris = 1.8.dp,
            )
            .halftoneManga(
                warnaTitik = token.tintaPanel.copy(alpha = if (token.gelap) 0.065f else 0.06f),
                jarakTitik = 9.dp,
                radiusTitik = 1.1.dp,
                pojokKananAtas = true,
            )
            .padding(jarakDalam),
        content = konten,
    )
}

@Composable
fun KontrolSegmenIos(
    daftarLabel: List<String>,
    indeksTerpilih: Int,
    saatPilih: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (daftarLabel.isEmpty()) return
    val token = LocalTokenMuse.current
    val haptik = LocalHapticFeedback.current
    val amanIndeks = indeksTerpilih.coerceIn(0, daftarLabel.lastIndex)

    val bentukTrack = ingatBentukKoma(potongKananAtas = 10.dp, potongKiriBawah = 10.dp, potongSudutLain = 0.dp)
    val bentukThumb = ingatBentukJajarGenjang(kemiringan = 8.dp)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .panelManga(
                bentuk = bentukTrack,
                warnaLatar = token.kartuSekunder,
                warnaGaris = token.tintaPanel,
                warnaBayangan = token.bayanganManga,
                jarakBayangan = 3.dp,
                tebalGaris = 1.8.dp,
            )
            .padding(horizontal = 4.dp, vertical = 3.5.dp),
    ) {
        val lebarSegmen = maxWidth / daftarLabel.size
        val geserThumb by animateDpAsState(
            targetValue = lebarSegmen * amanIndeks,
            animationSpec = spring(
                dampingRatio = 0.80f,
                stiffness = Spring.StiffnessMediumLow,
            ),
            label = "thumbSegmenManga",
        )

        Box(
            modifier = Modifier
                .offset(x = geserThumb)
                .width(lebarSegmen)
                .fillMaxHeight()
                .clip(bentukThumb)
                .background(token.tintaPanel),
        )

        Row(modifier = Modifier.fillMaxSize()) {
            daftarLabel.forEachIndexed { indeks, label ->
                val aktif = indeks == amanIndeks
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(bentukThumb)
                        .clickable {
                            if (indeks != amanIndeks) {
                                haptik.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                saatPilih(indeks)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label.uppercase(),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 12.5.sp,
                            fontWeight = if (aktif) FontWeight.ExtraBold else FontWeight.Bold,
                            letterSpacing = 0.4.sp,
                        ),
                        color = if (aktif) token.kartuUtama else token.teksUtama,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun BilahKacaMengambang(
    modifier: Modifier = Modifier,
    konten: @Composable RowScope.() -> Unit,
) {
    val token = LocalTokenMuse.current
    val bentukKapsul = ingatBentukKoma(potongKananAtas = 12.dp, potongKiriBawah = 12.dp, potongSudutLain = 2.dp)

    Row(
        modifier = modifier
            .panelManga(
                bentuk = bentukKapsul,
                warnaLatar = token.kartuUtama,
                warnaGaris = token.tintaPanel,
                warnaBayangan = token.bayanganManga,
                jarakBayangan = 3.5.dp,
                tebalGaris = 1.9.dp,
            )
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        content = konten,
    )
}

@Composable
fun TombolUtamaMuse(
    teks: String,
    saatKlik: () -> Unit,
    modifier: Modifier = Modifier,
    ikon: ImageVector? = null,
    aktif: Boolean = true,
) {
    val token = LocalTokenMuse.current
    val sumberInteraksi = remember { MutableInteractionSource() }
    val ditekan by sumberInteraksi.collectIsPressedAsState()
    val tekanOffset by animateDpAsState(
        targetValue = if (ditekan && aktif) 2.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "tekanTombolManga",
    )
    val bentuk = ingatBentukKoma(potongKananAtas = 10.dp, potongKiriBawah = 10.dp, potongSudutLain = 0.dp)

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .drawWithCache {
                val jarakPx = 3.5.dp.toPx()
                val outline = bentuk.createOutline(size, layoutDirection, this)
                onDrawBehind {
                    if (aktif) {
                        translate(left = jarakPx, top = jarakPx) {
                            drawOutline(outline = outline, color = token.bayanganManga)
                        }
                    }
                }
            }
            .offset(x = tekanOffset, y = tekanOffset),
    ) {
        Button(
            onClick = saatKlik,
            enabled = aktif,
            interactionSource = sumberInteraksi,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp),
            shape = bentuk,
            border = BorderStroke(1.8.dp, if (aktif) token.tintaPanel else token.batasHalus),
            colors = ButtonDefaults.buttonColors(
                containerColor = token.aksenUtama,
                contentColor = token.teksPadaAksen,
                disabledContainerColor = token.kartuSekunder,
                disabledContentColor = token.teksSekunder,
            ),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        ) {
            if (ikon != null) {
                Icon(
                    imageVector = ikon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = teks.uppercase(),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.5.sp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun TombolSekunderMuse(
    teks: String,
    saatKlik: () -> Unit,
    modifier: Modifier = Modifier,
    ikon: ImageVector? = null,
    aktif: Boolean = true,
    bahaya: Boolean = false,
) {
    val token = LocalTokenMuse.current
    val warnaTeks = if (bahaya) token.merahTeks else token.teksUtama
    val warnaBatas = if (bahaya) token.merahTeks else token.tintaPanel
    val sumberInteraksi = remember { MutableInteractionSource() }
    val ditekan by sumberInteraksi.collectIsPressedAsState()
    val tekanOffset by animateDpAsState(
        targetValue = if (ditekan && aktif) 1.5.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "tekanTombolSekunderManga",
    )
    val bentuk = ingatBentukKoma(potongKananAtas = 10.dp, potongKiriBawah = 10.dp, potongSudutLain = 0.dp)

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .drawWithCache {
                val jarakPx = 2.5.dp.toPx()
                val outline = bentuk.createOutline(size, layoutDirection, this)
                val warnaBayangan = if (bahaya) token.merahTeks.copy(alpha = 0.5f) else token.bayanganManga
                onDrawBehind {
                    if (aktif) {
                        translate(left = jarakPx, top = jarakPx) {
                            drawOutline(outline = outline, color = warnaBayangan)
                        }
                    }
                }
            }
            .offset(x = tekanOffset, y = tekanOffset),
    ) {
        OutlinedButton(
            onClick = saatKlik,
            enabled = aktif,
            interactionSource = sumberInteraksi,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp),
            shape = bentuk,
            border = BorderStroke(1.6.dp, warnaBatas),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = token.kartuUtama,
                contentColor = warnaTeks,
                disabledContentColor = token.teksSekunder,
            ),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        ) {
            if (ikon != null) {
                Icon(
                    imageVector = ikon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = teks,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun ChipStatusMuse(
    label: String,
    ikon: ImageVector,
    warnaTeks: Color,
    warnaLatar: Color,
    modifier: Modifier = Modifier,
) {
    val token = LocalTokenMuse.current
    val bentuk = ingatBentukJajarGenjang(kemiringan = 6.dp)
    Row(
        modifier = modifier
            .clip(bentuk)
            .background(warnaLatar)
            .border(1.4.dp, token.tintaPanel, bentuk)
            .padding(horizontal = 12.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            imageVector = ikon,
            contentDescription = null,
            tint = warnaTeks,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = warnaTeks,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun AvatarAkunMuse(
    nama: String,
    warnaHex: Long,
    aktif: Boolean,
    pathAvatarLokal: String = "",
    ukuran: Dp = 46.dp,
    warnaBingkai: Color = Color.Transparent,
    modifier: Modifier = Modifier,
) {
    val inisial = remember(nama) {
        nama.trim()
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifEmpty { "M" }
    }
    val token = LocalTokenMuse.current
    val targetPx = with(LocalDensity.current) { (ukuran.toPx() * 1.5f).roundToInt().coerceIn(96, 256) }
    val stampModif = remember(pathAvatarLokal) {
        if (pathAvatarLokal.isBlank()) 0L else runCatching { File(pathAvatarLokal).lastModified() }.getOrDefault(0L)
    }
    val gambarAvatar by produceState<ImageBitmap?>(initialValue = null, pathAvatarLokal, stampModif, targetPx) {
        value = if (pathAvatarLokal.isBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    val file = File(pathAvatarLokal)
                    if (!file.exists() || file.length() <= 0L) null
                    else CachePolaManga.ambilAvatarTerskala(file.absolutePath, stampModif, targetPx)
                }.getOrNull()
            }
        }
    }

    Box(
        modifier = modifier.size(ukuran),
        contentAlignment = Alignment.Center,
    ) {
        val bingkaiEfektif = if (warnaBingkai != Color.Transparent) warnaBingkai else token.tintaPanel
        val modLingkaran = Modifier
            .fillMaxSize()
            .padding(2.dp)
            .clip(CircleShape)
            .border(1.6.dp, bingkaiEfektif, CircleShape)

        val bmp = gambarAvatar
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = "Avatar $nama",
                contentScale = ContentScale.Crop,
                modifier = modLingkaran,
            )
        } else {
            Box(
                modifier = modLingkaran.background(Color(warnaHex)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = inisial,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                    ),
                    color = Color.White,
                )
            }
        }

        if (aktif) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(13.dp)
                    .clip(CircleShape)
                    .background(token.kartuUtama)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(token.hijauTeks),
            )
        }
    }
}

@Composable
fun AvatarInisialAkun(
    nama: String,
    warnaHex: Long,
    aktif: Boolean,
    modifier: Modifier = Modifier,
    pathAvatarLokal: String = "",
) {
    AvatarAkunMuse(
        nama = nama,
        warnaHex = warnaHex,
        aktif = aktif,
        pathAvatarLokal = pathAvatarLokal,
        modifier = modifier,
    )
}

@Composable
fun TombolBulatHeader(
    ikon: ImageVector,
    deskripsi: String,
    saatKlik: () -> Unit,
    modifier: Modifier = Modifier,
    warnaIkon: Color? = null,
) {
    val token = LocalTokenMuse.current
    val sumberInteraksi = remember { MutableInteractionSource() }
    val ditekan by sumberInteraksi.collectIsPressedAsState()
    val skala by animateFloatAsState(
        targetValue = if (ditekan) 0.92f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "skalaTombolHeader",
    )

    val bentukTombol = ingatBentukSegiDelapan(potong = 10.dp)
    Box(
        modifier = modifier
            .size(44.dp)
            .graphicsLayer {
                scaleX = skala
                scaleY = skala
            }
            .panelManga(
                bentuk = bentukTombol,
                warnaLatar = token.kartuUtama,
                warnaGaris = token.tintaPanel,
                warnaBayangan = token.bayanganManga,
                jarakBayangan = 2.5.dp,
                tebalGaris = 1.7.dp,
            )
            .clickable(
                interactionSource = sumberInteraksi,
                indication = null,
                onClick = saatKlik,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = ikon,
            contentDescription = deskripsi,
            tint = warnaIkon ?: token.teksUtama,
            modifier = Modifier.size(20.dp),
        )
    }
}
