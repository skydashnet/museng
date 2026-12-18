package id.skydash.musevault.core

import kotlin.math.hypot
import kotlin.random.Random

enum class ZonaKantor(
    val label: String,
    val labelJepang: String,
) {
    MEJA_KERJA("Meja PC", "作業机"),
    MEETING("Meeting", "会議室"),
    PANTRY("Pantry", "給湯室"),
    ISTIRAHAT("Istirahat", "休憩"),
    JALAN_JALAN("Keliling", "散歩"),
}

enum class AktivitasKarakter(val labelSingkat: String, val sfxManga: String) {
    MENGETIK_PC("Ngetik PC", "カタカタ"),
    RAPAT("Meeting", "会議中"),
    BERBICARA("Berbicara", "ドン!"),
    MINUM_PANTRY("Ngopi", "ゴクゴク"),
    ISTIRAHAT("Istirahat", "フゥ.."),
    BERJALAN("Berjalan", "トコトコ"),
}

data class TitikDenah(
    val x: Float,
    val y: Float,
)

data class TargetZonaTerdeteksi(
    val zona: ZonaKantor,
    val aktivitas: AktivitasKarakter,
    val sedangSorotUtama: Boolean,
)

data class StatusKarakterKantor(
    val idAkun: String,
    val alias: String,
    val peran: PeranKantor,
    val x: Float,
    val y: Float,
    val targetX: Float,
    val targetY: Float,
    val waypointKoridor: TitikDenah? = null,
    val zonaTujuan: ZonaKantor,
    val aktivitasSekarang: AktivitasKarakter,
    val aktivitasTiba: AktivitasKarakter,
    val sedangBerjalan: Boolean,
    val hadapKanan: Boolean,
    val faseLangkah: Float,
    val sisaDiamDetik: Float,
    val sorotAktif: Boolean,
)

data class StatusKucingKantor(
    val x: Float,
    val y: Float,
    val targetX: Float,
    val targetY: Float,
    val sedangBerjalan: Boolean,
    val tidur: Boolean,
    val hadapKanan: Boolean,
    val faseLangkah: Float,
    val sisaDiamDetik: Float,
)

object MesinSimulasiKantor {

    private val titikPusatKoridor = TitikDenah(0.51f, 0.49f)

    private val kursiMejaKerja = listOf(
        TitikDenah(0.135f, 0.23f),
        TitikDenah(0.355f, 0.23f),
        TitikDenah(0.135f, 0.43f),
        TitikDenah(0.355f, 0.43f),
        TitikDenah(0.245f, 0.23f),
    )

    private val kursiMeeting = listOf(
        TitikDenah(0.22f, 0.58f),
        TitikDenah(0.36f, 0.58f),
        TitikDenah(0.10f, 0.73f),
        TitikDenah(0.47f, 0.73f),
        TitikDenah(0.22f, 0.88f),
        TitikDenah(0.36f, 0.88f),
    )

    private val titikPantry = listOf(
        TitikDenah(0.64f, 0.26f),
        TitikDenah(0.76f, 0.26f),
        TitikDenah(0.88f, 0.26f),
        TitikDenah(0.70f, 0.37f),
        TitikDenah(0.84f, 0.37f),
    )

    private val titikIstirahat = listOf(
        TitikDenah(0.66f, 0.77f),
        TitikDenah(0.85f, 0.76f),
        TitikDenah(0.57f, 0.56f),
        TitikDenah(0.79f, 0.53f),
    )

    private val titikKoridor = listOf(
        TitikDenah(0.51f, 0.49f),
        TitikDenah(0.48f, 0.30f),
        TitikDenah(0.55f, 0.63f),
        TitikDenah(0.58f, 0.49f),
        TitikDenah(0.44f, 0.50f),
    )

    fun buatKucingAwal(): StatusKucingKantor = StatusKucingKantor(
        x = 0.74f,
        y = 0.74f,
        targetX = 0.74f,
        targetY = 0.74f,
        sedangBerjalan = false,
        tidur = true,
        hadapKanan = true,
        faseLangkah = 0f,
        sisaDiamDetik = 5.5f,
    )

