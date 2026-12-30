package id.skydash.musevault.domain.usecase

import id.skydash.musevault.core.Hasil
import id.skydash.musevault.domain.model.AkunMuse
import id.skydash.musevault.domain.model.JenisProxy
import id.skydash.musevault.domain.model.KonfigurasiProxy
import id.skydash.musevault.domain.model.ModeTema
import id.skydash.musevault.domain.model.PengaturanAplikasi
import id.skydash.musevault.domain.repository.GudangAkun
import id.skydash.musevault.domain.repository.PengelolaCadangan
import id.skydash.musevault.domain.repository.PengelolaPengaturan
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private class GudangAkunPalsu : GudangAkun {
    private val alur = MutableStateFlow<List<AkunMuse>>(emptyList())

    override fun amatiDaftarAkun(): Flow<List<AkunMuse>> = alur
    override suspend fun ambilSemuaAkun(): Hasil<List<AkunMuse>> = Hasil.Sukses(alur.value)
    override suspend fun ambilAkun(idAkun: String): Hasil<AkunMuse> =
        Hasil.Sukses(alur.value.first { it.id == idAkun })

    override suspend fun simpanAkun(akun: AkunMuse): Hasil<AkunMuse> {
        val hasil = akun.copy(id = akun.id.ifBlank { "id-1" })
        alur.value = alur.value + hasil
        return Hasil.Sukses(hasil)
    }

    override suspend fun hapusAkun(idAkun: String): Hasil<Unit> = Hasil.Sukses(Unit)
    override suspend fun tandaiTerakhirDibuka(idAkun: String, waktuMillis: Long): Hasil<Unit> = Hasil.Sukses(Unit)
    override suspend fun urutkanUlangAkun(urutanId: List<String>): Hasil<Unit> = Hasil.Sukses(Unit)
    override suspend fun gantiSemuaAkun(daftarBaru: List<AkunMuse>, gabungDenganYangAda: Boolean): Hasil<Int> =
        Hasil.Sukses(daftarBaru.size)
}

private class PengelolaPengaturanPalsu : PengelolaPengaturan {
    private val state = MutableStateFlow(PengaturanAplikasi())
    override fun amatiPengaturan(): Flow<PengaturanAplikasi> = state
    override suspend fun ubahModeTema(modeTema: ModeTema): Hasil<Unit> = Hasil.Sukses(Unit)
    override suspend fun ubahNamaPemberiMisi(nama: String): Hasil<Unit> = Hasil.Sukses(Unit)
    override suspend fun simpanPengaturanLanjutan(
        autoHandoffKuota: Boolean,
        webdav: id.skydash.musevault.domain.model.KonfigurasiWebDav,
        glimmerLokal: id.skydash.musevault.domain.model.KonfigurasiGlimmerLokal,
        urlRelayLinux: String,
    ): Hasil<Unit> = Hasil.Sukses(Unit)
    override suspend fun aturPinBaru(pin: String): Hasil<Unit> = Hasil.Sukses(Unit)
    override suspend fun verifikasiPin(pin: String): Hasil<Boolean> = Hasil.Sukses(true)
    override suspend fun hapusPin(): Hasil<Unit> = Hasil.Sukses(Unit)
}

private class PengelolaCadanganPalsu : PengelolaCadangan {
    override suspend fun eksporTerenkripsi(kataSandi: String): Hasil<ByteArray> =
        Hasil.Sukses(byteArrayOf(1, 2, 3))

    override suspend fun imporTerenkripsi(
        dataTerenkripsi: ByteArray,
        kataSandi: String,
        gabungDenganYangAda: Boolean,
    ): Hasil<Int> = Hasil.Sukses(2)
}

class SimpanDanKeamananUseCaseTest {

    @Test
    fun simpanAkun_menolakAliasKosongDanPortInvalid() = runTest {
        val useCase = SimpanAkunUseCase(GudangAkunPalsu())

        val gagalAlias = useCase(AkunMuse(id = "", alias = "   "))
        assertTrue(gagalAlias is Hasil.Gagal)

        val gagalPort = useCase(
            AkunMuse(
                id = "",
                alias = "Riset 1",
                proxy = KonfigurasiProxy(jenis = JenisProxy.HTTP, host = "127.0.0.1", port = 70000),
            ),
        )
        assertTrue(gagalPort is Hasil.Gagal)
    }

    @Test
    fun simpanAkun_menormalisasiDataSaatValid() = runTest {
        val useCase = SimpanAkunUseCase(GudangAkunPalsu())
        val hasil = useCase(
            AkunMuse(
                id = "",
                alias = "  Akun Utama  ",
                urlAwal = "muse.ai/workspace",
                proxy = KonfigurasiProxy(jenis = JenisProxy.SOCKS5, host = " 127.0.0.1 ", port = 10808),
            ),
        )
        assertTrue(hasil is Hasil.Sukses)
        val tersimpan = (hasil as Hasil.Sukses).data
        assertEquals("Akun Utama", tersimpan.alias)
        assertEquals("https://muse.ai/workspace", tersimpan.urlAwal)
        assertEquals("127.0.0.1", tersimpan.proxy.host)
    }

    @Test
    fun kelolaPin_hanyaMenerima4Sampai6DigitAngka() = runTest {
        val useCase = KelolaPengaturanUseCase(PengelolaPengaturanPalsu())
        assertTrue(useCase.aturPin("12").let { it is Hasil.Gagal })
        assertTrue(useCase.aturPin("12ab").let { it is Hasil.Gagal })
        assertTrue(useCase.aturPin("123456").let { it is Hasil.Sukses })
    }

    @Test
    fun ubahNamaPemberiMisi_memvalidasiKosong() = runTest {
        val useCase = KelolaPengaturanUseCase(PengelolaPengaturanPalsu())
        assertTrue(useCase.ubahNamaPemberiMisi("   ") is Hasil.Gagal)
        assertTrue(useCase.ubahNamaPemberiMisi("  Boss Andika  ") is Hasil.Sukses)
    }

    @Test
    fun kelolaCadangan_memvalidasiKataSandiDanPayload() = runTest {
        val useCase = KelolaCadanganUseCase(PengelolaCadanganPalsu())
        assertTrue(useCase.ekspor("123") is Hasil.Gagal)
        assertTrue(useCase.ekspor("sandi123") is Hasil.Sukses)
        assertTrue(useCase.impor(byteArrayOf(), "sandi123", true) is Hasil.Gagal)
    }
}
