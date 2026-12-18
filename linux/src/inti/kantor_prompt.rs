use regex::Regex;
use std::collections::HashMap;
use std::sync::OnceLock;

use crate::inti::model::{KategoriSkill, PeranKantor};

#[derive(Debug, Clone)]
pub struct PesertaKantorInfo {
    pub id_akun: String,
    pub alias: String,
    pub peran: PeranKantor,
    pub keahlian: String,
}

#[derive(Debug, Clone)]
pub struct SkillKantorRingkas {
    pub nama: String,
    pub kategori: KategoriSkill,
    pub aturan_wajib: String,
    pub target_peran: Option<PeranKantor>,
}

#[derive(Debug, Clone)]
pub struct TranskripRingkas {
    pub pengirim_alias: String,
    pub peran_label: String,
    pub ronde: i32,
    pub isi: String,
}

#[derive(Debug, Clone)]
pub struct TugasDelegasiTerurai {
    pub id_akun: String,
    pub instruksi: String,
}

fn pilih_skill_relevan<'a>(
    daftar_skill: &'a [SkillKantorRingkas],
    peran: PeranKantor,
) -> Vec<&'a SkillKantorRingkas> {
    let khusus: Vec<&SkillKantorRingkas> = daftar_skill
        .iter()
        .filter(|s| s.target_peran == Some(peran))
        .collect();
    let umum: Vec<&SkillKantorRingkas> = daftar_skill
        .iter()
        .filter(|s| s.target_peran.is_none())
        .collect();
    let mut gabung = Vec::new();
    for item in khusus.into_iter().chain(umum.into_iter()) {
        if gabung.len() >= 4 {
            break;
        }
        gabung.push(item);
    }
    gabung
}

fn sisipkan_blok_skill(buf: &mut String, daftar_skill: &[SkillKantorRingkas], peran: PeranKantor) {
    let berlaku = pilih_skill_relevan(daftar_skill, peran);
    if berlaku.is_empty() {
        return;
    }
    buf.push_str("\n[ATURAN WAJIB SKILL]\n");
    buf.push_str("Sebelum memberi jawaban, kamu WAJIB mengikuti seluruh aturan Skill berikut:\n");
    for (idx, skill) in berlaku.iter().enumerate() {
        let target_label = skill
            .target_peran
            .map(|p| p.label())
            .unwrap_or("Semua Peran");
        buf.push_str(&format!(
            "{}. {} ({} | {}): {}\n",
            idx + 1,
            skill.nama,
            skill.kategori.label(),
            target_label,
            skill.aturan_wajib.trim()
        ));
    }
    buf.push_str("Jangan melanggar atau mengabaikan aturan Skill di atas.\n");
}

pub fn bangun_prompt_perencanaan_mandor(
    brief_boss: &str,
    daftar_pekerja: &[PesertaKantorInfo],
    daftar_skill: &[SkillKantorRingkas],
) -> String {
    let mut out = String::new();
    out.push_str("[KANTOR MUSE - INSTRUKSI MANDOR]\n");
    out.push_str("Kamu bertindak sebagai Mandor / Orchestrator tim.\n\n");
    out.push_str("Brief dari Boss:\n");
    out.push_str(brief_boss.trim());
    out.push_str("\n\nAnggota tim yang tersedia:\n");
    for p in daftar_pekerja {
        let fokus = if p.keahlian.trim().is_empty() {
            p.peran.arahan_bawaan()
        } else {
            p.keahlian.trim()
        };
        out.push_str(&format!("- @{} ({}): {}\n", p.alias, p.peran.label(), fokus));
    }
    sisipkan_blok_skill(&mut out, daftar_skill, PeranKantor::Mandor);
    out.push_str("\nTugasmu sekarang:\n");
    out.push_str("1. Tulis rencana singkat 2 sampai 4 kalimat.\n");
    out.push_str("2. Berikan 1 sub-tugas spesifik untuk setiap anggota dengan format WAJIB persis seperti ini:\n");
    for p in daftar_pekerja {
        out.push_str(&format!(
            "[TUGAS:@{}] instruksi kerja jelas untuk {} [/TUGAS]\n",
            p.alias, p.alias
        ));
    }
    out.push_str("\nGunakan bahasa Indonesia yang padat dan langsung bisa dikerjakan. Jangan menanyakan konfirmasi lagi.");
    out
}

