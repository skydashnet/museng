package id.skydash.musevault.sesi

import android.content.Context
import android.content.Intent
import id.skydash.musevault.core.Hasil
import id.skydash.musevault.domain.repository.GudangAkun
import id.skydash.musevault.domain.usecase.KelolaSesiUseCase

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class PeluncurSesiAndroid(
    private val context: Context,
    private val kelolaSesi: KelolaSesiUseCase,
    private val gudangAkun: GudangAkun,
) {
    private val mutexPeluncur = Mutex()

    suspend fun bukaAkunDiSlotTerisolasi(idAkun: String): Hasil<Int> = mutexPeluncur.withLock {
        val pakaiProxy = (gudangAkun.ambilAkun(idAkun) as? Hasil.Sukses)?.data?.proxy?.aktif ?: false
        val hasilSlot = kelolaSesi.bukaSesi(idAkun, System.currentTimeMillis())
        if (hasilSlot is Hasil.Sukses) {
            bukaLangsungDiSlot(idAkun, hasilSlot.data, pakaiProxy)
        }
        hasilSlot
    }

    fun bukaLangsungDiSlot(idAkun: String, indeksSlot: Int, pakaiProxy: Boolean) {
        val kelasAktivitas = ambilKelasAktivitasSlot(indeksSlot)
        val intent = Intent(context, kelasAktivitas).apply {
            putExtra(AktivitasPerambanMuse.KUNCI_ID_AKUN, idAkun)
            putExtra(AktivitasPerambanMuse.KUNCI_INDEKS_SLOT, indeksSlot)
            putExtra(AktivitasPerambanMuse.KUNCI_PAKAI_PROXY, pakaiProxy)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        }
        context.startActivity(intent)
    }

    private fun ambilKelasAktivitasSlot(indeksSlot: Int): Class<out AktivitasPerambanMuse> = when (indeksSlot) {
        0 -> SesiMuseSlot0Activity::class.java
        1 -> SesiMuseSlot1Activity::class.java
        2 -> SesiMuseSlot2Activity::class.java
        3 -> SesiMuseSlot3Activity::class.java
        4 -> SesiMuseSlot4Activity::class.java
        5 -> SesiMuseSlot5Activity::class.java
        6 -> SesiMuseSlot6Activity::class.java
        7 -> SesiMuseSlot7Activity::class.java
        8 -> SesiMuseSlot8Activity::class.java
        else -> SesiMuseSlot9Activity::class.java
    }
}
