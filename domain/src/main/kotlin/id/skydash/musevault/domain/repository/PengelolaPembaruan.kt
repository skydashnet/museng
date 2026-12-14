package id.skydash.musevault.domain.repository

import id.skydash.musevault.core.Hasil
import id.skydash.musevault.domain.model.InfoPembaruan
import id.skydash.musevault.domain.model.StatusUnduhanApk
import kotlinx.coroutines.flow.Flow

interface PengelolaPembaruan {
    suspend fun cekRilisTerbaru(versiSaatIni: String): Hasil<InfoPembaruan>
    fun unduhApk(urlUnduhan: String, namaFile: String): Flow<StatusUnduhanApk>
}
