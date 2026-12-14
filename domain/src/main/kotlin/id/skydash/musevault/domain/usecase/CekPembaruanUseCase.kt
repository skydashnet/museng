package id.skydash.musevault.domain.usecase

import id.skydash.musevault.core.Hasil
import id.skydash.musevault.domain.model.InfoPembaruan
import id.skydash.musevault.domain.model.StatusUnduhanApk
import id.skydash.musevault.domain.repository.PengelolaPembaruan
import kotlinx.coroutines.flow.Flow

class CekPembaruanUseCase(
    private val pengelolaPembaruan: PengelolaPembaruan,
) {
    suspend fun periksa(versiSaatIni: String): Hasil<InfoPembaruan> =
        pengelolaPembaruan.cekRilisTerbaru(versiSaatIni)

    fun unduh(urlUnduhan: String, namaFile: String): Flow<StatusUnduhanApk> =
        pengelolaPembaruan.unduhApk(urlUnduhan, namaFile)
}