    private val titikKucing = listOf(
        TitikDenah(0.74f, 0.74f),
        TitikDenah(0.61f, 0.78f),
        TitikDenah(0.51f, 0.50f),
        TitikDenah(0.66f, 0.30f),
        TitikDenah(0.18f, 0.39f),
        TitikDenah(0.84f, 0.65f),
    )

    fun langkahkanKucing(
        kucing: StatusKucingKantor,
        dtDetik: Float,
        random: Random = Random.Default,
    ): StatusKucingKantor {
        val dt = dtDetik.coerceIn(0.01f, 0.25f)
        val dx = kucing.targetX - kucing.x
        val dy = kucing.targetY - kucing.y
        val jarak = hypot(dx, dy)
        if (jarak > 0.014f) {
            val langkah = (0.14f * dt).coerceAtMost(jarak)
            val xBaru = kucing.x + (dx / jarak) * langkah
            val yBaru = kucing.y + (dy / jarak) * langkah
            val sampai = hypot(kucing.targetX - xBaru, kucing.targetY - yBaru) <= 0.015f
            return kucing.copy(
                x = if (sampai) kucing.targetX else xBaru,
                y = if (sampai) kucing.targetY else yBaru,
                sedangBerjalan = !sampai,
                tidur = sampai && random.nextFloat() < 0.65f,
                hadapKanan = if (kotlin.math.abs(dx) > 0.004f) dx >= 0f else kucing.hadapKanan,
                faseLangkah = if (sampai) 0f else kucing.faseLangkah + dt * 13f,
                sisaDiamDetik = if (sampai) (4.5f + random.nextFloat() * 6.5f) else kucing.sisaDiamDetik,
            )
        }
        val sisa = (kucing.sisaDiamDetik - dt).coerceAtLeast(0f)
        if (sisa <= 0f) {
            val tujuan = titikKucing[random.nextInt(titikKucing.size)]
            return kucing.copy(
                targetX = tujuan.x,
                targetY = tujuan.y,
                sedangBerjalan = true,
                tidur = false,
                hadapKanan = tujuan.x >= kucing.x,
                faseLangkah = 0f,
                sisaDiamDetik = 5f,
            )
        }
        return kucing.copy(sedangBerjalan = false, faseLangkah = 0f, sisaDiamDetik = sisa)
    }

    fun koordinatUntuk(zona: ZonaKantor, indeks: Int): TitikDenah {
        val daftar = when (zona) {
            ZonaKantor.MEJA_KERJA -> kursiMejaKerja
            ZonaKantor.MEETING -> kursiMeeting
            ZonaKantor.PANTRY -> titikPantry
            ZonaKantor.ISTIRAHAT -> titikIstirahat
            ZonaKantor.JALAN_JALAN -> titikKoridor
        }
        return daftar[indeks.coerceAtLeast(0) % daftar.size]
    }

    fun buatStateAwal(
        daftarPeserta: List<PesertaKantorInfo>,
        zonaPaksa: ZonaKantor? = null,
    ): List<StatusKarakterKantor> {
        return daftarPeserta.mapIndexed { idx, p ->
            // Saat belum ada rapat atau tugas berjalan, seluruh karakter default berada di zona istirahat.
            val zonaAwal = zonaPaksa ?: ZonaKantor.ISTIRAHAT
            val titik = koordinatUntuk(zonaAwal, idx)
            val akt = aktivitasUntukZona(zonaAwal)
            StatusKarakterKantor(
                idAkun = p.idAkun,
                alias = p.alias,
                peran = p.peran,
                x = titik.x,
                y = titik.y,
                targetX = titik.x,
                targetY = titik.y,
                zonaTujuan = zonaAwal,
                aktivitasSekarang = akt,
                aktivitasTiba = akt,
                sedangBerjalan = false,
                hadapKanan = idx % 2 == 0,
                faseLangkah = idx * 1.1f,
                sisaDiamDetik = 3.5f + (idx % 4) * 1.6f,
                sorotAktif = false,
            )
        }
    }