pub fn bangun_prompt_pekerja(
    brief_utama: &str,
    instruksi_khusus: &str,
    pekerja: &PesertaKantorInfo,
    rekan_tim: &[PesertaKantorInfo],
    daftar_skill: &[SkillKantorRingkas],
) -> String {
    let mut out = String::new();
    out.push_str("[KANTOR MUSE - TUGAS ANGGOTA TIM]\n");
    out.push_str(&format!(
        "Identitasmu di tim: {} dengan peran {}.\n",
        pekerja.alias,
        pekerja.peran.label()
    ));
    let fokus = if pekerja.keahlian.trim().is_empty() {
        pekerja.peran.arahan_bawaan()
    } else {
        pekerja.keahlian.trim()
    };
    out.push_str(&format!("Fokus peran: {fokus}\n"));
    if !rekan_tim.is_empty() {
        let daftar_rekan: Vec<String> = rekan_tim
            .iter()
            .filter(|r| r.id_akun != pekerja.id_akun)
            .map(|r| format!("{} ({})", r.alias, r.peran.label()))
            .collect();
        if !daftar_rekan.is_empty() {
            out.push_str(&format!("Rekan satu proyek: {}\n", daftar_rekan.join(", ")));
        }
    }
    sisipkan_blok_skill(&mut out, daftar_skill, pekerja.peran);
    out.push_str("\nTujuan utama proyek:\n");
    out.push_str(brief_utama.trim());
    out.push_str("\n\nTugas spesifik untukmu sekarang:\n");
    out.push_str(instruksi_khusus.trim());
    out.push_str("\n\nJawab langsung dengan hasil kerja konkret dalam bahasa Indonesia, rapi, tanpa basa-basi pembuka.");
    out
}

pub fn bangun_prompt_obrolan_antar_peran(
    brief_utama: &str,
    laporan_dan_obrolan: &[TranskripRingkas],
    pembicara: &PesertaKantorInfo,
    rekan_tim: &[PesertaKantorInfo],
    daftar_skill: &[SkillKantorRingkas],
) -> String {
    let mut out = String::new();
    out.push_str("[KANTOR MUSE - KOORDINASI LINTAS-PERAN OTOMATIS]\n");
    out.push_str(&format!(
        "Kamu adalah {} dengan peran {}.\n",
        pembicara.alias,
        pembicara.peran.label()
    ));
    let rekan_lain: Vec<String> = rekan_tim
        .iter()
        .filter(|r| r.id_akun != pembicara.id_akun)
        .map(|r| format!("@{} ({})", r.alias, r.peran.label()))
        .collect();
    if !rekan_lain.is_empty() {
        out.push_str(&format!(
            "Rekan tim yang bekerja bersamamu: {}\n",
            rekan_lain.join(", ")
        ));
    }
    sisipkan_blok_skill(&mut out, daftar_skill, pembicara.peran);
    out.push_str("\nTujuan pekerjaan dari Boss:\n");
    out.push_str(brief_utama.trim());
    out.push_str("\n\nHasil kerja dan obrolan rekan sejauh ini:\n");
    let mulai = laporan_dan_obrolan.len().saturating_sub(10);
    for item in &laporan_dan_obrolan[mulai..] {
        let cuplik: String = item.isi.trim().chars().take(1200).collect();
        out.push_str(&format!(
            "- {} ({}): {}\n",
            item.pengirim_alias, item.peran_label, cuplik
        ));
    }
    out.push_str("\nSekarang mengobrollah langsung dengan rekanmu sesuai peranmu: sebut @Alias rekan terkait, tunjukkan celah, koreksi, atau kecocokan hasil antartugas dalam 1 sampai 2 paragraf padat bahasa Indonesia agar siap disatukan Mandor.");
    out
}

