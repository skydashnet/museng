package id.skydash.musevault.core

enum class PeranKantor(
    val label: String,
    val labelJepang: String,
    val arahanBawaan: String,
) {
    MANDOR(
        label = "Mandor / Orchestrator",
        labelJepang = "棟梁",
        arahanBawaan = "Pecah tujuan besar menjadi langkah konkret, bagikan tugas sesuai keahlian tim, dan rangkum keputusan akhir.",
    ),
    RISET(
        label = "Riset & Ide",
        labelJepang = "調査",
        arahanBawaan = "Kumpulkan fakta, sudut pandang kuat, referensi, serta ide segar yang langsung bisa dieksekusi.",
    ),
    EKSEKUTOR(
        label = "Eksekutor / Kreator",
        labelJepang = "実行",
        arahanBawaan = "Ubah rencana menjadi hasil nyata, draf siap pakai, skrip, kode, atau eksekusi tugas di VM.",
    ),
    REVIEWER(
        label = "Reviewer / QA",
        labelJepang = "監査",
        arahanBawaan = "Audit kesalahan logika, celah risiko, konsistensi data, dan berikan koreksi paling tajam.",
    ),
    UMUM(
        label = "Anggota Tim",
        labelJepang = "社員",
        arahanBawaan = "Berikan kontribusi praktis, tanggapan jujur, dan solusi yang melengkapi rekan satu tim.",
    ),
}

enum class ModeKantor(val label: String, val labelSingkat: String) {
    DISKUSI_BERGILIR("Rapat & Diskusi Bergilir", "RAPAT"),
    DELEGASI_PARALEL("Delegasi Tugas Paralel", "DELEGASI"),
}

enum class KategoriSkill(val label: String, val labelJepang: String) {
    EKSEKUSI("Eksekusi", "実行"),
    RISET("Riset", "調査"),
    KONTEN("Konten", "創作"),
    AUDIT("Audit & QA", "監査"),
    UMUM("Umum", "基本"),
}

data class SkillKantorRingkas(
    val id: String,
    val nama: String,
    val kategori: KategoriSkill = KategoriSkill.UMUM,
    val aturanWajib: String,
    val targetPeran: PeranKantor? = null,
)

data class PesertaKantorInfo(
    val idAkun: String,
    val alias: String,
    val peran: PeranKantor = PeranKantor.UMUM,
    val keahlian: String = "",
)

data class TranskripRingkas(
    val pengirimAlias: String,
    val peranLabel: String,
    val ronde: Int,
    val isi: String,
)

data class TugasDelegasiTerurai(
    val idAkun: String,
    val alias: String,
    val instruksi: String,
)

