package id.skydash.musevault.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import id.skydash.musevault.designsystem.LocalTokenMuse
import id.skydash.musevault.designsystem.TombolUtamaMuse
import id.skydash.musevault.designsystem.ingatBentukSegiDelapan
import id.skydash.musevault.designsystem.panelManga

@Composable
fun LayarKunciPin(
    pesanKesalahan: String?,
    saatVerifikasiPin: (String) -> Unit,
) {
    val token = LocalTokenMuse.current
    var inputPin by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(token.latarUtama)
            .systemBarsPadding()
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(modifier = Modifier.height(24.dp))
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(token.kartuSekunder),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = "Brankas terkunci",
                    tint = token.aksenUtama,
                    modifier = Modifier.size(28.dp),
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Buka Muse Management",
                style = MaterialTheme.typography.headlineSmall,
                color = token.teksUtama,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Masukkan PIN privasi untuk mengakses daftar akun.",
                style = MaterialTheme.typography.bodyMedium,
                color = token.teksSekunder,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(24.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                repeat(6) { indeks ->
                    val terisi = indeks < inputPin.length
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(if (terisi) token.aksenUtama else token.kartuSekunder)
                            .border(
                                width = 1.dp,
                                color = if (terisi) token.aksenUtama else token.batasHalus,
                                shape = CircleShape,
                            ),
                    )
                }
            }

            if (pesanKesalahan != null) {
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = pesanKesalahan,
                    style = MaterialTheme.typography.bodyMedium,
                    color = token.merahTeks,
                    textAlign = TextAlign.Center,
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            val barisTombol = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
            )
            barisTombol.forEach { baris ->
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    baris.forEach { angka ->
                        TombolAngkaPin(
                            angka = angka,
                            saatKlik = {
                                if (inputPin.length < 6) {
                                    inputPin += angka
                                }
                            },
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.size(72.dp))
                TombolAngkaPin(
                    angka = "0",
                    saatKlik = {
                        if (inputPin.length < 6) {
                            inputPin += "0"
                        }
                    },
                )
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .clickable(
                            role = Role.Button,
                            onClickLabel = "Hapus satu angka",
                        ) {
                            if (inputPin.isNotEmpty()) {
                                inputPin = inputPin.dropLast(1)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Backspace,
                        contentDescription = "Hapus angka",
                        tint = token.teksUtama,
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            TombolUtamaMuse(
                teks = "Buka Brankas",
                aktif = inputPin.length >= 4,
                saatKlik = { saatVerifikasiPin(inputPin) },
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
    }
}

@Composable
private fun TombolAngkaPin(
    angka: String,
    saatKlik: () -> Unit,
) {
    val token = LocalTokenMuse.current
    val bentukTombol = ingatBentukSegiDelapan(potong = 16.dp)
    Box(
        modifier = Modifier
            .size(72.dp)
            .panelManga(
                bentuk = bentukTombol,
                warnaLatar = token.kartuUtama,
                warnaGaris = token.tintaPanel,
                warnaBayangan = token.bayanganManga,
                jarakBayangan = 3.dp,
                tebalGaris = 1.8.dp,
            )
            .clickable(role = Role.Button, onClick = saatKlik),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = angka,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Medium),
            color = token.teksUtama,
        )
    }
}