pub fn bangun_prompt_sintesis_mandor(
    brief_utama: &str,
    hasil_pekerja: &[TranskripRingkas],
    daftar_skill: &[SkillKantorRingkas],
) -> String {
    let mut out = String::new();
    out.push_str("[KANTOR MUSE - SINTESIS HASIL TIM]\n");
    out.push_str("Kamu adalah Mandor yang harus menggabungkan laporan seluruh anggota tim menjadi keputusan dan deliverable akhir untuk Boss.\n");
    sisipkan_blok_skill(&mut out, daftar_skill, PeranKantor::Mandor);
    out.push_str("\nBrief awal Boss:\n");
    out.push_str(brief_utama.trim());
    out.push_str("\n\nLaporan hasil masing-masing anggota:\n");
    for item in hasil_pekerja {
        let cuplik: String = item.isi.trim().chars().take(2400).collect();
        out.push_str(&format!(
            "### {} ({})\n{}\n\n",
            item.pengirim_alias, item.peran_label, cuplik
        ));
    }
    out.push_str("Susun output final yang utuh, selesaikan konflik atau celah jika ada, dan tampilkan hasil siap pakai untuk Boss dalam bahasa Indonesia.");
    out
}

pub fn bangun_prompt_diskusi_peserta(
    brief_utama: &str,
    transkrip_sebelumnya: &[TranskripRingkas],
    peserta_sekarang: &PesertaKantorInfo,
    ronde: i32,
    total_ronde: i32,
    daftar_skill: &[SkillKantorRingkas],
    rekan_tim: &[PesertaKantorInfo],
) -> String {
    let label_ronde = if total_ronde <= 0 {
        format!("RONDE {ronde} (BERKELANJUTAN)")
    } else {
        format!("RONDE {ronde}/{total_ronde}")
    };
    let mut out = String::new();
    out.push_str(&format!("[KANTOR MUSE - RAPAT TIM {label_ronde}]\n"));
    out.push_str(&format!(
        "Kamu berperan sebagai {} ({}).\n",
        peserta_sekarang.alias,
        peserta_sekarang.peran.label()
    ));
    let rekan_lain: Vec<String> = rekan_tim
        .iter()
        .filter(|r| r.id_akun != peserta_sekarang.id_akun)
        .map(|r| format!("@{} ({})", r.alias, r.peran.label()))
        .collect();
    if !rekan_lain.is_empty() {
        out.push_str(&format!("Rekan di ruangan ini: {}\n", rekan_lain.join(", ")));
    }
    sisipkan_blok_skill(&mut out, daftar_skill, peserta_sekarang.peran);
    out.push_str("\nTopik rapat dari Boss:\n");
    out.push_str(brief_utama.trim());
    out.push('\n');
    if transkrip_sebelumnya.is_empty() {
        out.push_str("\nBelum ada tanggapan sebelumnya. Kamu adalah pembicara pertama.\n");
    } else {
        out.push_str("\nCatatan diskusi rekan sebelumnya:\n");
        let mulai = transkrip_sebelumnya.len().saturating_sub(8);
        for p in &transkrip_sebelumnya[mulai..] {
            let cuplik: String = p.isi.trim().chars().take(1200).collect();
            out.push_str(&format!(
                "- {} ({}, R{}): {}\n",
                p.pengirim_alias, p.peran_label, p.ronde, cuplik
            ));
        }
    }
    out.push_str("\nTanggapi atau kritik langsung pendapat rekan dengan menyebut @Nama mereka sesuai peranmu (atau mulai usulan konkret jika pertama), dalam 1 sampai 3 paragraf padat berbahasa Indonesia.");
    out
}

