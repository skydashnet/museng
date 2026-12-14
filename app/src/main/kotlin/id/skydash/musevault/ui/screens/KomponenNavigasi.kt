package id.skydash.musevault.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import id.skydash.musevault.designsystem.LocalTokenMuse

enum class TabUtama {
    BERANDA,
    MONITOR,
    SESI_RAM,
    PENGATURAN,
}

@Composable
fun BilahNavigasiUtama(
    tabAktif: TabUtama,
    saatPilihTab: (TabUtama) -> Unit,
    saatTambahAkun: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val token = LocalTokenMuse.current
    val haptik = LocalHapticFeedback.current
    val bentukKapsul = RoundedCornerShape(32.dp)
    val interaksiTambah = remember { MutableInteractionSource() }
    val tekanTambah by interaksiTambah.collectIsPressedAsState()
    val skalaTambah by animateFloatAsState(
        targetValue = if (tekanTambah) 0.90f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "skalaTambahNav",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = if (token.gelap) 8.dp else 16.dp,
                    shape = bentukKapsul,
                    ambientColor = Color.Black.copy(alpha = 0.14f),
                    spotColor = Color.Black.copy(alpha = 0.16f),
                ),
            shape = bentukKapsul,
            color = token.kacaLatar,
            border = BorderStroke(0.75.dp, token.batasHalus.copy(alpha = 0.85f)),
            tonalElevation = 0.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ItemNavigasiBawah(
                    ikon = Icons.Rounded.Home,
                    deskripsi = "Beranda",
                    terpilih = tabAktif == TabUtama.BERANDA,
                    saatKlik = { saatPilihTab(TabUtama.BERANDA) },
                )
                ItemNavigasiBawah(
                    ikon = Icons.Rounded.QueryStats,
                    deskripsi = "Monitor",
                    terpilih = tabAktif == TabUtama.MONITOR,
                    saatKlik = { saatPilihTab(TabUtama.MONITOR) },
                )

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .graphicsLayer {
                            scaleX = skalaTambah
                            scaleY = skalaTambah
                        }
                        .clip(CircleShape)
                        .background(token.aksenUtama)
                        .clickable(
                            interactionSource = interaksiTambah,
                            indication = null,
                        ) {
                            haptik.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            saatTambahAkun()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Tambah akun Muse baru",
                        tint = token.teksPadaAksen,
                        modifier = Modifier.size(25.dp),
                    )
                }

                ItemNavigasiBawah(
                    ikon = Icons.Rounded.Memory,
                    deskripsi = "Sesi dan RAM",
                    terpilih = tabAktif == TabUtama.SESI_RAM,
                    saatKlik = { saatPilihTab(TabUtama.SESI_RAM) },
                )
                ItemNavigasiBawah(
                    ikon = Icons.Rounded.Settings,
                    deskripsi = "Pengaturan",
                    terpilih = tabAktif == TabUtama.PENGATURAN,
                    saatKlik = { saatPilihTab(TabUtama.PENGATURAN) },
                )
            }
        }
    }
}

@Composable
private fun ItemNavigasiBawah(
    ikon: ImageVector,
    deskripsi: String,
    terpilih: Boolean,
    saatKlik: () -> Unit,
) {
    val token = LocalTokenMuse.current
    val haptik = LocalHapticFeedback.current
    val skala by animateFloatAsState(
        targetValue = if (terpilih) 1.06f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "skalaTab",
    )

    Column(
        modifier = Modifier
            .size(48.dp)
            .graphicsLayer {
                scaleX = skala
                scaleY = skala
            }
            .clip(RoundedCornerShape(14.dp))
            .clickable {
                haptik.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                saatKlik()
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = ikon,
            contentDescription = deskripsi,
            tint = if (terpilih) token.aksenTint else token.teksSekunder,
            modifier = Modifier.size(23.dp),
        )
        Spacer(modifier = Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .size(4.5.dp)
                .clip(CircleShape)
                .background(if (terpilih) token.aksenTint else Color.Transparent),
        )
    }
}
