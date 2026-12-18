package id.skydash.musevault.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.skydash.musevault.core.AktivitasKarakter
import id.skydash.musevault.core.MesinSimulasiKantor
import id.skydash.musevault.core.PeranKantor
import id.skydash.musevault.core.PesertaKantorInfo
import id.skydash.musevault.core.StatusKarakterKantor
import id.skydash.musevault.core.StatusKucingKantor
import id.skydash.musevault.core.ZonaKantor
import id.skydash.musevault.designsystem.AvatarAkunMuse
import id.skydash.musevault.designsystem.LocalTokenMuse
import id.skydash.musevault.designsystem.TokenPermukaanMuse
import id.skydash.musevault.designsystem.ingatBentukJajarGenjang
import id.skydash.musevault.designsystem.ingatBentukKoma
import id.skydash.musevault.designsystem.panelManga
import id.skydash.musevault.domain.model.AkunMuse
import id.skydash.musevault.domain.model.InfoResourceMuse
import id.skydash.musevault.domain.model.MisiKantor
import id.skydash.musevault.domain.model.StatusMisiKantor
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private sealed interface ObjekRuang3D {
    val depth: Float

    data class Furnitur(
        override val depth: Float,
        val gambar: DrawScope.() -> Unit,
    ) : ObjekRuang3D

    data class Karakter(
        override val depth: Float,
        val status: StatusKarakterKantor,
    ) : ObjekRuang3D

    data class Kucing(
        override val depth: Float,
        val status: StatusKucingKantor,
    ) : ObjekRuang3D
}

private class ProyeksiIso3D(
    val w: Float,
    val h: Float,
) {
    private val originX = w * 0.50f
    private val originY = h * 0.21f
    private val spanX = w * 0.45f
    private val spanY = h * 0.34f

    fun keLayar(u: Float, v: Float, z: Float = 0f): Offset = Offset(
        x = originX + (u - v) * spanX,
        y = originY + (u + v) * spanY - z * h,
    )
}

