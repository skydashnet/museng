package id.skydash.musevault.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.skydash.musevault.designsystem.LocalTokenMuse
import id.skydash.musevault.designsystem.PenangkapLatarBlur
import id.skydash.musevault.designsystem.ingatBentukJajarGenjang
import id.skydash.musevault.designsystem.ingatBentukKoma
import id.skydash.musevault.designsystem.ingatBentukSegiDelapan
import id.skydash.musevault.designsystem.panelManga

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
    penangkapLatar: PenangkapLatarBlur? = null,
) {
    val token = LocalTokenMuse.current
    val haptik = LocalHapticFeedback.current
    val bentukKapsul = ingatBentukKoma(potongKananAtas = 14.dp, potongKiriBawah = 14.dp, potongSudutLain = 2.dp)
    val interaksiTambah = remember { MutableInteractionSource() }
    val tekanTambah by interaksiTambah.collectIsPressedAsState()
    val skalaTambah by animateFloatAsState(
        targetValue = if (tekanTambah) 0.90f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "skalaTambahNav",
    )
    val indeksSlotAktif = when (tabAktif) {
        TabUtama.BERANDA -> 0
        TabUtama.MONITOR -> 1
        TabUtama.SESI_RAM -> 3
        TabUtama.PENGATURAN -> 4
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .panelManga(
                    bentuk = bentukKapsul,
                    warnaLatar = token.kartuUtama,
                    warnaGaris = token.tintaPanel,
                    warnaBayangan = token.bayanganManga,
                    jarakBayangan = 4.dp,
                    tebalGaris = 2.dp,
                )
                .padding(horizontal = 8.dp, vertical = 6.dp),
        ) {
            val lebarSlot = maxWidth / 5
            val offsetLensa by animateDpAsState(
                targetValue = lebarSlot * indeksSlotAktif,
                animationSpec = spring(
                    dampingRatio = 0.78f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
                label = "lensaMangaNav",
            )
            val bentukLensa = ingatBentukJajarGenjang(kemiringan = 8.dp)

            // Kotak tinta miring aktif yang meluncur di belakang ikon tab.
            Box(
                modifier = Modifier
                    .offset(x = offsetLensa)
                    .width(lebarSlot)
                    .fillMaxHeight()
                    .padding(horizontal = 3.dp, vertical = 2.dp)
                    .clip(bentukLensa)
                    .background(token.tintaPanel),
            )

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ItemNavigasiBawah(
                    ikon = Icons.Rounded.Home,
                    labelManga = "ホーム",
                    deskripsi = "Beranda",
                    terpilih = tabAktif == TabUtama.BERANDA,
                    saatKlik = { saatPilihTab(TabUtama.BERANDA) },
                    modifier = Modifier.weight(1f),
                )
                ItemNavigasiBawah(
                    ikon = Icons.Rounded.QueryStats,
                    labelManga = "監視",
                    deskripsi = "Monitor",
                    terpilih = tabAktif == TabUtama.MONITOR,
                    saatKlik = { saatPilihTab(TabUtama.MONITOR) },
                    modifier = Modifier.weight(1f),
                )

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    val bentukTambah = ingatBentukSegiDelapan(potong = 11.dp)
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .graphicsLayer {
                                scaleX = skalaTambah
                                scaleY = skalaTambah
                                rotationZ = -6f
                            }
                            .drawWithCache {
                                val jarakPx = 3.dp.toPx()
                                val outline = bentukTambah.createOutline(size, layoutDirection, this)
                                onDrawBehind {
                                    translate(left = jarakPx, top = jarakPx) {
                                        drawOutline(outline = outline, color = token.bayanganManga)
                                    }
                                }
                            }
                            .clip(bentukTambah)
                            .background(token.aksenUtama)
                            .border(2.dp, token.tintaPanel, bentukTambah)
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
                            modifier = Modifier
                                .size(25.dp)
                                .graphicsLayer { rotationZ = 6f },
                        )
                    }
                }

                ItemNavigasiBawah(
                    ikon = Icons.Rounded.Memory,
                    labelManga = "メモリ",
                    deskripsi = "Sesi dan RAM",
                    terpilih = tabAktif == TabUtama.SESI_RAM,
                    saatKlik = { saatPilihTab(TabUtama.SESI_RAM) },
                    modifier = Modifier.weight(1f),
                )
                ItemNavigasiBawah(
                    ikon = Icons.Rounded.Settings,
                    labelManga = "設定",
                    deskripsi = "Pengaturan",
                    terpilih = tabAktif == TabUtama.PENGATURAN,
                    saatKlik = { saatPilihTab(TabUtama.PENGATURAN) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ItemNavigasiBawah(
    ikon: ImageVector,
    labelManga: String,
    deskripsi: String,
    terpilih: Boolean,
    saatKlik: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val token = LocalTokenMuse.current
    val haptik = LocalHapticFeedback.current
    val skala by animateFloatAsState(
        targetValue = if (terpilih) 1.06f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "skalaTab",
    )
    val bentukItem = ingatBentukJajarGenjang(kemiringan = 6.dp)

    Column(
        modifier = modifier
            .fillMaxHeight()
            .graphicsLayer {
                scaleX = skala
                scaleY = skala
            }
            .clip(bentukItem)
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
            tint = if (terpilih) token.kartuUtama else token.teksSekunder,
            modifier = Modifier.size(21.dp),
        )
        Spacer(modifier = Modifier.height(1.dp))
        androidx.compose.material3.Text(
            text = labelManga,
            fontSize = 8.5.sp,
            fontWeight = if (terpilih) androidx.compose.ui.text.font.FontWeight.Black else androidx.compose.ui.text.font.FontWeight.Bold,
            color = if (terpilih) token.kartuUtama else token.teksSekunder,
            maxLines = 1,
        )
    }
}