pub fn bangun_prompt_ringkasan_mandor(
    brief_utama: &str,
    transkrip_diskusi: &[TranskripRingkas],
    mandor: &PesertaKantorInfo,
    daftar_skill: &[SkillKantorRingkas],
) -> String {
    let mut out = String::new();
    out.push_str("[KANTOR MUSE - KEPUTUSAN AKHIR RAPAT]\n");
    out.push_str(&format!(
        "Kamu adalah {} ({}). Rapat tim sudah selesai.\n",
        mandor.alias,
        mandor.peran.label()
    ));
    sisipkan_blok_skill(&mut out, daftar_skill, mandor.peran);
    out.push_str("\nTopik awal Boss:\n");
    out.push_str(brief_utama.trim());
    out.push_str("\n\nSeluruh pendapat anggota tim:\n");
    for p in transkrip_diskusi {
        let cuplik: String = p.isi.trim().chars().take(1400).collect();
        out.push_str(&format!(
            "- {} ({}, R{}): {}\n",
            p.pengirim_alias, p.peran_label, p.ronde, cuplik
        ));
    }
    out.push_str("\nBuat keputusan final yang jelas: 1) Kesepakatan utama tim, 2) Poin kritik/risiko penting, 3) Rencana aksi konkret yang langsung siap dijalankan Boss.");
    out
}

pub fn bangun_prompt_lanjutan_boss(
    brief_awal: &str,
    pesan_lanjutan_boss: &str,
    transkrip_sebelumnya: &[TranskripRingkas],
    peserta_sekarang: &PesertaKantorInfo,
    nama_boss: &str,
    ronde: i32,
    adalah_mandor: bool,
    daftar_skill: &[SkillKantorRingkas],
    rekan_tim: &[PesertaKantorInfo],
) -> String {
    let peran_label = if adalah_mandor {
        format!("Mandor & {}", peserta_sekarang.peran.label())
    } else {
        peserta_sekarang.peran.label().to_string()
    };
    let mut out = String::new();
    out.push_str(&format!("[KANTOR MUSE - LANJUTAN CHAT RAPAT RONDE {ronde}]\n"));
    out.push_str(&format!(
        "Kamu berperan sebagai {} ({peran_label}).\n",
        peserta_sekarang.alias
    ));
    let rekan_lain: Vec<String> = rekan_tim
        .iter()
        .filter(|r| r.id_akun != peserta_sekarang.id_akun)
        .map(|r| format!("@{} ({})", r.alias, r.peran.label()))
        .collect();
    if !rekan_lain.is_empty() {
        out.push_str(&format!(
            "Rekan tim di ruangan ini: {}\n",
            rekan_lain.join(", ")
        ));
    }
    sisipkan_blok_skill(&mut out, daftar_skill, peserta_sekarang.peran);
    out.push_str("\nKonteks topik awal:\n");
    out.push_str(brief_awal.trim());
    out.push('\n');
    if !transkrip_sebelumnya.is_empty() {
        out.push_str("\nRingkasan percakapan tim sebelumnya:\n");
        let mulai = transkrip_sebelumnya.len().saturating_sub(10);
        for p in &transkrip_sebelumnya[mulai..] {
            let cuplik: String = p.isi.trim().chars().take(1200).collect();
            out.push_str(&format!(
                "- {} ({}, R{}): {}\n",
                p.pengirim_alias, p.peran_label, p.ronde, cuplik
            ));
        }
    }
    out.push_str(&format!("\nPesan lanjutan terbaru dari {nama_boss}:\n"));
    out.push_str(pesan_lanjutan_boss.trim());
    out.push_str("\n\n");
    if adalah_mandor {
        out.push_str(&format!(
            "Jawab langsung pesan lanjutan {nama_boss} dengan merangkum poin tim sebelumnya, koreksi atau keputusan baru, serta langkah aksi konkret dalam bahasa Indonesia."
        ));
    } else {
        out.push_str(&format!(
            "Jawab langsung pesan lanjutan {nama_boss} sesuai peranmu, kaitkan dengan diskusi sebelumnya (sebut @Nama rekan bila relevan), dalam 1 sampai 3 paragraf padat bahasa Indonesia."
        ));
    }
    out
}

