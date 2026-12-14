package id.skydash.musevault.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
    val bentukDok = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (token.gelap) 0.dp else 12.dp,
                shape = bentukDok,
                ambientColor = Color.Black.copy(alpha = 0.08f),
                spotColor = Color.Black.copy(alpha = 0.10f),
            ),
        shape = bentukDok,
        color = token.kacaLatar,
        border = androidx.compose.foundation.BorderStroke(1.dp, token.batasHalus),
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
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
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(token.aksenUtama)
                    .clickable(onClick = saatTambahAkun),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Tambah akun Muse baru",
                    tint = token.teksPadaAksen,
                    modifier = Modifier.size(26.dp),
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

@Composable
private fun ItemNavigasiBawah(
    ikon: ImageVector,
    deskripsi: String,
    terpilih: Boolean,
    saatKlik: () -> Unit,
) {
    val token = LocalTokenMuse.current
    Column(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = saatKlik),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = ikon,
            contentDescription = deskripsi,
            tint = if (terpilih) token.teksUtama else token.teksSekunder,
            modifier = Modifier.size(24.dp),
        )
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(if (terpilih) token.aksenUtama else Color.Transparent),
        )
    }
}