object PenguraiKantor {
    private val POLA_BLOK_TUGAS = Regex(
        """\[TUGAS\s*:\s*@?([^\]]+)\](.*?)\[/TUGAS\]""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )

    private val POLA_BARIS_MENTION = Regex(
        """^\s*(?:[-*]|\d+[.)])?\s*(?:\*\*|__)?@([A-Za-z0-9_ .-]{1,40}?)(?:\*\*|__)?\s*[:\-]\s*(.+)$""",
        RegexOption.MULTILINE,
    )

    fun pilihSkillBerlaku(
        daftarSkill: List<SkillKantorRingkas>,
        peranSekarang: PeranKantor?,
    ): List<SkillKantorRingkas> {
        if (daftarSkill.isEmpty()) return emptyList()
        val cocokPeran = daftarSkill.filter { skill ->
            skill.targetPeran == null || peranSekarang == null || skill.targetPeran == peranSekarang
        }
        return cocokPeran.ifEmpty { daftarSkill }
    }

    private fun StringBuilder.sisipkanBlokSkillWajib(
        daftarSkill: List<SkillKantorRingkas>,
        peranSekarang: PeranKantor?,
    ) {
        val berlaku = pilihSkillBerlaku(daftarSkill, peranSekarang)
        if (berlaku.isEmpty()) return
        appendLine()
        appendLine("[ATURAN WAJIB SKILL]")
        appendLine("Sebelum memberi jawaban, kamu WAJIB mengikuti seluruh aturan Skill berikut:")
        berlaku.forEachIndexed { idx, skill ->
            val targetLabel = skill.targetPeran?.label ?: "Semua Peran"
            appendLine("${idx + 1}. ${skill.nama} (${skill.kategori.label} | $targetLabel): ${skill.aturanWajib.trim()}")
        }
        appendLine("Jangan melanggar atau mengabaikan aturan Skill di atas.")
    }

    fun bangunPromptPerencanaanMandor(
        briefBoss: String,
        daftarPekerja: List<PesertaKantorInfo>,
        daftarSkill: List<SkillKantorRingkas> = emptyList(),
    ): String = buildString {
        appendLine("[KANTOR MUSE - INSTRUKSI MANDOR]")
        appendLine("Kamu bertindak sebagai Mandor / Orchestrator tim.")
        appendLine()
        appendLine("Brief dari Boss:")
        appendLine(briefBoss.trim())
        appendLine()
        appendLine("Anggota tim yang tersedia:")
        daftarPekerja.forEach { p ->
            val keahlianTeks = p.keahlian.trim().ifBlank { p.peran.arahanBawaan }
            appendLine("- @${p.alias} (${p.peran.label}): $keahlianTeks")
        }
        sisipkanBlokSkillWajib(daftarSkill, PeranKantor.MANDOR)
        appendLine()
        appendLine("Tugasmu sekarang:")
        appendLine("1. Tulis rencana singkat 2 sampai 4 kalimat.")
        appendLine("2. Berikan 1 sub-tugas spesifik untuk setiap anggota dengan format WAJIB persis seperti ini:")
        daftarPekerja.forEach { p ->
            appendLine("[TUGAS:@${p.alias}] instruksi kerja jelas untuk ${p.alias} [/TUGAS]")
        }
        appendLine()
        append("Gunakan bahasa Indonesia yang padat dan langsung bisa dikerjakan. Jangan menanyakan konfirmasi lagi.")
    }

    fun bangunPromptPekerja(
        briefUtama: String,
        instruksiKhusus: String,
        pekerja: PesertaKantorInfo,
        rekanTim: List<PesertaKantorInfo>,
        daftarSkill: List<SkillKantorRingkas> = emptyList(),
    ): String = buildString {
        appendLine("[KANTOR MUSE - TUGAS ANGGOTA TIM]")
        appendLine("Identitasmu di tim: ${pekerja.alias} dengan peran ${pekerja.peran.label}.")
        appendLine("Fokus peran: ${pekerja.keahlian.trim().ifBlank { pekerja.peran.arahanBawaan }}")
        if (rekanTim.isNotEmpty()) {
            appendLine("Rekan satu proyek: ${rekanTim.joinToString(", ") { "${it.alias} (${it.peran.label})" }}")
        }
        sisipkanBlokSkillWajib(daftarSkill, pekerja.peran)
        appendLine()
        appendLine("Tujuan utama proyek:")
        appendLine(briefUtama.trim())
        appendLine()
        appendLine("Tugas spesifik untukmu sekarang:")
        appendLine(instruksiKhusus.trim())
        appendLine()
        append("Jawab langsung dengan hasil kerja konkret dalam bahasa Indonesia, rapi, tanpa basa-basi pembuka.")
    }

    fun bangunPromptSintesisMandor(
        briefUtama: String,
        hasilPekerja: List<TranskripRingkas>,
        daftarSkill: List<SkillKantorRingkas> = emptyList(),
    ): String = buildString {
        appendLine("[KANTOR MUSE - SINTESIS HASIL TIM]")
        appendLine("Kamu adalah Mandor yang harus menggabungkan laporan seluruh anggota tim menjadi keputusan dan deliverable akhir untuk Boss.")
        sisipkanBlokSkillWajib(daftarSkill, PeranKantor.MANDOR)
        appendLine()
        appendLine("Brief awal Boss:")
        appendLine(briefUtama.trim())
        appendLine()
        appendLine("Laporan hasil masing-masing anggota:")
        hasilPekerja.forEach { item ->
            appendLine("### ${item.pengirimAlias} (${item.peranLabel})")
            appendLine(item.isi.trim().take(2400))
            appendLine()
        }
        append("Susun output final yang utuh, selesaikan konflik atau celah jika ada, dan tampilkan hasil siap pakai untuk Boss dalam bahasa Indonesia.")
    }

    fun bangunPromptDiskusiPeserta(
        briefUtama: String,
        transkripSebelumnya: List<TranskripRingkas>,
        pesertaSekarang: PesertaKantorInfo,
        ronde: Int,
        totalRonde: Int,
        daftarSkill: List<SkillKantorRingkas> = emptyList(),
        rekanTim: List<PesertaKantorInfo> = emptyList(),
    ): String = buildString {
        val labelRonde = if (totalRonde <= 0) "RONDE $ronde (BERKELANJUTAN)" else "RONDE $ronde/$totalRonde"
        appendLine("[KANTOR MUSE - RAPAT TIM $labelRonde]")
        appendLine("Kamu berperan sebagai ${pesertaSekarang.alias} (${pesertaSekarang.peran.label}).")
        appendLine("Tanggung jawab peranmu: ${pesertaSekarang.keahlian.trim().ifBlank { pesertaSekarang.peran.arahanBawaan }}")
        val rekanLain = rekanTim.filter { it.idAkun != pesertaSekarang.idAkun }
        if (rekanLain.isNotEmpty()) {
            appendLine("Rekan di ruangan ini: ${rekanLain.joinToString(", ") { "@${it.alias} (${it.peran.label})" }}")
        }
        sisipkanBlokSkillWajib(daftarSkill, pesertaSekarang.peran)
        appendLine()
        appendLine("Topik rapat dari Boss:")
        appendLine(briefUtama.trim())
        appendLine()
        if (transkripSebelumnya.isEmpty()) {
            appendLine("Belum ada tanggapan sebelumnya. Kamu adalah pembicara pertama.")
        } else {
            appendLine("Catatan diskusi rekan sebelumnya:")
            transkripSebelumnya.takeLast(8).forEach { pesan ->
                appendLine("- ${pesan.pengirimAlias} (${pesan.peranLabel}, R${pesan.ronde}): ${pesan.isi.trim().take(1200)}")
            }
        }
        appendLine()
        append("Tanggapi atau kritik langsung pendapat rekan dengan menyebut @Nama mereka sesuai peranmu (atau mulai usulan konkret jika pertama), dalam 1 sampai 3 paragraf padat berbahasa Indonesia.")
    }

    fun bangunPromptObrolanAntarPeran(
        briefUtama: String,
        laporanDanObrolan: List<TranskripRingkas>,
        pembicara: PesertaKantorInfo,
        rekanTim: List<PesertaKantorInfo>,
        daftarSkill: List<SkillKantorRingkas> = emptyList(),
    ): String = buildString {
        appendLine("[KANTOR MUSE - KOORDINASI LINTAS-PERAN OTOMATIS]")
        appendLine("Kamu adalah ${pembicara.alias} dengan peran ${pembicara.peran.label}.")
        appendLine("Fokus peranmu: ${pembicara.keahlian.trim().ifBlank { pembicara.peran.arahanBawaan }}")
        val rekanLain = rekanTim.filter { it.idAkun != pembicara.idAkun }
        if (rekanLain.isNotEmpty()) {
            appendLine("Rekan tim yang bekerja bersamamu: ${rekanLain.joinToString(", ") { "@${it.alias} (${it.peran.label})" }}")
        }
        sisipkanBlokSkillWajib(daftarSkill, pembicara.peran)
        appendLine()
        appendLine("Tujuan pekerjaan dari Boss:")
        appendLine(briefUtama.trim())
        appendLine()
        appendLine("Hasil kerja dan obrolan rekan sejauh ini:")
        laporanDanObrolan.takeLast(10).forEach { item ->
            appendLine("- ${item.pengirimAlias} (${item.peranLabel}): ${item.isi.trim().take(1200)}")
        }
        appendLine()
        append("Sekarang mengobrollah langsung dengan rekanmu sesuai peranmu: sebut @Alias rekan terkait, tunjukkan celah, koreksi, atau kecocokan hasil antartugas dalam 1 sampai 2 paragraf padat bahasa Indonesia agar siap disatukan Mandor.")
    }

    fun bangunPromptRingkasanMandor(
        briefUtama: String,
        transkripDiskusi: List<TranskripRingkas>,
        mandor: PesertaKantorInfo,
        daftarSkill: List<SkillKantorRingkas> = emptyList(),
    ): String = buildString {
        appendLine("[KANTOR MUSE - KEPUTUSAN AKHIR RAPAT]")
        appendLine("Kamu adalah ${mandor.alias} (${mandor.peran.label}). Rapat tim sudah selesai.")
        sisipkanBlokSkillWajib(daftarSkill, mandor.peran)
        appendLine()
        appendLine("Topik awal Boss:")
        appendLine(briefUtama.trim())
        appendLine()
        appendLine("Seluruh pendapat anggota tim:")
        transkripDiskusi.forEach { pesan ->
            appendLine("- ${pesan.pengirimAlias} (${pesan.peranLabel}, R${pesan.ronde}): ${pesan.isi.trim().take(1400)}")
        }
        appendLine()
        append("Buat keputusan final yang jelas: 1) Kesepakatan utama tim, 2) Poin kritik/risiko penting, 3) Rencana aksi konkret yang langsung siap dijalankan Boss.")
    }

    fun bangunPromptLanjutanBoss(
        briefAwal: String,
        pesanLanjutanBoss: String,
        transkripSebelumnya: List<TranskripRingkas>,
        pesertaSekarang: PesertaKantorInfo,
        namaBoss: String,
        ronde: Int,
        adalahMandor: Boolean,
        daftarSkill: List<SkillKantorRingkas> = emptyList(),
        rekanTim: List<PesertaKantorInfo> = emptyList(),
    ): String = buildString {
        val peranLanjutan = if (adalahMandor) "Mandor & ${pesertaSekarang.peran.label}" else pesertaSekarang.peran.label
        appendLine("[KANTOR MUSE - LANJUTAN CHAT RAPAT RONDE $ronde]")
        appendLine("Kamu berperan sebagai ${pesertaSekarang.alias} ($peranLanjutan).")
        appendLine("Tanggung jawab peranmu: ${pesertaSekarang.keahlian.trim().ifBlank { pesertaSekarang.peran.arahanBawaan }}")
        val rekanLain = rekanTim.filter { it.idAkun != pesertaSekarang.idAkun }
        if (rekanLain.isNotEmpty()) {
            appendLine("Rekan tim di ruangan ini: ${rekanLain.joinToString(", ") { "@${it.alias} (${it.peran.label})" }}")
        }
        sisipkanBlokSkillWajib(daftarSkill, pesertaSekarang.peran)
        appendLine()
        appendLine("Konteks topik awal:")
        appendLine(briefAwal.trim())
        appendLine()
        if (transkripSebelumnya.isNotEmpty()) {
            appendLine("Ringkasan percakapan tim sebelumnya:")
            transkripSebelumnya.takeLast(10).forEach { pesan ->
                appendLine("- ${pesan.pengirimAlias} (${pesan.peranLabel}, R${pesan.ronde}): ${pesan.isi.trim().take(1200)}")
            }
            appendLine()
        }
        appendLine("Pesan lanjutan terbaru dari $namaBoss:")
        appendLine(pesanLanjutanBoss.trim())
        appendLine()
        if (adalahMandor) {
            append("Jawab langsung pesan lanjutan $namaBoss dengan merangkum poin tim sebelumnya, koreksi atau keputusan baru, serta langkah aksi konkret dalam bahasa Indonesia.")
        } else {
            append("Jawab langsung pesan lanjutan $namaBoss sesuai peranmu, kaitkan dengan diskusi sebelumnya (sebut @Nama rekan bila relevan), dalam 1 sampai 3 paragraf padat bahasa Indonesia.")
        }
    }

    fun uraiTugasDelegasi(
        teksMandor: String,
        daftarPekerja: List<PesertaKantorInfo>,
        briefCadangan: String,
    ): List<TugasDelegasiTerurai> {
        if (daftarPekerja.isEmpty()) return emptyList()
        val hasilPeta = linkedMapOf<String, String>()

        POLA_BLOK_TUGAS.findAll(teksMandor).forEach { cocok ->
            val targetMentah = cocok.groupValues[1].trim()
            val isi = bersihkanTeksBalasan(cocok.groupValues[2])
            val pekerja = cocokanPekerja(targetMentah, daftarPekerja)
            if (pekerja != null && isi.isNotBlank()) {
                val sebelumnya = hasilPeta[pekerja.idAkun]
                hasilPeta[pekerja.idAkun] = if (sebelumnya.isNullOrBlank()) isi else "$sebelumnya\n$isi"
            }
        }

        if (hasilPeta.isEmpty()) {
            POLA_BARIS_MENTION.findAll(teksMandor).forEach { cocok ->
                val targetMentah = cocok.groupValues[1].trim()
                val isi = bersihkanTeksBalasan(cocok.groupValues[2])
                val pekerja = cocokanPekerja(targetMentah, daftarPekerja)
                if (pekerja != null && isi.length >= 6) {
                    val sebelumnya = hasilPeta[pekerja.idAkun]
                    hasilPeta[pekerja.idAkun] = if (sebelumnya.isNullOrBlank()) isi else "$sebelumnya\n$isi"
                }
            }
        }

        return daftarPekerja.map { pekerja ->
            val instruksi = hasilPeta[pekerja.idAkun]?.takeIf { it.isNotBlank() }
                ?: "Kerjakan bagian sesuai peran ${pekerja.peran.label} untuk brief berikut:\n${briefCadangan.trim()}"
            TugasDelegasiTerurai(
                idAkun = pekerja.idAkun,
                alias = pekerja.alias,
                instruksi = instruksi,
            )
        }
    }

    fun bersihkanTeksBalasan(teks: String): String {
        return teks
            .replace("\r\n", "\n")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    private fun cocokanPekerja(
        targetMentah: String,
        daftarPekerja: List<PesertaKantorInfo>,
    ): PesertaKantorInfo? {
        val bersih = targetMentah
            .removePrefix("@")
            .replace("**", "")
            .replace("__", "")
            .trim()
            .lowercase()
        if (bersih.isBlank()) return null
        return daftarPekerja.firstOrNull { it.alias.trim().lowercase() == bersih }
            ?: daftarPekerja.firstOrNull {
                val alias = it.alias.trim().lowercase()
                alias.isNotEmpty() && (bersih.contains(alias) || alias.contains(bersih))
            }
    }
}