    fun selaraskanPeserta(
        sebelumnya: List<StatusKarakterKantor>,
        daftarPeserta: List<PesertaKantorInfo>,
    ): List<StatusKarakterKantor> {
        val petaLama = sebelumnya.associateBy { it.idAkun }
        return daftarPeserta.mapIndexed { idx, p ->
            val lama = petaLama[p.idAkun]
            if (lama != null) {
                lama.copy(alias = p.alias, peran = p.peran)
            } else {
                val zonaAwal = ZonaKantor.ISTIRAHAT
                val titik = koordinatUntuk(zonaAwal, idx)
                val akt = aktivitasUntukZona(zonaAwal)
                StatusKarakterKantor(
                    idAkun = p.idAkun,
                    alias = p.alias,
                    peran = p.peran,
                    x = titik.x,
                    y = titik.y,
                    targetX = titik.x,
                    targetY = titik.y,
                    zonaTujuan = zonaAwal,
                    aktivitasSekarang = akt,
                    aktivitasTiba = akt,
                    sedangBerjalan = false,
                    hadapKanan = true,
                    faseLangkah = 0f,
                    sisaDiamDetik = 2.0f + idx,
                    sorotAktif = false,
                )
            }
        }
    }

    fun tentukanTargetMisi(
        alias: String,
        idAkun: String,
        misiBerjalan: Boolean,
        modeMisi: ModeKantor?,
        langkahSekarang: String,
        pesertaMisiIds: Set<String>,
        idMandor: String?,
    ): TargetZonaTerdeteksi? {
        if (!misiBerjalan || !pesertaMisiIds.contains(idAkun)) return null

        val langkahLow = langkahSekarang.lowercase()
        val namaCocok = alias.isNotBlank() && langkahLow.contains(alias.lowercase())

        if (modeMisi == ModeKantor.DELEGASI_PARALEL) {
            val faseRapatAtauMandor = langkahLow.contains("koordinasi") ||
                langkahLow.contains("memecah") ||
                langkahLow.contains("menyatukan") ||
                langkahLow.contains("merangkum") ||
                langkahLow.contains("menyiapkan")

            if (faseRapatAtauMandor) {
                val sorot = namaCocok || (idAkun == idMandor && (langkahLow.contains("memecah") || langkahLow.contains("menyatukan")))
                return TargetZonaTerdeteksi(
                    zona = ZonaKantor.MEETING,
                    aktivitas = if (sorot) AktivitasKarakter.BERBICARA else AktivitasKarakter.RAPAT,
                    sedangSorotUtama = sorot,
                )
            }

            if (idAkun != idMandor) {
                val aktifKerja = namaCocok || langkahLow.contains("pekerja")
                return TargetZonaTerdeteksi(
                    zona = ZonaKantor.MEJA_KERJA,
                    aktivitas = AktivitasKarakter.MENGETIK_PC,
                    sedangSorotUtama = aktifKerja,
                )
            }

            return TargetZonaTerdeteksi(
                zona = ZonaKantor.MEETING,
                aktivitas = AktivitasKarakter.RAPAT,
                sedangSorotUtama = namaCocok,
            )
        }

        return TargetZonaTerdeteksi(
            zona = ZonaKantor.MEETING,
            aktivitas = if (namaCocok) AktivitasKarakter.BERBICARA else AktivitasKarakter.RAPAT,
            sedangSorotUtama = namaCocok,
        )
    }

