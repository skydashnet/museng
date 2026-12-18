package id.skydash.musevault.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import id.skydash.musevault.core.Hasil
import id.skydash.musevault.core.KategoriSkill
import id.skydash.musevault.core.ModeKantor
import id.skydash.musevault.core.PeranKantor
import id.skydash.musevault.di.WadahAplikasi
import id.skydash.musevault.domain.model.AkunMuse
import id.skydash.musevault.domain.model.InfoResourceMuse
import id.skydash.musevault.domain.model.MisiKantor
import id.skydash.musevault.domain.model.SkillKantor
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class KantorUiState(
    val daftarAkun: List<AkunMuse> = emptyList(),
    val petaResource: Map<String, InfoResourceMuse> = emptyMap(),
    val daftarSkill: List<SkillKantor> = emptyList(),
    val brief: String = "",
    val mode: ModeKantor = ModeKantor.DISKUSI_BERGILIR,
    val jumlahRonde: Int = 2,
    val maksKonkuren: Int = 2,
    val idMandor: String? = null,
    val idPesertaTerpilih: Set<String> = emptySet(),
    val petaPeranOverride: Map<String, PeranKantor> = emptyMap(),
    val balasanRapat: String = "",
    val balasanHanyaMandor: Boolean = false,
    val misiAktif: MisiKantor? = null,
    val riwayatMisi: List<MisiKantor> = emptyList(),
)

private data class InputDraftKantor(
    val brief: String = "",
    val mode: ModeKantor = ModeKantor.DISKUSI_BERGILIR,
    val jumlahRonde: Int = 2,
    val maksKonkuren: Int = 2,
    val idMandor: String? = null,
    val idPesertaTerpilih: Set<String>? = null,
    val petaPeranOverride: Map<String, PeranKantor> = emptyMap(),
    val balasanRapat: String = "",
    val balasanHanyaMandor: Boolean = false,
)