fn regex_blok_tugas() -> &'static Regex {
    static RE: OnceLock<Regex> = OnceLock::new();
    RE.get_or_init(|| {
        Regex::new(r"(?is)\[TUGAS:@?([^\]\n]+)\](.*?)\[/TUGAS\]").expect("regex valid")
    })
}

pub fn urai_tugas_delegasi(
    teks_mandor: &str,
    daftar_pekerja: &[PesertaKantorInfo],
    brief_cadangan: &str,
) -> Vec<TugasDelegasiTerurai> {
    if daftar_pekerja.is_empty() {
        return Vec::new();
    }
    let mut peta: HashMap<String, String> = HashMap::new();
    for cap in regex_blok_tugas().captures_iter(teks_mandor) {
        let nama = cap[1].trim().to_ascii_lowercase();
        let isi = cap[2].trim();
        if let Some(p) = daftar_pekerja.iter().find(|x| {
            let a = x.alias.trim().to_ascii_lowercase();
            a == nama || a.contains(&nama) || nama.contains(&a)
        }) {
            if !isi.is_empty() {
                peta.insert(p.id_akun.clone(), isi.to_string());
            }
        }
    }

    daftar_pekerja
        .iter()
        .map(|p| {
            let instruksi = peta.get(&p.id_akun).cloned().unwrap_or_else(|| {
                let ringkas: String = brief_cadangan.trim().chars().take(400).collect();
                format!(
                    "Kerjakan bagian {} ({}) untuk menyelesaikan brief ini:\n{}",
                    p.peran.label(),
                    p.peran.arahan_bawaan(),
                    ringkas
                )
            });
            TugasDelegasiTerurai {
                id_akun: p.id_akun.clone(),
                instruksi,
            }
        })
        .collect()
}

pub fn bersihkan_teks_balasan(teks: &str) -> String {
    let spasi_rapih = Regex::new(r"\n{3,}")
        .map(|re| re.replace_all(teks.trim(), "\n\n").to_string())
        .unwrap_or_else(|_| teks.trim().to_string());
    if spasi_rapih.is_empty() {
        "(Tidak ada teks balasan yang terbaca.)".to_string()
    } else {
        spasi_rapih
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn urai_blok_tugas_dan_prompt_lanjutan_boss() {
        let pekerja = vec![
            PesertaKantorInfo {
                id_akun: "a1".into(),
                alias: "Kakashi".into(),
                peran: PeranKantor::Riset,
                keahlian: "".into(),
            },
            PesertaKantorInfo {
                id_akun: "a2".into(),
                alias: "Sasuke".into(),
                peran: PeranKantor::Reviewer,
                keahlian: "".into(),
            },
        ];
        let out = urai_tugas_delegasi(
            "[TUGAS:@Kakashi] Cari referensi lengkap. [/TUGAS]",
            &pekerja,
            "Audit situs",
        );
        assert_eq!(out[0].instruksi, "Cari referensi lengkap.");
        assert!(out[1].instruksi.contains("Audit situs"));

        let prompt = bangun_prompt_lanjutan_boss(
            "Cari skydashnet",
            "Tolong fokus ke repo SKYACS",
            &[TranskripRingkas {
                pengirim_alias: "Kakashi".into(),
                peran_label: "Riset".into(),
                ronde: 1,
                isi: "Ketemu GitHub skydashnet.".into(),
            }],
            &pekerja[1],
            "Boss Skydash",
            2,
            false,
            &[],
            &pekerja,
        );
        assert!(prompt.contains("LANJUTAN CHAT RAPAT RONDE 2"));
        assert!(prompt.contains("Boss Skydash"));
        assert!(prompt.contains("SKYACS"));
    }
}