    fun langkahkanSimulasi(
        daftar: List<StatusKarakterKantor>,
        dtDetik: Float,
        misiBerjalan: Boolean,
        modeMisi: ModeKantor?,
        langkahSekarang: String,
        pesertaMisiIds: Set<String>,
        idMandor: String?,
        zonaPaksaBebas: ZonaKantor? = null,
        random: Random = Random.Default,
    ): List<StatusKarakterKantor> {
        val dt = dtDetik.coerceIn(0.01f, 0.25f)
        val kecepatan = 0.22f

        return daftar.mapIndexed { idx, k ->
            val targetMisi = tentukanTargetMisi(
                alias = k.alias,
                idAkun = k.idAkun,
                misiBerjalan = misiBerjalan,
                modeMisi = modeMisi,
                langkahSekarang = langkahSekarang,
                pesertaMisiIds = pesertaMisiIds,
                idMandor = idMandor,
            )

            val (zonaBaru, aktTibaBaru, titikBaru, sorotBaru) = when {
                targetMisi != null -> {
                    val berubahZona = k.zonaTujuan != targetMisi.zona
                    val titikTujuan = if (berubahZona) koordinatUntuk(targetMisi.zona, idx) else TitikDenah(k.targetX, k.targetY)
                    TargetSementara(targetMisi.zona, targetMisi.aktivitas, titikTujuan, targetMisi.sedangSorotUtama)
                }

                zonaPaksaBebas != null -> {
                    val berubahZona = k.zonaTujuan != zonaPaksaBebas
                    val titikTujuan = if (berubahZona) koordinatUntuk(zonaPaksaBebas, idx) else TitikDenah(k.targetX, k.targetY)
                    TargetSementara(zonaPaksaBebas, aktivitasUntukZona(zonaPaksaBebas), titikTujuan, false)
                }

                else -> {
                    // Begitu tidak ada misi/tugas berjalan, karakter yang masih di meja kerja atau ruang rapat otomatis pulang istirahat.
                    if (k.zonaTujuan == ZonaKantor.MEJA_KERJA || k.zonaTujuan == ZonaKantor.MEETING) {
                        val posRehat = koordinatUntuk(ZonaKantor.ISTIRAHAT, idx)
                        TargetSementara(ZonaKantor.ISTIRAHAT, AktivitasKarakter.ISTIRAHAT, posRehat, false)
                    } else {
                        TargetSementara(k.zonaTujuan, k.aktivitasTiba, TitikDenah(k.targetX, k.targetY), false)
                    }
                }
            }

            // Arahkan perpindahan lintas-kuadran melewati koridor tengah supaya karakter tidak menembus meja.
            val pindahZona = zonaBaru != k.zonaTujuan
            val waypointAktif = when {
                pindahZona && butuhKoridor(TitikDenah(k.x, k.y), titikBaru) -> titikPusatKoridor
                else -> k.waypointKoridor
            }

            val sasaran = waypointAktif ?: titikBaru
            val dx = sasaran.x - k.x
            val dy = sasaran.y - k.y
            val jarak = hypot(dx, dy)

            if (jarak > 0.014f) {
                val langkah = (kecepatan * dt).coerceAtMost(jarak)
                val xBaru = k.x + (dx / jarak) * langkah
                val yBaru = k.y + (dy / jarak) * langkah
                val capaiSasaran = hypot(sasaran.x - xBaru, sasaran.y - yBaru) <= 0.016f
                val waypointBerikut = if (waypointAktif != null && capaiSasaran) null else waypointAktif
                val sampaiFinal = waypointBerikut == null && hypot(titikBaru.x - xBaru, titikBaru.y - yBaru) <= 0.016f
                k.copy(
                    x = if (sampaiFinal) titikBaru.x else xBaru,
                    y = if (sampaiFinal) titikBaru.y else yBaru,
                    targetX = titikBaru.x,
                    targetY = titikBaru.y,
                    waypointKoridor = waypointBerikut,
                    zonaTujuan = zonaBaru,
                    aktivitasSekarang = if (sampaiFinal) aktTibaBaru else AktivitasKarakter.BERJALAN,
                    aktivitasTiba = aktTibaBaru,
                    sedangBerjalan = !sampaiFinal,
                    hadapKanan = if (kotlin.math.abs(dx) > 0.004f) dx >= 0f else k.hadapKanan,
                    faseLangkah = if (sampaiFinal) 0f else k.faseLangkah + dt * 11f,
                    sisaDiamDetik = if (sampaiFinal) (4.5f + random.nextFloat() * 5.0f) else k.sisaDiamDetik,
                    sorotAktif = sorotBaru,
                )
            } else if (waypointAktif != null) {
                k.copy(
                    x = waypointAktif.x,
                    y = waypointAktif.y,
                    targetX = titikBaru.x,
                    targetY = titikBaru.y,
                    waypointKoridor = null,
                    zonaTujuan = zonaBaru,
                    aktivitasSekarang = AktivitasKarakter.BERJALAN,
                    aktivitasTiba = aktTibaBaru,
                    sedangBerjalan = true,
                    sorotAktif = sorotBaru,
                )
            } else {
                val sisa = (k.sisaDiamDetik - dt).coerceAtLeast(0f)
                if (targetMisi == null && zonaPaksaBebas == null && sisa <= 0f) {
                    // Saat idle tidak ada misi: mayoritas tetap istirahat di sofa, sesekali ambil minum di pantry atau jalan sebentar.
                    val zonaAcak = when {
                        k.zonaTujuan != ZonaKantor.ISTIRAHAT -> ZonaKantor.ISTIRAHAT
                        random.nextFloat() < 0.30f -> ZonaKantor.PANTRY
                        random.nextFloat() < 0.18f -> ZonaKantor.JALAN_JALAN
                        else -> ZonaKantor.ISTIRAHAT
                    }
                    val posAcak = koordinatUntuk(zonaAcak, idx + random.nextInt(5))
                    val aktAcak = aktivitasUntukZona(zonaAcak)
                    val waypointAcak = if (butuhKoridor(TitikDenah(k.x, k.y), posAcak)) titikPusatKoridor else null
                    k.copy(
                        x = titikBaru.x,
                        y = titikBaru.y,
                        targetX = posAcak.x,
                        targetY = posAcak.y,
                        waypointKoridor = waypointAcak,
                        zonaTujuan = zonaAcak,
                        aktivitasSekarang = AktivitasKarakter.BERJALAN,
                        aktivitasTiba = aktAcak,
                        sedangBerjalan = true,
                        hadapKanan = (waypointAcak?.x ?: posAcak.x) >= k.x,
                        faseLangkah = 0f,
                        sisaDiamDetik = 4.5f + random.nextFloat() * 5.0f,
                        sorotAktif = false,
                    )
                } else {
                    k.copy(
                        x = titikBaru.x,
                        y = titikBaru.y,
                        targetX = titikBaru.x,
                        targetY = titikBaru.y,
                        waypointKoridor = null,
                        zonaTujuan = zonaBaru,
                        aktivitasSekarang = aktTibaBaru,
                        aktivitasTiba = aktTibaBaru,
                        sedangBerjalan = false,
                        faseLangkah = 0f,
                        sisaDiamDetik = if (sisa <= 0f) 5f else sisa,
                        sorotAktif = sorotBaru,
                    )
                }
            }
        }
    }

    private fun butuhKoridor(asal: TitikDenah, tujuan: TitikDenah): Boolean {
        val lintasHorizontal = (asal.x < 0.46f && tujuan.x > 0.56f) || (asal.x > 0.56f && tujuan.x < 0.46f)
        val lintasVertikal = (asal.y < 0.46f && tujuan.y > 0.54f) || (asal.y > 0.54f && tujuan.y < 0.46f)
        return lintasHorizontal || lintasVertikal
    }

    fun aktivitasUntukZona(zona: ZonaKantor): AktivitasKarakter = when (zona) {
        ZonaKantor.MEJA_KERJA -> AktivitasKarakter.MENGETIK_PC
        ZonaKantor.MEETING -> AktivitasKarakter.RAPAT
        ZonaKantor.PANTRY -> AktivitasKarakter.MINUM_PANTRY
        ZonaKantor.ISTIRAHAT -> AktivitasKarakter.ISTIRAHAT
        ZonaKantor.JALAN_JALAN -> AktivitasKarakter.BERJALAN
    }

    private data class TargetSementara(
        val zona: ZonaKantor,
        val aktivitas: AktivitasKarakter,
        val titik: TitikDenah,
        val sorot: Boolean,
    )
}