@Composable
fun SeksiSimulasiKantorManga(
    daftarAkun: List<AkunMuse>,
    petaResource: Map<String, InfoResourceMuse>,
    misiAktif: MisiKantor?,
    idPesertaTerpilih: Set<String>,
    idMandorTerpilih: String?,
) {
    if (daftarAkun.isEmpty()) return

    val token = LocalTokenMuse.current
    val bentukPanel = ingatBentukKoma(potongKananAtas = 18.dp, potongKiriBawah = 16.dp, potongSudutLain = 3.dp)
    val bentukTag = ingatBentukJajarGenjang(kemiringan = 7.dp)

    val misiBerjalan = misiAktif?.status == StatusMisiKantor.BERJALAN
    val modeMisi = misiAktif?.mode
    val langkahSekarang = misiAktif?.langkahSekarang.orEmpty()
    val pesertaMisiIds = remember(misiAktif, idPesertaTerpilih) {
        if (misiAktif != null && misiAktif.status == StatusMisiKantor.BERJALAN) {
            misiAktif.daftarIdPeserta.toSet()
        } else {
            idPesertaTerpilih
        }
    }
    val mandorEfektif = if (misiBerjalan) misiAktif?.idMandor else idMandorTerpilih

    var zonaPaksaBebas by remember { mutableStateOf<ZonaKantor?>(null) }
    var idKarakterDisorot by remember { mutableStateOf<String?>(null) }

    val daftarPesertaInfo = remember(daftarAkun) {
        daftarAkun.take(8).map {
            PesertaKantorInfo(
                idAkun = it.id,
                alias = it.alias,
                peran = it.peranKantor,
                keahlian = it.keahlianKantor,
            )
        }
    }

    var karakterList by remember {
        mutableStateOf(MesinSimulasiKantor.buatStateAwal(daftarPesertaInfo))
    }
    var kucingStatus by remember {
        mutableStateOf(MesinSimulasiKantor.buatKucingAwal())
    }

    LaunchedEffect(daftarPesertaInfo) {
        karakterList = MesinSimulasiKantor.selaraskanPeserta(karakterList, daftarPesertaInfo)
    }

    val stateMisiBerjalan by rememberUpdatedState(misiBerjalan)
    val stateModeMisi by rememberUpdatedState(modeMisi)
    val stateLangkah by rememberUpdatedState(langkahSekarang)
    val statePesertaIds by rememberUpdatedState(pesertaMisiIds)
    val stateMandor by rememberUpdatedState(mandorEfektif)
    val stateZonaPaksa by rememberUpdatedState(zonaPaksaBebas)

    LaunchedEffect(Unit) {
        while (true) {
            delay(36L)
            karakterList = MesinSimulasiKantor.langkahkanSimulasi(
                daftar = karakterList,
                dtDetik = 0.036f,
                misiBerjalan = stateMisiBerjalan,
                modeMisi = stateModeMisi,
                langkahSekarang = stateLangkah,
                pesertaMisiIds = statePesertaIds,
                idMandor = stateMandor,
                zonaPaksaBebas = if (stateMisiBerjalan) null else stateZonaPaksa,
            )
            kucingStatus = MesinSimulasiKantor.langkahkanKucing(kucingStatus, dtDetik = 0.036f)
        }
    }

    val transisi = rememberInfiniteTransition(label = "napasKantor3d")
    val denyutNapas by transisi.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "faseNapas3d",
    )

    val petaAkun = remember(daftarAkun) { daftarAkun.associateBy { it.id } }
    val adaKerjaPc = karakterList.any { it.aktivitasSekarang == AktivitasKarakter.MENGETIK_PC }
    val adaMeeting = karakterList.any {
        it.aktivitasSekarang == AktivitasKarakter.RAPAT || it.aktivitasSekarang == AktivitasKarakter.BERBICARA
    }
    val adaMinumPantry = karakterList.any { it.aktivitasSekarang == AktivitasKarakter.MINUM_PANTRY }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .panelManga(
                bentuk = bentukPanel,
                warnaLatar = token.kartuUtama,
                warnaGaris = token.tintaPanel,
                warnaBayangan = token.bayanganManga,
                jarakBayangan = 4.dp,
                tebalGaris = 2.dp,
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .clip(bentukTag)
                        .background(token.tintaPanel)
                        .padding(horizontal = 9.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = "立体 3D KANTOR",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.6.sp,
                        ),
                        color = token.kartuUtama,
                    )
                }
                Text(
                    text = if (misiBerjalan) "RAPAT LANGSUNG" else "ISTIRAHAT • KUCING AKTIF",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = if (misiBerjalan) token.aksenUtama else token.hijauTeks,
                )
            }
            Text(
                text = "${karakterList.size} Agen + ネコ",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = token.teksSekunder,
            )
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(312.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(token.latarUtama)
                .border(1.5.dp, token.tintaPanel, RoundedCornerShape(8.dp)),
        ) {
            val lebarPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val tinggiPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
            val proyeksi = remember(lebarPx, tinggiPx) { ProyeksiIso3D(lebarPx, tinggiPx) }
            val density = LocalDensity.current

            Canvas(modifier = Modifier.fillMaxSize()) {
                gambarLatarDanDindingIso3D(
                    proyeksi = proyeksi,
                    token = token,
                    faseNapas = denyutNapas,
                    adaMeeting = adaMeeting,
                )
            }

            LabelZonaDenah("作業机 MEJA PC", Modifier.align(Alignment.TopStart).padding(start = 8.dp, top = 7.dp))
            LabelZonaDenah("給湯室 PANTRY", Modifier.align(Alignment.TopEnd).padding(end = 8.dp, top = 7.dp))
            LabelZonaDenah("会議室 MEETING", Modifier.align(Alignment.BottomStart).padding(start = 8.dp, bottom = 7.dp))
            LabelZonaDenah("休憩 ISTIRAHAT", Modifier.align(Alignment.BottomEnd).padding(end = 8.dp, bottom = 7.dp))

            val setengahW = with(density) { 28.dp.toPx() }
            val jangkarKakiY = with(density) { 52.dp.toPx() }

            val itemDepthSorted = remember(
                karakterList,
                kucingStatus,
                proyeksi,
                token,
                denyutNapas,
                adaKerjaPc,
                adaMeeting,
                adaMinumPantry,
            ) {
                val daftar = mutableListOf<ObjekRuang3D>()
                val layarAktif = if (adaKerjaPc && sin(denyutNapas * 2.5f) > -0.25f) {
                    token.hijauTeks
                } else {
                    lerp(token.kartuSekunder, token.tintaPanel, 0.18f)
                }

                // 4 Meja PC 3D dengan depth masing-masing agar karakter di baris depan & belakang tidak saling tembus
                val mejaPcList = listOf(
                    0.08f to 0.11f,
                    0.30f to 0.11f,
                    0.08f to 0.31f,
                    0.30f to 0.31f,
                )
                mejaPcList.forEach { (mu, mv) ->
                    val depthMeja = (mu + 0.055f) + (mv + 0.06f)
                    daftar += ObjekRuang3D.Furnitur(depthMeja) {
                        gambarUnitMejaPc3D(proyeksi, token, mu, mv, layarAktif)
                    }
                }

                // Pantry di sisi dinding kanan belakang (seluruh posisi berdiri berada di depan v >= 0.26)
                daftar += ObjekRuang3D.Furnitur(depth = 0.50f) {
                    gambarPantry3D(proyeksi, token, denyutNapas, adaMinumPantry)
                }

                // Meja Meeting 3D berada di antara kursi belakang (<=0.94) dan kursi depan (>=1.10)
                daftar += ObjekRuang3D.Furnitur(depth = 1.02f) {
                    gambarMejaMeeting3D(proyeksi, token, adaMeeting)
                }

                // Meja kopi Lounge & Pot tanaman & Sofa Istirahat
                daftar += ObjekRuang3D.Furnitur(depth = 1.425f) {
                    gambarMejaKopi3D(proyeksi, token)
                }
                daftar += ObjekRuang3D.Furnitur(depth = 1.50f) {
                    gambarTanaman3D(proyeksi, token, denyutNapas)
                }
                daftar += ObjekRuang3D.Furnitur(depth = 1.66f) {
                    gambarSofaIstirahat3D(proyeksi, token)
                }

                karakterList.forEach { k ->
                    daftar += ObjekRuang3D.Karakter(depth = k.x + k.y, status = k)
                }
                daftar += ObjekRuang3D.Kucing(depth = kucingStatus.x + kucingStatus.y, status = kucingStatus)
                daftar.sortedBy { it.depth }
            }

            itemDepthSorted.forEach { item ->
                when (item) {
                    is ObjekRuang3D.Furnitur -> {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            item.gambar(this)
                        }
                    }

                    is ObjekRuang3D.Karakter -> {
                        val k = item.status
                        val akun = petaAkun[k.idAkun]
                        val res = petaResource[k.idAkun]
                        val titikLayar = proyeksi.keLayar(k.x, k.y, z = 0f)
                        val posX = (titikLayar.x - setengahW).roundToInt()
                        val posY = (titikLayar.y - jangkarKakiY).roundToInt()
                        val dipilih = idKarakterDisorot == k.idAkun

                        Karakter3DKantor(
                            status = k,
                            akun = akun,
                            pathAvatar = res?.pathAvatarLokal.orEmpty(),
                            faseNapas = denyutNapas,
                            dipilih = dipilih,
                            modifier = Modifier
                                .offset { IntOffset(posX, posY) }
                                .clickable {
                                    idKarakterDisorot = if (dipilih) null else k.idAkun
                                },
                        )
                    }

                    is ObjekRuang3D.Kucing -> {
                        val c = item.status
                        val titikLayar = proyeksi.keLayar(c.x, c.y, z = 0f)
                        val posX = (titikLayar.x - with(density) { 18.dp.toPx() }).roundToInt()
                        val posY = (titikLayar.y - with(density) { 30.dp.toPx() }).roundToInt()
                        Kucing3DKantor(
                            status = c,
                            faseNapas = denyutNapas,
                            dipilih = idKarakterDisorot == ID_KUCING_KANTOR,
                            modifier = Modifier
                                .offset { IntOffset(posX, posY) }
                                .clickable {
                                    idKarakterDisorot = if (idKarakterDisorot == ID_KUCING_KANTOR) null else ID_KUCING_KANTOR
                                },
                        )
                    }
                }
            }
        }

        if (idKarakterDisorot == ID_KUCING_KANTOR) {
            val statusKucingTeks = when {
                kucingStatus.sedangBerjalan -> "Keliling kantor (トコトコ)"
                kucingStatus.tidur -> "Tidur nyenyak (Zzz)"
                else -> "Meow santai di ruangan"
            }
            Text(
                text = "Kucing Kantor (Mochi ネコ): $statusKucingTeks",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = token.teksUtama,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        } else {
            val infoSorot = karakterList.firstOrNull { it.idAkun == idKarakterDisorot }
                ?: karakterList.firstOrNull { it.sorotAktif }
            if (infoSorot != null) {
                Text(
                    text = "${infoSorot.alias} (${infoSorot.peran.label}): ${infoSorot.aktivitasSekarang.labelSingkat} (${infoSorot.zonaTujuan.label})",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = token.teksUtama,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (!misiBerjalan) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ChipArahZona(
                    teks = "Otomatis",
                    terpilih = zonaPaksaBebas == null,
                    saatKlik = { zonaPaksaBebas = null },
                )
                listOf(
                    ZonaKantor.MEJA_KERJA,
                    ZonaKantor.MEETING,
                    ZonaKantor.PANTRY,
                    ZonaKantor.ISTIRAHAT,
                ).forEach { zona ->
                    ChipArahZona(
                        teks = "${zona.labelJepang} ${zona.label}",
                        terpilih = zonaPaksaBebas == zona,
                        saatKlik = { zonaPaksaBebas = if (zonaPaksaBebas == zona) null else zona },
                    )
                }
            }
        }
    }
}

@Composable
private fun LabelZonaDenah(
    teks: String,
    modifier: Modifier = Modifier,
) {
    val token = LocalTokenMuse.current
    val bentuk = ingatBentukJajarGenjang(kemiringan = 4.dp)
    Box(
        modifier = modifier
            .clip(bentuk)
            .background(token.kartuUtama.copy(alpha = 0.94f))
            .border(1.dp, token.tintaPanel, bentuk)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = teks,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.3.sp,
            ),
            color = token.teksUtama,
        )
    }
}

