package id.skydash.musevault.designsystem

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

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
        border = BorderStroke(1.dp, token.batasHalus),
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
                ambientColor = Color.Black.copy(alpha = 0.14f),
                spotColor = Color.Black.copy(alpha = 0.16f),
            )
            .clip(bentukKapsul)
            .background(brush = gradienKaca, shape = bentukKapsul)
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(token.kacaBatasAtas, token.batasHalus),
                ),
                shape = bentukKapsul,
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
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
        targetValue = if (ditekan && aktif) 0.97f else 1f,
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
        shape = RoundedCornerShape(12.dp),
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

    OutlinedButton(
        onClick = saatKlik,
        enabled = aktif,
        modifier = modifier.defaultMinSize(minHeight = 48.dp),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, warnaBatas),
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
fun AvatarInisialAkun(
    nama: String,
    warnaHex: Long,
    aktif: Boolean,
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

    Box(
        modifier = modifier.size(46.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(Color(warnaHex)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = inisial,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
            )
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
fun TombolBulatHeader(
    ikon: ImageVector,
    deskripsi: String,
    saatKlik: () -> Unit,
    modifier: Modifier = Modifier,
    warnaIkon: Color? = null,
) {
    val token = LocalTokenMuse.current
    Surface(
        onClick = saatKlik,
        modifier = modifier.size(44.dp),
        shape = CircleShape,
        color = token.kartuUtama,
        border = BorderStroke(1.dp, token.batasHalus),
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