class KantorViewModel(
    private val wadah: WadahAplikasi,
) : ViewModel() {

    private val draft = MutableStateFlow(InputDraftKantor())
    private val _efek = MutableSharedFlow<String>()
    val efek: SharedFlow<String> = _efek.asSharedFlow()

    val uiState: StateFlow<KantorUiState> = combine(
        combine(
            wadah.amatiDaftarAkun(),
            wadah.penyimpanResourceMuse.amatiSemuaResource(),
            wadah.penyimpanSkillKantor.amatiDaftarSkill(),
        ) { akun, res, skills -> Triple(akun, res, skills) },
        draft,
        wadah.pengelolaKantor.misiAktif,
        wadah.pengelolaKantor.amatiSemuaMisi(),
    ) { (daftarAkun, petaResource, daftarSkill), d, misiAktif, riwayat ->
        val mandorDefault = d.idMandor?.takeIf { id -> daftarAkun.any { it.id == id } }
            ?: daftarAkun.firstOrNull { it.peranKantor == PeranKantor.MANDOR }?.id
            ?: daftarAkun.firstOrNull()?.id

        val pesertaDefault = if (d.idPesertaTerpilih != null) {
            d.idPesertaTerpilih.filter { id -> daftarAkun.any { it.id == id } }.toSet()
        } else {
            daftarAkun
                .filter { petaResource[it.id]?.statusAuth != "invalid" }
                .take(4)
                .map { it.id }
                .toSet()
                .ifEmpty { daftarAkun.take(4).map { it.id }.toSet() }
        }

        KantorUiState(
            daftarAkun = daftarAkun,
            petaResource = petaResource,
            daftarSkill = daftarSkill,
            brief = d.brief,
            mode = d.mode,
            jumlahRonde = d.jumlahRonde,
            maksKonkuren = d.maksKonkuren,
            idMandor = mandorDefault,
            idPesertaTerpilih = pesertaDefault,
            petaPeranOverride = d.petaPeranOverride,
            balasanRapat = d.balasanRapat,
            balasanHanyaMandor = d.balasanHanyaMandor,
            misiAktif = misiAktif,
            riwayatMisi = riwayat,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = KantorUiState(),
    )

    init {
        viewModelScope.launch {
            wadah.pengelolaKantor.muatRiwayat()
        }
    }

    fun ubahBrief(teks: String) {
        draft.update { it.copy(brief = teks) }
    }

    fun pilihTemplate(teks: String) {
        draft.update { it.copy(brief = teks) }
    }

    fun pilihMode(mode: ModeKantor) {
        draft.update { it.copy(mode = mode) }
    }

    fun ubahJumlahRonde(ronde: Int) {
        val nilai = if (ronde <= 0) 0 else ronde.coerceIn(1, 3)
        draft.update { it.copy(jumlahRonde = nilai) }
    }

    fun ubahMaksKonkuren(maks: Int) {
        draft.update { it.copy(maksKonkuren = maks.coerceIn(1, 2)) }
    }

    fun pilihMandor(idAkun: String) {
        draft.update { lama ->
            val pesertaSekarang = lama.idPesertaTerpilih ?: uiState.value.idPesertaTerpilih
            lama.copy(
                idMandor = idAkun,
                idPesertaTerpilih = pesertaSekarang + idAkun,
            )
        }
    }

    fun togglePeserta(idAkun: String) {
        draft.update { lama ->
            val setSekarang = (lama.idPesertaTerpilih ?: uiState.value.idPesertaTerpilih).toMutableSet()
            if (setSekarang.contains(idAkun)) {
                if (setSekarang.size > 1) {
                    setSekarang.remove(idAkun)
                }
            } else {
                setSekarang.add(idAkun)
            }
            val mandorBaru = if (lama.idMandor != null && setSekarang.contains(lama.idMandor)) {
                lama.idMandor
            } else {
                setSekarang.firstOrNull()
            }
            lama.copy(
                idMandor = mandorBaru,
                idPesertaTerpilih = setSekarang,
            )
        }
    }

    fun putarPeranAkun(akun: AkunMuse) {
        val urutan = PeranKantor.entries
        val saatIni = draft.value.petaPeranOverride[akun.id] ?: akun.peranKantor
        val berikut = urutan[(urutan.indexOf(saatIni) + 1) % urutan.size]
        draft.update { lama ->
            val peta = lama.petaPeranOverride.toMutableMap()
            peta.remove(akun.id)
            lama.copy(petaPeranOverride = peta)
        }
        viewModelScope.launch {
            when (val hasil = wadah.simpanAkun(akun.copy(peranKantor = berikut))) {
                is Hasil.Sukses -> _efek.emit("Peran ${akun.alias} disimpan permanen: ${berikut.label}.")
                is Hasil.Gagal -> _efek.emit(hasil.kesalahan.pesan)
            }
        }
    }

    fun mulaiMisi() {
        val s = uiState.value
        val mandor = s.idMandor ?: s.idPesertaTerpilih.firstOrNull()
        if (mandor == null) {
            viewModelScope.launch { _efek.emit("Tambahkan akun Muse terlebih dahulu.") }
            return
        }
        val pesertaUrut = s.daftarAkun
            .map { it.id }
            .filter { it in s.idPesertaTerpilih || it == mandor }

        viewModelScope.launch {
            when (
                val hasil = wadah.pengelolaKantor.mulaiMisi(
                    brief = s.brief,
                    mode = s.mode,
                    jumlahRonde = s.jumlahRonde,
                    maksKonkuren = s.maksKonkuren,
                    idMandor = mandor,
                    daftarIdPeserta = pesertaUrut,
                    petaPeranOverride = s.petaPeranOverride,
                )
            ) {
                is Hasil.Sukses -> _efek.emit("Tim Kantor mulai bekerja.")
                is Hasil.Gagal -> _efek.emit(hasil.kesalahan.pesan)
            }
        }
    }

    fun hentikanMisi() {
        wadah.pengelolaKantor.hentikanMisiAktif()
        viewModelScope.launch { _efek.emit("Sesi Kantor dihentikan.") }
    }

    fun ubahBalasanRapat(teks: String) {
        draft.update { it.copy(balasanRapat = teks) }
    }

    fun aturBalasanHanyaMandor(hanyaMandor: Boolean) {
        draft.update { it.copy(balasanHanyaMandor = hanyaMandor) }
    }

    fun kirimBalasanRapat() {
        val s = uiState.value
        val teks = s.balasanRapat
        viewModelScope.launch {
            when (
                val hasil = wadah.pengelolaKantor.kirimBalasanRapat(
                    teks = teks,
                    hanyaMandor = s.balasanHanyaMandor,
                    petaPeranOverride = s.petaPeranOverride,
                )
            ) {
                is Hasil.Sukses -> {
                    draft.update { it.copy(balasanRapat = "") }
                    _efek.emit(
                        if (hasil.data) {
                            "Pesan disisipkan ke rapat yang sedang berjalan."
                        } else {
                            "Tim melanjutkan obrolan rapat."
                        },
                    )
                }
                is Hasil.Gagal -> _efek.emit(hasil.kesalahan.pesan)
            }
        }
    }

    fun pilihMisiRiwayat(misi: MisiKantor) {
        wadah.pengelolaKantor.pilihMisiUntukDitampilkan(misi)
    }

    fun hapusMisiRiwayat(idMisi: String) {
        viewModelScope.launch {
            wadah.pengelolaKantor.hapusMisi(idMisi)
        }
    }

    fun toggleSkill(skill: SkillKantor) {
        viewModelScope.launch {
            when (val hasil = wadah.penyimpanSkillKantor.aturStatusAktif(skill.id, !skill.aktif)) {
                is Hasil.Gagal -> _efek.emit(hasil.kesalahan.pesan)
                is Hasil.Sukses -> Unit
            }
        }
    }

    fun simpanSkill(
        id: String?,
        nama: String,
        kategori: KategoriSkill,
        ringkasan: String,
        instruksi: String,
        targetPeran: PeranKantor?,
        aktif: Boolean = true,
        saatBerhasil: () -> Unit = {},
    ) {
        viewModelScope.launch {
            when (
                val hasil = wadah.penyimpanSkillKantor.simpanSkill(
                    id = id,
                    nama = nama,
                    kategori = kategori,
                    ringkasan = ringkasan,
                    instruksi = instruksi,
                    targetPeran = targetPeran,
                    aktif = aktif,
                )
            ) {
                is Hasil.Sukses -> {
                    _efek.emit("Skill \"${hasil.data.nama}\" tersimpan.")
                    saatBerhasil()
                }
                is Hasil.Gagal -> _efek.emit(hasil.kesalahan.pesan)
            }
        }
    }

    fun hapusSkill(idSkill: String) {
        viewModelScope.launch {
            when (val hasil = wadah.penyimpanSkillKantor.hapusSkill(idSkill)) {
                is Hasil.Sukses -> _efek.emit("Skill dihapus dari perpustakaan.")
                is Hasil.Gagal -> _efek.emit(hasil.kesalahan.pesan)
            }
        }
    }

    fun pulihkanSkillBawaan() {
        viewModelScope.launch {
            wadah.penyimpanSkillKantor.pulihkanBawaan()
            _efek.emit("Skill bawaan dipulihkan.")
        }
    }

    class Factory(private val wadah: WadahAplikasi) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = KantorViewModel(wadah) as T
    }
}
