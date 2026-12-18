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
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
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
    KANTOR,
    SESI_RAM,
    PENGATURAN,
}

@Composable
fun BilahNavigasiUtama(
    tabAktif: TabUtama,
    saatPilihTab: (TabUtama) -> Unit,
    saatTambahAkun: () -> Unit = {},
    modifier: Modifier = Modifier,
    penangkapLatar: PenangkapLatarBlur? = null,
) {
    val token = LocalTokenMuse.current
    val haptik = LocalHapticFeedback.current
    val bentukKapsul = ingatBentukKoma(potongKananAtas = 14.dp, potongKiriBawah = 14.dp, potongSudutLain = 2.dp)
    val interaksiKantor = remember { MutableInteractionSource() }
    val tekanKantor by interaksiKantor.collectIsPressedAsState()
    val kantorAktif = tabAktif == TabUtama.KANTOR
    val skalaKantor by animateFloatAsState(
        targetValue = when {
            tekanKantor -> 0.90f
            kantorAktif -> 1.08f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "skalaKantorNav",
    )
    val indeksSlotAktif = when (tabAktif) {
        TabUtama.BERANDA -> 0
        TabUtama.MONITOR -> 1
        TabUtama.KANTOR -> 2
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

            // Kotak tinta miring aktif yang meluncur di belakang ikon tab samping.
            if (!kantorAktif) {
                Box(
                    modifier = Modifier
                        .offset(x = offsetLensa)
                        .width(lebarSlot)
                        .fillMaxHeight()
                        .padding(horizontal = 3.dp, vertical = 2.dp)
                        .clip(bentukLensa)
                        .background(token.tintaPanel),
                )
            }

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
                    val bentukKantor = ingatBentukSegiDelapan(potong = 11.dp)
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .graphicsLayer {
                                scaleX = skalaKantor
                                scaleY = skalaKantor
                                rotationZ = if (kantorAktif) 0f else -5f
                            }
                            .drawWithCache {
                                val jarakPx = 3.dp.toPx()
                                val outline = bentukKantor.createOutline(size, layoutDirection, this)
                                onDrawBehind {
                                    translate(left = jarakPx, top = jarakPx) {
                                        drawOutline(outline = outline, color = token.bayanganManga)
                                    }
                                }
                            }
                            .clip(bentukKantor)
                            .background(if (kantorAktif) token.aksenUtama else token.kartuSekunder)
                            .border(
                                width = if (kantorAktif) 2.4.dp else 1.8.dp,
                                color = token.tintaPanel,
                                shape = bentukKantor,
                            )
                            .clickable(
                                interactionSource = interaksiKantor,
                                indication = null,
                            ) {
                                haptik.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                saatPilihTab(TabUtama.KANTOR)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.graphicsLayer { rotationZ = if (kantorAktif) 0f else 5f },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Groups,
                                contentDescription = "Kantor Multi-Akun",
                                tint = if (kantorAktif) token.teksPadaAksen else token.teksUtama,
                                modifier = Modifier.size(21.dp),
                            )
                            Text(
                                text = "オフィス",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 0.2.sp,
                                ),
                                color = if (kantorAktif) token.teksPadaAksen else token.teksSekunder,
                                maxLines = 1,
                            )
                        }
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