@Composable
private fun ChipArahZona(
    teks: String,
    terpilih: Boolean,
    saatKlik: () -> Unit,
) {
    val token = LocalTokenMuse.current
    val bentuk = ingatBentukKoma(potongKananAtas = 7.dp, potongKiriBawah = 7.dp, potongSudutLain = 0.dp)
    Box(
        modifier = Modifier
            .clip(bentuk)
            .background(if (terpilih) token.tintaPanel else token.kartuSekunder)
            .border(1.1.dp, token.tintaPanel, bentuk)
            .clickable(onClick = saatKlik)
            .padding(horizontal = 9.dp, vertical = 4.dp),
    ) {
        Text(
            text = teks,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
            color = if (terpilih) token.kartuUtama else token.teksUtama,
            maxLines = 1,
        )
    }
}

@Composable
private fun Karakter3DKantor(
    status: StatusKarakterKantor,
    akun: AkunMuse?,
    pathAvatar: String,
    faseNapas: Float,
    dipilih: Boolean,
    modifier: Modifier = Modifier,
) {
    val token = LocalTokenMuse.current
    val ayunY = if (status.sedangBerjalan) -abs(sin(status.faseLangkah)) * 3.8f else sin(faseNapas) * 0.8f
    val dudukSantai = !status.sedangBerjalan &&
        (status.aktivitasSekarang == AktivitasKarakter.ISTIRAHAT || status.aktivitasSekarang == AktivitasKarakter.RAPAT)
    val warnaBingkai = when {
        status.sorotAktif || dipilih -> token.aksenUtama
        else -> token.tintaPanel
    }

    Column(
        modifier = modifier.width(56.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val tampilBadge = status.sorotAktif || !status.sedangBerjalan || dipilih
        if (tampilBadge) {
            val bentukBalon = RoundedCornerShape(5.dp)
            val warnaLatarBadge = if (status.sorotAktif) token.aksenUtama else token.kartuUtama
            val warnaTeksBadge = if (status.sorotAktif) token.teksPadaAksen else token.teksUtama
            val labelStatus = when {
                status.sorotAktif && status.aktivitasSekarang == AktivitasKarakter.BERBICARA -> status.aktivitasSekarang.sfxManga
                status.aktivitasSekarang == AktivitasKarakter.MENGETIK_PC && sin(faseNapas * 2f) > 0f -> status.aktivitasSekarang.sfxManga
                status.aktivitasSekarang == AktivitasKarakter.MINUM_PANTRY && sin(faseNapas * 1.5f) > 0.2f -> status.aktivitasSekarang.sfxManga
                else -> status.aktivitasSekarang.labelSingkat
            }
            Box(
                modifier = Modifier
                    .clip(bentukBalon)
                    .background(warnaLatarBadge)
                    .border(1.dp, token.tintaPanel, bentukBalon)
                    .padding(horizontal = 4.dp, vertical = 1.dp),
            ) {
                Text(
                    text = labelStatus,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 7.5.sp,
                        fontWeight = FontWeight.Black,
                    ),
                    color = warnaTeksBadge,
                    maxLines = 1,
                )
            }
        } else {
            Spacer(modifier = Modifier.height(14.dp))
        }

        Box(
            modifier = Modifier.height(42.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            // Bayangan elips di lantai 3D tepat di bawah kaki karakter
            Canvas(modifier = Modifier.size(width = 28.dp, height = 10.dp)) {
                drawOval(
                    color = token.tintaPanel.copy(alpha = if (status.sorotAktif) 0.34f else 0.22f),
                    topLeft = Offset(2f, 2f),
                    size = Size(size.width - 4f, size.height - 3f),
                )
            }

            Column(
                modifier = Modifier.offset {
                    val dudukTurun = if (dudukSantai) 2 else 0
                    IntOffset(0, ayunY.roundToInt() + dudukTurun)
                },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                AvatarAkunMuse(
                    nama = status.alias,
                    warnaHex = akun?.warnaPenanda?.kodeHex ?: 0xFF0A84FFL,
                    aktif = false,
                    pathAvatarLokal = pathAvatar,
                    ukuran = 26.dp,
                    warnaBingkai = warnaBingkai,
                )

                Canvas(modifier = Modifier.size(width = 24.dp, height = 14.dp)) {
                    val w = size.width
                    val h = size.height
                    val warnaKaos = when (status.peran) {
                        PeranKantor.MANDOR -> token.aksenUtama
                        PeranKantor.REVIEWER -> token.merahTeks
                        PeranKantor.RISET -> token.hijauTeks
                        else -> token.tintaPanel
                    }
                    drawRoundRect(
                        color = warnaKaos,
                        topLeft = Offset(w * 0.24f, 0f),
                        size = Size(w * 0.52f, h * 0.54f),
                        cornerRadius = CornerRadius(4f, 4f),
                    )
                    drawRoundRect(
                        color = token.tintaPanel,
                        topLeft = Offset(w * 0.24f, 0f),
                        size = Size(w * 0.52f, h * 0.54f),
                        cornerRadius = CornerRadius(4f, 4f),
                        style = Stroke(width = 1.6f),
                    )

                    val ayunKaki = if (status.sedangBerjalan) sin(status.faseLangkah) * 3.8f else 0f
                    val ayunTangan = when {
                        status.aktivitasSekarang == AktivitasKarakter.MENGETIK_PC -> sin(faseNapas * 4.5f) * 2.2f
                        status.sedangBerjalan -> cos(status.faseLangkah) * 2.6f
                        else -> 0f
                    }
                    val lenganX = if (status.hadapKanan) w * 0.80f else w * 0.20f
                    drawLine(
                        color = token.tintaPanel,
                        start = Offset(w * 0.50f, h * 0.18f),
                        end = Offset(lenganX, h * 0.44f + ayunTangan),
                        strokeWidth = 2.6f,
                        cap = StrokeCap.Round,
                    )
                    if (status.aktivitasSekarang == AktivitasKarakter.MINUM_PANTRY) {
                        drawRoundRect(
                            color = token.amberTeks,
                            topLeft = Offset(lenganX - 3.5f, h * 0.22f),
                            size = Size(7f, 7f),
                            cornerRadius = CornerRadius(2f, 2f),
                        )
                    }

                    drawLine(
                        color = token.tintaPanel,
                        start = Offset(w * 0.39f, h * 0.54f),
                        end = Offset(w * 0.35f + ayunKaki, h * 0.94f),
                        strokeWidth = 3f,
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = token.tintaPanel,
                        start = Offset(w * 0.61f, h * 0.54f),
                        end = Offset(w * 0.65f - ayunKaki, h * 0.94f),
                        strokeWidth = 3f,
                        cap = StrokeCap.Round,
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(token.kartuUtama.copy(alpha = 0.92f))
                .padding(horizontal = 4.dp),
        ) {
            Text(
                text = status.alias,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                ),
                color = token.teksUtama,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private const val ID_KUCING_KANTOR = "kucing-kantor-mochi"

@Composable
private fun Kucing3DKantor(
    status: StatusKucingKantor,
    faseNapas: Float,
    dipilih: Boolean,
    modifier: Modifier = Modifier,
) {
    val token = LocalTokenMuse.current
    val ayunY = if (status.sedangBerjalan) -abs(sin(status.faseLangkah)) * 2.2f else 0f
    val warnaBulu = token.amberTeks

    Column(
        modifier = modifier.width(36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (!status.sedangBerjalan || dipilih) {
            val bentukTag = RoundedCornerShape(4.dp)
            Box(
                modifier = Modifier
                    .clip(bentukTag)
                    .background(if (dipilih) token.aksenUtama else token.kartuUtama)
                    .border(1.dp, token.tintaPanel, bentukTag)
                    .padding(horizontal = 3.dp, vertical = 0.5.dp),
            ) {
                Text(
                    text = if (status.tidur) "Zzz" else "Meow",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.5.sp, fontWeight = FontWeight.Black),
                    color = if (dipilih) token.teksPadaAksen else token.teksUtama,
                )
            }
        } else {
            Spacer(modifier = Modifier.height(10.dp))
        }

        Canvas(
            modifier = Modifier
                .size(width = 30.dp, height = 20.dp)
                .offset { IntOffset(0, ayunY.roundToInt()) },
        ) {
            val w = size.width
            val h = size.height
            val tinta = token.tintaPanel

            // Bayangan di lantai
            drawOval(tinta.copy(alpha = 0.22f), Offset(w * 0.16f, h * 0.74f), Size(w * 0.68f, h * 0.22f))

            // Ekor melengkung bergoyang
            val arah = if (status.hadapKanan) 1f else -1f
            val ekorPangkalX = if (status.hadapKanan) w * 0.26f else w * 0.74f
            val ekorUjungX = ekorPangkalX - arah * (w * 0.16f) + sin(faseNapas * 2.4f) * 2.5f
            drawPath(
                Path().apply {
                    moveTo(ekorPangkalX, h * 0.60f)
                    quadraticBezierTo(ekorPangkalX - arah * 5f, h * 0.25f, ekorUjungX, h * 0.24f)
                },
                color = warnaBulu,
                style = Stroke(width = 2.6f, cap = StrokeCap.Round),
            )

            // Badan kucing bulat gemuk
            val badanX = if (status.hadapKanan) w * 0.24f else w * 0.22f
            drawOval(warnaBulu, Offset(badanX, h * 0.38f), Size(w * 0.50f, h * 0.42f))
            drawOval(tinta, Offset(badanX, h * 0.38f), Size(w * 0.50f, h * 0.42f), style = Stroke(1.3f))

            // Kaki mini
            val langkahKucing = if (status.sedangBerjalan) sin(status.faseLangkah) * 2.2f else 0f
            drawLine(tinta, Offset(w * 0.36f, h * 0.74f), Offset(w * 0.35f + langkahKucing, h * 0.88f), 2.1f, StrokeCap.Round)
            drawLine(tinta, Offset(w * 0.60f, h * 0.74f), Offset(w * 0.61f - langkahKucing, h * 0.88f), 2.1f, StrokeCap.Round)

            // Kepala bulat + 2 telinga segitiga lancip
            val kepX = if (status.hadapKanan) w * 0.68f else w * 0.32f
            val kepY = h * 0.36f
            val telingaKiri = Path().apply {
                moveTo(kepX - 5.5f, kepY - 2f); lineTo(kepX - 7f, kepY - 10f); lineTo(kepX - 1f, kepY - 5f); close()
            }
            val telingaKanan = Path().apply {
                moveTo(kepX + 5.5f, kepY - 2f); lineTo(kepX + 7f, kepY - 10f); lineTo(kepX + 1f, kepY - 5f); close()
            }
            listOf(telingaKiri, telingaKanan).forEach { t ->
                drawPath(t, warnaBulu)
                drawPath(t, tinta, style = Stroke(1.2f))
            }
            drawCircle(token.kartuUtama, radius = 6.5f, center = Offset(kepX, kepY))
            drawCircle(tinta, radius = 6.5f, center = Offset(kepX, kepY), style = Stroke(1.3f))

            // Mata & kumis kucing
            if (status.tidur) {
                drawLine(tinta, Offset(kepX - 3.5f, kepY), Offset(kepX - 1f, kepY), 1.2f)
                drawLine(tinta, Offset(kepX + 1f, kepY), Offset(kepX + 3.5f, kepY), 1.2f)
            } else {
                drawCircle(tinta, 1.1f, Offset(kepX - 2.2f, kepY - 0.5f))
                drawCircle(tinta, 1.1f, Offset(kepX + 2.2f, kepY - 0.5f))
            }
            drawCircle(token.aksenUtama, 1.0f, Offset(kepX, kepY + 1.5f))
        }
    }
}

private fun DrawScope.gambarLatarDanDindingIso3D(
    proyeksi: ProyeksiIso3D,
    token: TokenPermukaanMuse,
    faseNapas: Float,
    adaMeeting: Boolean,
) {
    val tinta = token.tintaPanel
    val warnaAtasLantai = token.kartuUtama
    val warnaSisiLantaiKiri = lerp(token.kartuSekunder, tinta, 0.14f)
    val warnaSisiLantaiKanan = lerp(token.kartuSekunder, tinta, 0.24f)

    gambarBalok3D(
        proyeksi = proyeksi,
        u1 = 0f,
        v1 = 0f,
        u2 = 1f,
        v2 = 1f,
        zBawah = -0.045f,
        zAtas = 0f,
        warnaAtas = warnaAtasLantai,
        warnaKiri = warnaSisiLantaiKiri,
        warnaKanan = warnaSisiLantaiKanan,
        warnaGaris = tinta,
        tebalGaris = 2.2f,
    )

    val langkahGrid = 0.125f
    var g = langkahGrid
    while (g < 1f) {
        drawLine(
            color = token.batasHalus.copy(alpha = 0.45f),
            start = proyeksi.keLayar(g, 0f, 0f),
            end = proyeksi.keLayar(g, 1f, 0f),
            strokeWidth = 0.9f,
        )
        drawLine(
            color = token.batasHalus.copy(alpha = 0.45f),
            start = proyeksi.keLayar(0f, g, 0f),
            end = proyeksi.keLayar(1f, g, 0f),
            strokeWidth = 0.9f,
        )
        g += langkahGrid
    }

    gambarKotakLantai3D(
        proyeksi = proyeksi,
        u1 = 0.58f,
        v1 = 0.55f,
        u2 = 0.94f,
        v2 = 0.93f,
        warna = token.kartuSekunder.copy(alpha = 0.85f),
        garis = tinta.copy(alpha = 0.45f),
    )
    gambarKotakLantai3D(
        proyeksi = proyeksi,
        u1 = 0.05f,
        v1 = 0.52f,
        u2 = 0.53f,
        v2 = 0.94f,
        warna = if (adaMeeting) token.aksenUtama.copy(alpha = 0.10f) else token.kartuSekunder.copy(alpha = 0.55f),
        garis = if (adaMeeting) token.aksenUtama else tinta.copy(alpha = 0.45f),
    )

    val warnaDindingKiri = lerp(token.kartuSekunder, token.kartuUtama, 0.35f)
    val warnaDindingKanan = token.kartuSekunder
    gambarDindingV3D(proyeksi, u = 0f, v1 = 0f, v2 = 1f, z1 = 0f, z2 = 0.165f, warna = warnaDindingKiri, garis = tinta)
    gambarDindingU3D(proyeksi, v = 0f, u1 = 0f, u2 = 1f, z1 = 0f, z2 = 0.165f, warna = warnaDindingKanan, garis = tinta)

    gambarDindingV3D(
        proyeksi = proyeksi,
        u = 0.002f,
        v1 = 0.18f,
        v2 = 0.46f,
        z1 = 0.05f,
        z2 = 0.135f,
        warna = Color(0xFFBAE6FD).copy(alpha = 0.65f),
        garis = tinta,
    )
    val sinar = Path().apply {
        val a = proyeksi.keLayar(0f, 0.18f, 0f)
        val b = proyeksi.keLayar(0f, 0.46f, 0f)
        val c = proyeksi.keLayar(0.24f, 0.46f, 0f)
        val d = proyeksi.keLayar(0.24f, 0.18f, 0f)
        moveTo(a.x, a.y)
        lineTo(b.x, b.y)
        lineTo(c.x, c.y)
        lineTo(d.x, d.y)
        close()
    }
    drawPath(sinar, color = token.kartuUtama.copy(alpha = 0.38f))

    val pusatJam = proyeksi.keLayar(0.74f, 0.005f, 0.115f)
    drawCircle(token.kartuUtama, radius = 9.5f, center = pusatJam)
    drawCircle(tinta, radius = 9.5f, center = pusatJam, style = Stroke(1.8f))
    drawLine(
        color = tinta,
        start = pusatJam,
        end = Offset(pusatJam.x + cos(faseNapas) * 6f, pusatJam.y + sin(faseNapas) * 6f),
        strokeWidth = 1.6f,
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.gambarUnitMejaPc3D(
    proyeksi: ProyeksiIso3D,
    token: TokenPermukaanMuse,
    mu: Float,
    mv: Float,
    layarAktif: Color,
) {
    val tinta = token.tintaPanel
    val sisiKiri = lerp(token.kartuSekunder, tinta, 0.14f)
    val sisiKanan = lerp(token.kartuSekunder, tinta, 0.24f)
    val u2 = mu + 0.115f
    val v2 = mv + 0.062f

    // 4 kaki meja ramping menyentuh lantai
    listOf(
        mu + 0.008f to mv + 0.008f,
        u2 - 0.008f to mv + 0.008f,
        mu + 0.008f to v2 - 0.008f,
        u2 - 0.008f to v2 - 0.008f,
    ).forEach { (ku, kv) ->
        drawLine(
            color = tinta,
            start = proyeksi.keLayar(ku, kv, 0f),
            end = proyeksi.keLayar(ku, kv, 0.044f),
            strokeWidth = 2.2f,
            cap = StrokeCap.Round,
        )
    }

    // Daun meja tipis melayang (bukan balok pejal sampai lantai)
    gambarBalok3D(
        proyeksi = proyeksi,
        u1 = mu,
        v1 = mv,
        u2 = u2,
        v2 = v2,
        zBawah = 0.044f,
        zAtas = 0.055f,
        warnaAtas = token.kartuUtama,
        warnaKiri = sisiKiri,
        warnaKanan = sisiKanan,
        warnaGaris = tinta,
        tebalGaris = 1.6f,
    )

    // Keyboard + mouse mungil di atas meja
    gambarKotakPermukaan3D(
        proyeksi = proyeksi,
        u1 = mu + 0.032f,
        v1 = mv + 0.036f,
        u2 = mu + 0.078f,
        v2 = mv + 0.052f,
        z = 0.056f,
        warna = token.kartuSekunder,
        garis = tinta,
    )
    val mousePos = proyeksi.keLayar(mu + 0.094f, mv + 0.044f, 0.057f)
    drawCircle(tinta, radius = 2.3f, center = mousePos)

    // Tiang penyangga & layar monitor tipis
    val tengahU = mu + 0.057f
    drawLine(
        color = tinta,
        start = proyeksi.keLayar(tengahU, mv + 0.016f, 0.055f),
        end = proyeksi.keLayar(tengahU, mv + 0.016f, 0.070f),
        strokeWidth = 2.6f,
    )
    gambarBalok3D(
        proyeksi = proyeksi,
        u1 = mu + 0.025f,
        v1 = mv + 0.012f,
        u2 = mu + 0.090f,
        v2 = mv + 0.021f,
        zBawah = 0.068f,
        zAtas = 0.114f,
        warnaAtas = tinta,
        warnaKiri = layarAktif,
        warnaKanan = tinta,
        warnaGaris = tinta,
        tebalGaris = 1.4f,
    )
    // Garis teks kode menyala pada layar monitor
    drawLine(
        color = Color.White.copy(alpha = 0.85f),
        start = proyeksi.keLayar(mu + 0.033f, mv + 0.021f, 0.098f),
        end = proyeksi.keLayar(mu + 0.074f, mv + 0.021f, 0.098f),
        strokeWidth = 1.4f,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = Color.White.copy(alpha = 0.65f),
        start = proyeksi.keLayar(mu + 0.033f, mv + 0.021f, 0.084f),
        end = proyeksi.keLayar(mu + 0.064f, mv + 0.021f, 0.084f),
        strokeWidth = 1.4f,
        cap = StrokeCap.Round,
    )

    // Kursi kantor berputar di depan meja
    val ku = mu + 0.057f
    val kv = mv + 0.095f
    drawLine(tinta, proyeksi.keLayar(ku, kv, 0f), proyeksi.keLayar(ku, kv, 0.026f), strokeWidth = 2.2f)
    drawOval(
        color = token.kartuSekunder,
        topLeft = Offset(proyeksi.keLayar(ku, kv, 0.026f).x - 7f, proyeksi.keLayar(ku, kv, 0.026f).y - 4f),
        size = Size(14f, 8f),
    )
    drawOval(
        color = tinta,
        topLeft = Offset(proyeksi.keLayar(ku, kv, 0.026f).x - 7f, proyeksi.keLayar(ku, kv, 0.026f).y - 4f),
        size = Size(14f, 8f),
        style = Stroke(1.3f),
    )
}

private fun DrawScope.gambarPantry3D(
    proyeksi: ProyeksiIso3D,
    token: TokenPermukaanMuse,
    faseNapas: Float,
    adaMinumPantry: Boolean,
) {
    val tinta = token.tintaPanel
    val sisiKiri = lerp(token.kartuSekunder, tinta, 0.14f)
    val sisiKanan = lerp(token.kartuSekunder, tinta, 0.24f)

    // Kabinet bawah & daun meja bar tipis di atasnya
    gambarBalok3D(
        proyeksi = proyeksi,
        u1 = 0.61f,
        v1 = 0.095f,
        u2 = 0.92f,
        v2 = 0.185f,
        zBawah = 0f,
        zAtas = 0.060f,
        warnaAtas = token.kartuSekunder,
        warnaKiri = sisiKiri,
        warnaKanan = sisiKanan,
        warnaGaris = tinta,
        tebalGaris = 1.6f,
    )
    // Garis pintu kabinet & gagang laci pantry
    listOf(0.71f, 0.82f).forEach { pu ->
        drawLine(
            color = tinta,
            start = proyeksi.keLayar(pu, 0.186f, 0.004f),
            end = proyeksi.keLayar(pu, 0.186f, 0.056f),
            strokeWidth = 1.2f,
        )
    }
    gambarBalok3D(
        proyeksi = proyeksi,
        u1 = 0.60f,
        v1 = 0.09f,
        u2 = 0.93f,
        v2 = 0.195f,
        zBawah = 0.060f,
        zAtas = 0.070f,
        warnaAtas = token.kartuUtama,
        warnaKiri = sisiKiri,
        warnaKanan = sisiKanan,
        warnaGaris = tinta,
        tebalGaris = 1.7f,
    )

    // Mesin espresso (dasar + kepala seduh + 2 cangkir kecil)
    gambarBalok3D(
        proyeksi = proyeksi,
        u1 = 0.64f,
        v1 = 0.115f,
        u2 = 0.71f,
        v2 = 0.165f,
        zBawah = 0.070f,
        zAtas = 0.122f,
        warnaAtas = if (adaMinumPantry) token.aksenUtama else tinta,
        warnaKiri = tinta,
        warnaKanan = token.aksenUtama,
        warnaGaris = tinta,
        tebalGaris = 1.4f,
    )
    val cangkir1 = proyeksi.keLayar(0.74f, 0.155f, 0.076f)
    val cangkir2 = proyeksi.keLayar(0.765f, 0.155f, 0.076f)
    listOf(cangkir1, cangkir2).forEach { c ->
        drawRoundRect(token.kartuUtama, Offset(c.x - 3f, c.y - 3f), Size(6f, 5.5f), CornerRadius(1.5f, 1.5f))
        drawRoundRect(tinta, Offset(c.x - 3f, c.y - 3f), Size(6f, 5.5f), CornerRadius(1.5f, 1.5f), style = Stroke(1.2f))
    }

    // Uap kopi melengkung naik
    val uapTurun = ((sin(faseNapas) + 1f) * 0.5f) * 0.022f
    val u1p = proyeksi.keLayar(0.675f, 0.14f, 0.128f)
    val u2p = proyeksi.keLayar(0.682f, 0.14f, 0.148f + uapTurun * 0.5f)
    val u3p = proyeksi.keLayar(0.672f, 0.14f, 0.168f + uapTurun)
    drawPath(
        Path().apply { moveTo(u1p.x, u1p.y); quadraticBezierTo(u2p.x + 3f, u2p.y, u3p.x, u3p.y) },
        color = token.teksSekunder.copy(alpha = 0.7f),
        style = Stroke(width = 1.8f, cap = StrokeCap.Round),
    )

    // Dispenser & Galon Air silinder rounded (bukan kubus biru!)
    val dispAlas = proyeksi.keLayar(0.86f, 0.145f, 0.070f)
    val dispAtas = proyeksi.keLayar(0.86f, 0.145f, 0.110f)
    drawRoundRect(
        color = token.kartuUtama,
        topLeft = Offset(dispAtas.x - 7.5f, dispAtas.y),
        size = Size(15f, (dispAlas.y - dispAtas.y).coerceAtLeast(8f)),
        cornerRadius = CornerRadius(3f, 3f),
    )
    drawRoundRect(
        color = tinta,
        topLeft = Offset(dispAtas.x - 7.5f, dispAtas.y),
        size = Size(15f, (dispAlas.y - dispAtas.y).coerceAtLeast(8f)),
        cornerRadius = CornerRadius(3f, 3f),
        style = Stroke(1.4f),
    )
    // Keran merah-biru kecil di bodi dispenser
    drawCircle(token.aksenUtama, radius = 1.6f, center = Offset(dispAtas.x - 2.5f, dispAtas.y + 6f))
    drawCircle(Color(0xFF3B82F6), radius = 1.6f, center = Offset(dispAtas.x + 2.5f, dispAtas.y + 6f))
    // Galon air bening berbentuk botol membulat di atas dispenser
    val galonTop = proyeksi.keLayar(0.86f, 0.145f, 0.155f)
    drawRoundRect(
        color = Color(0xFF93C5FD).copy(alpha = 0.9f),
        topLeft = Offset(galonTop.x - 6.5f, galonTop.y),
        size = Size(13f, (dispAtas.y - galonTop.y + 2f).coerceAtLeast(8f)),
        cornerRadius = CornerRadius(6f, 6f),
    )
    drawRoundRect(
        color = tinta,
        topLeft = Offset(galonTop.x - 6.5f, galonTop.y),
        size = Size(13f, (dispAtas.y - galonTop.y + 2f).coerceAtLeast(8f)),
        cornerRadius = CornerRadius(6f, 6f),
        style = Stroke(1.4f),
    )
}

private fun DrawScope.gambarMejaMeeting3D(
    proyeksi: ProyeksiIso3D,
    token: TokenPermukaanMuse,
    adaMeeting: Boolean,
) {
    val tinta = token.tintaPanel
    val sisiKiri = lerp(token.kartuSekunder, tinta, 0.14f)
    val sisiKanan = lerp(token.kartuSekunder, tinta, 0.24f)

    // Penyangga kaki tengah meja rapat (ruang bawah kolong meja terlihat terbuka)
    gambarBalok3D(
        proyeksi = proyeksi,
        u1 = 0.25f,
        v1 = 0.70f,
        u2 = 0.33f,
        v2 = 0.76f,
        zBawah = 0f,
        zAtas = 0.048f,
        warnaAtas = sisiKiri,
        warnaKiri = sisiKiri,
        warnaKanan = sisiKanan,
        warnaGaris = tinta,
        tebalGaris = 1.4f,
    )

    // Daun meja rapat segi delapan tipis melayang
    gambarMejaSegiDelapan3D(
        proyeksi = proyeksi,
        u1 = 0.17f,
        v1 = 0.65f,
        u2 = 0.41f,
        v2 = 0.81f,
        zBawah = 0.046f,
        zAtas = 0.058f,
        warnaAtas = token.kartuUtama,
        warnaSisi = if (adaMeeting) token.aksenUtama.copy(alpha = 0.82f) else sisiKanan,
        garis = if (adaMeeting) token.aksenUtama else tinta,
        tebal = if (adaMeeting) 2.2f else 1.7f,
    )

    // Kertas agenda + pena + 2 gelas air di atas meja rapat
    gambarKotakPermukaan3D(proyeksi, 0.24f, 0.69f, 0.31f, 0.75f, 0.059f, Color.White, tinta)
    gambarKotakPermukaan3D(proyeksi, 0.33f, 0.73f, 0.38f, 0.78f, 0.059f, Color.White, tinta)
    listOf(0.22f to 0.76f, 0.35f to 0.69f).forEach { (gu, gv) ->
        val gp = proyeksi.keLayar(gu, gv, 0.062f)
        drawCircle(Color(0xFFBFDBFE), radius = 2.6f, center = gp)
        drawCircle(tinta, radius = 2.6f, center = gp, style = Stroke(1f))
    }
}

private fun DrawScope.gambarMejaKopi3D(
    proyeksi: ProyeksiIso3D,
    token: TokenPermukaanMuse,
) {
    val tinta = token.tintaPanel
    val sisiKiri = lerp(token.kartuSekunder, tinta, 0.14f)
    val sisiKanan = lerp(token.kartuSekunder, tinta, 0.24f)
    val u1 = 0.70f
    val v1 = 0.64f
    val u2 = 0.81f
    val v2 = 0.70f

    // 4 kaki meja kopi ramping
    listOf(
        u1 + 0.01f to v1 + 0.01f,
        u2 - 0.01f to v1 + 0.01f,
        u1 + 0.01f to v2 - 0.01f,
        u2 - 0.01f to v2 - 0.01f,
    ).forEach { (ku, kv) ->
        drawLine(tinta, proyeksi.keLayar(ku, kv, 0f), proyeksi.keLayar(ku, kv, 0.028f), strokeWidth = 1.8f)
    }

    // Top meja tipis + majalah di atasnya
    gambarBalok3D(
        proyeksi = proyeksi,
        u1 = u1,
        v1 = v1,
        u2 = u2,
        v2 = v2,
        zBawah = 0.028f,
        zAtas = 0.036f,
        warnaAtas = token.kartuUtama,
        warnaKiri = sisiKiri,
        warnaKanan = sisiKanan,
        warnaGaris = tinta,
        tebalGaris = 1.4f,
    )
    gambarKotakPermukaan3D(proyeksi, 0.73f, 0.655f, 0.78f, 0.685f, 0.037f, token.aksenUtama.copy(alpha = 0.8f), tinta)
}

private fun DrawScope.gambarSofaIstirahat3D(
    proyeksi: ProyeksiIso3D,
    token: TokenPermukaanMuse,
) {
    val tinta = token.tintaPanel
    val sisiKanan = lerp(token.kartuSekunder, tinta, 0.24f)
    val warnaKain = token.aksenUtama.copy(alpha = 0.84f)
    val warnaBantal = token.kartuSekunder

    // Kaki kayu sofa kecil di 4 sudut
    listOf(0.65f to 0.82f, 0.88f to 0.82f, 0.65f to 0.90f, 0.88f to 0.90f).forEach { (su, sv) ->
        drawLine(tinta, proyeksi.keLayar(su, sv, 0f), proyeksi.keLayar(su, sv, 0.014f), strokeWidth = 2.2f)
    }

    // Dudukan sofa terangkat di atas kaki + garis belahan 2 bantal dudukan
    gambarBalok3D(
        proyeksi = proyeksi,
        u1 = 0.64f,
        v1 = 0.82f,
        u2 = 0.89f,
        v2 = 0.90f,
        zBawah = 0.014f,
        zAtas = 0.044f,
        warnaAtas = warnaBantal,
        warnaKiri = warnaKain,
        warnaKanan = sisiKanan,
        warnaGaris = tinta,
        tebalGaris = 1.6f,
    )
    drawLine(
        color = tinta,
        start = proyeksi.keLayar(0.765f, 0.82f, 0.044f),
        end = proyeksi.keLayar(0.765f, 0.87f, 0.044f),
        strokeWidth = 1.4f,
    )

    // Sandaran belakang + sandaran tangan kiri & kanan sofa
    gambarBalok3D(
        proyeksi = proyeksi,
        u1 = 0.64f,
        v1 = 0.875f,
        u2 = 0.89f,
        v2 = 0.905f,
        zBawah = 0.044f,
        zAtas = 0.092f,
        warnaAtas = warnaKain,
        warnaKiri = warnaKain,
        warnaKanan = sisiKanan,
        warnaGaris = tinta,
        tebalGaris = 1.6f,
    )
    gambarBalok3D(
        proyeksi = proyeksi,
        u1 = 0.64f,
        v1 = 0.82f,
        u2 = 0.67f,
        v2 = 0.88f,
        zBawah = 0.044f,
        zAtas = 0.072f,
        warnaAtas = warnaKain,
        warnaKiri = warnaKain,
        warnaKanan = sisiKanan,
        warnaGaris = tinta,
        tebalGaris = 1.4f,
    )
    gambarBalok3D(
        proyeksi = proyeksi,
        u1 = 0.86f,
        v1 = 0.82f,
        u2 = 0.89f,
        v2 = 0.88f,
        zBawah = 0.044f,
        zAtas = 0.072f,
        warnaAtas = warnaKain,
        warnaKiri = warnaKain,
        warnaKanan = sisiKanan,
        warnaGaris = tinta,
        tebalGaris = 1.4f,
    )

    // Bantal lempar empuk di sudut sofa
    val bp = proyeksi.keLayar(0.69f, 0.855f, 0.062f)
    drawRoundRect(token.kartuUtama, Offset(bp.x - 5f, bp.y - 5f), Size(10f, 9f), CornerRadius(3f, 3f))
    drawRoundRect(tinta, Offset(bp.x - 5f, bp.y - 5f), Size(10f, 9f), CornerRadius(3f, 3f), style = Stroke(1.2f))
}

private fun DrawScope.gambarTanaman3D(
    proyeksi: ProyeksiIso3D,
    token: TokenPermukaanMuse,
    faseNapas: Float,
) {
    val tinta = token.tintaPanel
    val bawah = proyeksi.keLayar(0.89f, 0.61f, 0f)
    val atas = proyeksi.keLayar(0.89f, 0.61f, 0.046f)

    // Pot terakota mengerucut (bukan kubus!)
    val potPath = Path().apply {
        moveTo(atas.x - 8f, atas.y)
        lineTo(atas.x + 8f, atas.y)
        lineTo(bawah.x + 5.5f, bawah.y)
        lineTo(bawah.x - 5.5f, bawah.y)
        close()
    }
    drawPath(potPath, color = token.amberTeks)
    drawPath(potPath, color = tinta, style = Stroke(1.5f))
    drawOval(tinta, Offset(atas.x - 8f, atas.y - 3f), Size(16f, 6f))

    // 5 helai daun botani melengkung yang bergoyang lembut
    val goyang = sin(faseNapas) * 2.0f
    val daunSudut = listOf(-12f to -14f, -6f to -20f, 1f to -22f, 8f to -18f, 13f to -12f)
    daunSudut.forEachIndexed { idx, (dx, dy) ->
        val arah = if (idx % 2 == 0) 1f else -1f
        val ujung = Offset(atas.x + dx + goyang * (0.7f + idx * 0.1f), atas.y + dy)
        val daun = Path().apply {
            moveTo(atas.x, atas.y - 1f)
            quadraticBezierTo(
                (atas.x + ujung.x) * 0.5f - 5f * arah,
                (atas.y + ujung.y) * 0.5f - 3f,
                ujung.x,
                ujung.y,
            )
            quadraticBezierTo(
                (atas.x + ujung.x) * 0.5f + 5f * arah,
                (atas.y + ujung.y) * 0.5f + 2f,
                atas.x,
                atas.y - 1f,
            )
            close()
        }
        drawPath(daun, color = if (idx % 2 == 0) token.hijauTeks else lerp(token.hijauTeks, Color.White, 0.22f))
        drawPath(daun, color = tinta, style = Stroke(1.2f))
    }
}

private fun DrawScope.gambarKotakPermukaan3D(
    proyeksi: ProyeksiIso3D,
    u1: Float,
    v1: Float,
    u2: Float,
    v2: Float,
    z: Float,
    warna: Color,
    garis: Color,
) {
    val a = proyeksi.keLayar(u1, v1, z)
    val b = proyeksi.keLayar(u2, v1, z)
    val c = proyeksi.keLayar(u2, v2, z)
    val d = proyeksi.keLayar(u1, v2, z)
    val p = Path().apply { moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); lineTo(d.x, d.y); close() }
    drawPath(p, color = warna)
    drawPath(p, color = garis, style = Stroke(1.1f))
}

private fun DrawScope.gambarMejaSegiDelapan3D(
    proyeksi: ProyeksiIso3D,
    u1: Float,
    v1: Float,
    u2: Float,
    v2: Float,
    zBawah: Float,
    zAtas: Float,
    warnaAtas: Color,
    warnaSisi: Color,
    garis: Color,
    tebal: Float,
) {
    val cu = 0.035f
    val cv = 0.030f
    val titikAtas = listOf(
        proyeksi.keLayar(u1 + cu, v1, zAtas),
        proyeksi.keLayar(u2 - cu, v1, zAtas),
        proyeksi.keLayar(u2, v1 + cv, zAtas),
        proyeksi.keLayar(u2, v2 - cv, zAtas),
        proyeksi.keLayar(u2 - cu, v2, zAtas),
        proyeksi.keLayar(u1 + cu, v2, zAtas),
        proyeksi.keLayar(u1, v2 - cv, zAtas),
        proyeksi.keLayar(u1, v1 + cv, zAtas),
    )
    val titikBawah = listOf(
        proyeksi.keLayar(u2, v1 + cv, zBawah),
        proyeksi.keLayar(u2, v2 - cv, zBawah),
        proyeksi.keLayar(u2 - cu, v2, zBawah),
        proyeksi.keLayar(u1 + cu, v2, zBawah),
        proyeksi.keLayar(u1, v2 - cv, zBawah),
    )
    // Tebal tepi depan meja rapat
    for (i in 0 until 4) {
        val seg = Path().apply {
            val a1 = titikAtas[i + 2]
            val a2 = titikAtas[i + 3]
            val b2 = titikBawah[i + 1]
            val b1 = titikBawah[i]
            moveTo(a1.x, a1.y); lineTo(a2.x, a2.y); lineTo(b2.x, b2.y); lineTo(b1.x, b1.y); close()
        }
        drawPath(seg, color = warnaSisi)
        drawPath(seg, color = garis, style = Stroke(tebal * 0.85f))
    }
    val pathAtas = Path().apply {
        moveTo(titikAtas[0].x, titikAtas[0].y)
        for (i in 1 until titikAtas.size) lineTo(titikAtas[i].x, titikAtas[i].y)
        close()
    }
    drawPath(pathAtas, color = warnaAtas)
    drawPath(pathAtas, color = garis, style = Stroke(tebal))
}

private fun DrawScope.gambarKotakLantai3D(
    proyeksi: ProyeksiIso3D,
    u1: Float,
    v1: Float,
    u2: Float,
    v2: Float,
    warna: Color,
    garis: Color,
) {
    val p0 = proyeksi.keLayar(u1, v1, 0f)
    val p1 = proyeksi.keLayar(u2, v1, 0f)
    val p2 = proyeksi.keLayar(u2, v2, 0f)
    val p3 = proyeksi.keLayar(u1, v2, 0f)
    val path = Path().apply {
        moveTo(p0.x, p0.y); lineTo(p1.x, p1.y); lineTo(p2.x, p2.y); lineTo(p3.x, p3.y); close()
    }
    drawPath(path, color = warna)
    drawPath(path, color = garis, style = Stroke(1.4f))
}

private fun DrawScope.gambarDindingV3D(
    proyeksi: ProyeksiIso3D,
    u: Float,
    v1: Float,
    v2: Float,
    z1: Float,
    z2: Float,
    warna: Color,
    garis: Color,
) {
    val a = proyeksi.keLayar(u, v1, z1)
    val b = proyeksi.keLayar(u, v2, z1)
    val c = proyeksi.keLayar(u, v2, z2)
    val d = proyeksi.keLayar(u, v1, z2)
    val p = Path().apply {
        moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); lineTo(d.x, d.y); close()
    }
    drawPath(p, color = warna)
    drawPath(p, color = garis, style = Stroke(1.8f))
}

private fun DrawScope.gambarDindingU3D(
    proyeksi: ProyeksiIso3D,
    v: Float,
    u1: Float,
    u2: Float,
    z1: Float,
    z2: Float,
    warna: Color,
    garis: Color,
) {
    val a = proyeksi.keLayar(u1, v, z1)
    val b = proyeksi.keLayar(u2, v, z1)
    val c = proyeksi.keLayar(u2, v, z2)
    val d = proyeksi.keLayar(u1, v, z2)
    val p = Path().apply {
        moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); lineTo(d.x, d.y); close()
    }
    drawPath(p, color = warna)
    drawPath(p, color = garis, style = Stroke(1.8f))
}

private fun DrawScope.gambarBalok3D(
    proyeksi: ProyeksiIso3D,
    u1: Float,
    v1: Float,
    u2: Float,
    v2: Float,
    zBawah: Float,
    zAtas: Float,
    warnaAtas: Color,
    warnaKiri: Color,
    warnaKanan: Color,
    warnaGaris: Color,
    tebalGaris: Float,
) {
    val t0 = proyeksi.keLayar(u1, v1, zAtas)
    val t1 = proyeksi.keLayar(u2, v1, zAtas)
    val t2 = proyeksi.keLayar(u2, v2, zAtas)
    val t3 = proyeksi.keLayar(u1, v2, zAtas)

    val b1 = proyeksi.keLayar(u2, v1, zBawah)
    val b2 = proyeksi.keLayar(u2, v2, zBawah)
    val b3 = proyeksi.keLayar(u1, v2, zBawah)

    // Sisi depan-kiri (v = v2)
    val sisiKiri = Path().apply {
        moveTo(t3.x, t3.y); lineTo(t2.x, t2.y); lineTo(b2.x, b2.y); lineTo(b3.x, b3.y); close()
    }
    drawPath(sisiKiri, color = warnaKiri)
    drawPath(sisiKiri, color = warnaGaris, style = Stroke(tebalGaris))

    // Sisi depan-kanan (u = u2)
    val sisiKanan = Path().apply {
        moveTo(t1.x, t1.y); lineTo(t2.x, t2.y); lineTo(b2.x, b2.y); lineTo(b1.x, b1.y); close()
    }
    drawPath(sisiKanan, color = warnaKanan)
    drawPath(sisiKanan, color = warnaGaris, style = Stroke(tebalGaris))

    // Permukaan atas
    val atas = Path().apply {
        moveTo(t0.x, t0.y); lineTo(t1.x, t1.y); lineTo(t2.x, t2.y); lineTo(t3.x, t3.y); close()
    }
    drawPath(atas, color = warnaAtas)
    drawPath(atas, color = warnaGaris, style = Stroke(tebalGaris))
}
