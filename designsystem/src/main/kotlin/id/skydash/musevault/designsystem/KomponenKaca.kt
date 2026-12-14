package id.skydash.musevault.designsystem

import android.graphics.BitmapFactory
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun KartuPermukaan(
    modifier: Modifier = Modifier,
    jarakDalam: PaddingValues = PaddingValues(16.dp),
    konten: @Composable ColumnScope.() -> Unit,
) {
    val token = LocalTokenMuse.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = token.kartuUtama,
        border = BorderStroke(0.5.dp, token.batasHalus.copy(alpha = if (token.gelap) 0.9f else 0.7f)),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier.padding(jarakDalam),
            content = konten,
        )
    }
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

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(token.kartuSekunder)
            .padding(3.dp),
    ) {
        val lebarSegmen = maxWidth / daftarLabel.size
        val geserThumb by animateDpAsState(
            targetValue = lebarSegmen * amanIndeks,
            animationSpec = spring(
                dampingRatio = 0.82f,
                stiffness = Spring.StiffnessMediumLow,
            ),
            label = "thumbSegmenIos",
        )

        Box(
            modifier = Modifier
                .offset(x = geserThumb)
                .width(lebarSegmen)
                .fillMaxHeight()
                .shadow(
                    elevation = if (token.gelap) 0.dp else 3.dp,
                    shape = RoundedCornerShape(10.dp),
                    ambientColor = Color.Black.copy(alpha = 0.12f),
                    spotColor = Color.Black.copy(alpha = 0.14f),
                )
                .clip(RoundedCornerShape(10.dp))
                .background(if (token.gelap) Color(0xFF32363F) else token.kartuUtama),
        )

        Row(modifier = Modifier.fillMaxSize()) {
            daftarLabel.forEachIndexed { indeks, label ->
                val aktif = indeks == amanIndeks
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            if (indeks != amanIndeks) {
                                haptik.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                saatPilih(indeks)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (aktif) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = if (aktif) token.teksUtama else token.teksSekunder,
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
    val bentukKapsul = RoundedCornerShape(999.dp)
    val gradienKaca = Brush.verticalGradient(
        colors = listOf(
            token.kacaLatar,
            token.kacaLatar.copy(alpha = if (token.gelap) 0.94f else 0.90f),
        ),
    )

    Row(
        modifier = modifier
            .shadow(
                elevation = 10.dp,
                shape = bentukKapsul,
                ambientColor = Color.Black.copy(alpha = 0.16f),
                spotColor = Color.Black.copy(alpha = 0.18f),
            )
            .clip(bentukKapsul)
            .background(brush = gradienKaca, shape = bentukKapsul)
            .border(
                width = 0.75.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(token.kacaBatasAtas, token.batasHalus),
                ),
                shape = bentukKapsul,
            )
            .padding(horizontal = 8.dp, vertical = 6.dp),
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
    val skala by animateFloatAsState(
        targetValue = if (ditekan && aktif) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "skalaTombolUtama",
    )

    Button(
        onClick = saatKlik,
        enabled = aktif,
        interactionSource = sumberInteraksi,
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .graphicsLayer {
                scaleX = skala
                scaleY = skala
            },
        shape = RoundedCornerShape(14.dp),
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
            text = teks,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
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
    val warnaBatas = if (bahaya) token.merahTeks.copy(alpha = 0.45f) else token.batasHalus
    val sumberInteraksi = remember { MutableInteractionSource() }
    val ditekan by sumberInteraksi.collectIsPressedAsState()
    val skala by animateFloatAsState(
        targetValue = if (ditekan && aktif) 0.97f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy),
        label = "skalaTombolSekunder",
    )

    OutlinedButton(
        onClick = saatKlik,
        enabled = aktif,
        interactionSource = sumberInteraksi,
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .graphicsLayer {
                scaleX = skala
                scaleY = skala
            },
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.75.dp, warnaBatas),
        colors = ButtonDefaults.outlinedButtonColors(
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
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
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
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(warnaLatar)
            .padding(horizontal = 10.dp, vertical = 5.dp),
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
            style = MaterialTheme.typography.labelMedium,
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
    val stampModif = remember(pathAvatarLokal) {
        if (pathAvatarLokal.isBlank()) 0L else runCatching { File(pathAvatarLokal).lastModified() }.getOrDefault(0L)
    }
    val gambarAvatar by produceState<ImageBitmap?>(initialValue = null, pathAvatarLokal, stampModif) {
        value = if (pathAvatarLokal.isBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    val file = File(pathAvatarLokal)
                    if (!file.exists() || file.length() <= 0L) null
                    else BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
                }.getOrNull()
            }
        }
    }

    Box(
        modifier = modifier.size(ukuran),
        contentAlignment = Alignment.Center,
    ) {
        val modLingkaran = Modifier
            .fillMaxSize()
            .padding(2.dp)
            .clip(CircleShape)
            .let { mod ->
                if (warnaBingkai != Color.Transparent) {
                    mod.border(1.5.dp, warnaBingkai, CircleShape)
                } else {
                    mod
                }
            }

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

    Surface(
        onClick = saatKlik,
        interactionSource = sumberInteraksi,
        modifier = modifier
            .size(44.dp)
            .graphicsLayer {
                scaleX = skala
                scaleY = skala
            },
        shape = CircleShape,
        color = token.kartuUtama,
        border = BorderStroke(0.5.dp, token.batasHalus),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = ikon,
                contentDescription = deskripsi,
                tint = warnaIkon ?: token.teksUtama,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
