use std::collections::HashMap;
use std::fs;
use std::path::{Path, PathBuf};

use base64::{engine::general_purpose::STANDARD as B64, Engine as _};
use chrono::{Duration, Local};
use serde::{Deserialize, Serialize};
use uuid::Uuid;

use crate::inti::fitur_muse::bangun_csv_tren_kuota;
use crate::inti::format_kuota::ringkasan_token_ekstra;
use crate::inti::kripto;
use crate::inti::model::{
    AkunMuse, AktivitasHarian, CatatanAutoApprove, InfoResourceMuse, KategoriSkill, MisiKantor,
    PengaturanAplikasi, PeranKantor, SkillKantor, SnapshotKuotaHarian, StatusMisiKantor,
};
use crate::inti::pengurai::normalisasi_url_awal;

#[derive(Debug, Clone, Serialize, Deserialize, Default)]
#[serde(rename_all = "camelCase", default)]
struct BrankasAkunFile {
    versi: i32,
    daftar_akun: Vec<AkunMuse>,
}

#[derive(Debug, Clone, Serialize, Deserialize, Default)]
#[serde(rename_all = "camelCase", default)]
struct PetaResourceFile {
    daftar: HashMap<String, InfoResourceMuse>,
}

#[derive(Debug, Clone, Serialize, Deserialize, Default)]
#[serde(rename_all = "camelCase", default)]
struct RiwayatHarianFile {
    hitungan_per_hari: HashMap<String, i32>,
}

#[derive(Debug, Clone, Serialize, Deserialize, Default)]
#[serde(rename_all = "camelCase", default)]
struct DaftarSkillFile {
    daftar: Vec<SkillKantor>,
}

#[derive(Debug, Clone, Serialize, Deserialize, Default)]
#[serde(rename_all = "camelCase", default)]
struct DaftarMisiFile {
    daftar: Vec<MisiKantor>,
}

#[derive(Debug, Clone, Serialize, Deserialize, Default)]
#[serde(rename_all = "camelCase", default)]
struct TrenKuotaFile {
    daftar: Vec<SnapshotKuotaHarian>,
}

#[derive(Debug, Clone)]
pub struct PenyimpanBrankas {
    dir_akar: PathBuf,
}

impl PenyimpanBrankas {
    pub fn baru_bawaan() -> Self {
        let home = std::env::var("XDG_DATA_HOME")
            .ok()
            .filter(|s| !s.trim().is_empty())
            .map(PathBuf::from)
            .unwrap_or_else(|| {
                let h = std::env::var("HOME").unwrap_or_else(|_| ".".to_string());
                PathBuf::from(h).join(".local/share")
            });
        let dir_akar = home.join("skymuse-management");
        let _ = fs::create_dir_all(&dir_akar);
        let _ = fs::create_dir_all(dir_akar.join("avatar"));
        let _ = fs::create_dir_all(dir_akar.join("sesi_web"));
        Self { dir_akar }
    }

    pub fn dir_sesi_web(&self, suffix: &str) -> PathBuf {
        let d = self.dir_akar.join("sesi_web").join(suffix);
        let _ = fs::create_dir_all(&d);
        d
    }

    pub fn hapus_dir_sesi_web(&self, suffix: &str) -> Result<(), String> {
        let d = self.dir_akar.join("sesi_web").join(suffix);
        if d.exists() {
            fs::remove_dir_all(&d).map_err(|e| format!("Gagal menghapus profil sesi: {e}"))?;
        }
        Ok(())
    }

    pub fn dir_avatar(&self) -> PathBuf {
        self.dir_akar.join("avatar")
    }

    pub fn dir_unduhan(&self) -> PathBuf {
        let d = self.dir_akar.join("unduhan");
        let _ = fs::create_dir_all(&d);
        d
    }

    fn baca_json<T: serde::de::DeserializeOwned + Default>(&self, nama: &str) -> T {
        let path = self.dir_akar.join(nama);
        if !path.exists() {
            return T::default();
        }
        fs::read_to_string(&path)
            .ok()
            .and_then(|s| serde_json::from_str::<T>(&s).ok())
            .unwrap_or_default()
    }

    fn tulis_json<T: Serialize>(&self, nama: &str, data: &T) -> Result<(), String> {
        let path = self.dir_akar.join(nama);
        let tmp = self.dir_akar.join(format!("{nama}.tmp"));
        let isi = serde_json::to_string_pretty(data)
            .map_err(|e| format!("Gagal serialisasi {nama}: {e}"))?;
        fs::write(&tmp, isi).map_err(|e| format!("Gagal menulis {nama}: {e}"))?;
        fs::rename(&tmp, &path).map_err(|e| format!("Gagal mengganti {nama}: {e}"))
    }

    pub fn muat_semua_akun(&self) -> Vec<AkunMuse> {
        self.baca_json::<BrankasAkunFile>("akun.json").daftar_akun
    }

    pub fn simpan_semua_akun(&self, daftar: &[AkunMuse]) -> Result<(), String> {
        self.tulis_json(
            "akun.json",
            &BrankasAkunFile {
                versi: 1,
                daftar_akun: daftar.to_vec(),
            },
        )
    }

    pub fn simpan_atau_perbarui_akun(&self, mut akun: AkunMuse) -> Result<AkunMuse, String> {
        let alias = akun.alias.trim().to_string();
        if alias.is_empty() {
            return Err("Nama/alias akun tidak boleh kosong.".to_string());
        }
        akun.alias = alias;
        akun.email = akun.email.trim().to_string();
        akun.url_awal = normalisasi_url_awal(&akun.url_awal);
        akun.proxy.host = akun.proxy.host.trim().to_string();
        if akun.id.trim().is_empty() {
            akun.id = Uuid::new_v4().to_string();
            akun.dibuat_pada_millis = chrono::Utc::now().timestamp_millis();
        }
        let mut semua = self.muat_semua_akun();
        if let Some(pos) = semua.iter().position(|a| a.id == akun.id) {
            let lama = &semua[pos];
            if akun.cookie_sesi_mentah != lama.cookie_sesi_mentah
                && !akun.cookie_sesi_mentah.trim().is_empty()
            {
                akun.cookie_sesi_versi = lama.cookie_sesi_versi + 1;
            }
            semua[pos] = akun.clone();
        } else {
            if !akun.cookie_sesi_mentah.trim().is_empty() && akun.cookie_sesi_versi <= 0 {
                akun.cookie_sesi_versi = 1;
            }
            semua.push(akun.clone());
        }
        self.simpan_semua_akun(&semua)?;
        Ok(akun)
    }

    pub fn hapus_akun(&self, id_akun: &str) -> Result<(), String> {
        let sisa: Vec<AkunMuse> = self
            .muat_semua_akun()
            .into_iter()
            .filter(|a| a.id != id_akun)
            .collect();
        self.simpan_semua_akun(&sisa)?;
        let mut res = self.muat_semua_resource();
        res.remove(id_akun);
        let _ = self.tulis_json("resource.json", &PetaResourceFile { daftar: res });
        Ok(())
    }

    pub fn tandai_dibuka(&self, id_akun: &str) -> Result<(), String> {
        let now = chrono::Utc::now().timestamp_millis();
        let mut semua = self.muat_semua_akun();
        for a in &mut semua {
            if a.id == id_akun {
                a.terakhir_dibuka_millis = now;
                a.jumlah_dibuka += 1;
            }
        }
        self.simpan_semua_akun(&semua)?;
        self.catat_sesi_harian();
        Ok(())
    }

    pub fn catat_sesi_harian(&self) {
        let mut riwayat = self.baca_json::<RiwayatHarianFile>("aktivitas_harian.json");
        let hari_ini = Local::now().format("%Y-%m-%d").to_string();
        let count = riwayat.hitungan_per_hari.entry(hari_ini).or_insert(0);
        *count += 1;
        let _ = self.tulis_json("aktivitas_harian.json", &riwayat);
    }

    pub fn ambil_riwayat_7_hari(&self) -> Vec<AktivitasHarian> {
        let riwayat = self.baca_json::<RiwayatHarianFile>("aktivitas_harian.json");
        let hari_ini = Local::now().date_naive();
        (0..7)
            .rev()
            .map(|offset| {
                let tgl = hari_ini - Duration::days(offset);
                let iso = tgl.format("%Y-%m-%d").to_string();
                let label = match tgl.format("%a").to_string().as_str() {
                    "Mon" => "Sen",
                    "Tue" => "Sel",
                    "Wed" => "Rab",
                    "Thu" => "Kam",
                    "Fri" => "Jum",
                    "Sat" => "Sab",
                    _ => "Min",
                }
                .to_string();
                let jumlah = riwayat.hitungan_per_hari.get(&iso).copied().unwrap_or(0);
                AktivitasHarian {
                    tanggal_iso: iso,
                    label_hari: label,
                    jumlah_sesi: jumlah,
                }
            })
            .collect()
    }

    pub fn muat_pengaturan(&self) -> PengaturanAplikasi {
        let mut p: PengaturanAplikasi = self.baca_json("pengaturan.json");
        if p.nama_pemberi_misi.trim().is_empty() {
            p.nama_pemberi_misi = "Boss".to_string();
        }
        p
    }

    pub fn simpan_pengaturan(&self, mut p: PengaturanAplikasi) -> Result<PengaturanAplikasi, String> {
        p.nama_pemberi_misi = p.nama_pemberi_misi.trim().chars().take(32).collect();
        if p.nama_pemberi_misi.is_empty() {
            p.nama_pemberi_misi = "Boss".to_string();
        }
        self.tulis_json("pengaturan.json", &p)?;
        Ok(p)
    }

    pub fn muat_semua_resource(&self) -> HashMap<String, InfoResourceMuse> {
        self.baca_json::<PetaResourceFile>("resource.json").daftar
    }

    pub fn simpan_resource(&self, info: InfoResourceMuse, avatar_data_url: Option<&str>) {
        let mut peta = self.muat_semua_resource();
        let mut terbaru = info;
        if let Some(lama) = peta.get(&terbaru.id_akun) {
            if terbaru.path_avatar_lokal.is_empty() {
                terbaru.path_avatar_lokal = lama.path_avatar_lokal.clone();
            }
            if terbaru.persen_kuota_mingguan < 0 {
                terbaru.persen_kuota_mingguan = lama.persen_kuota_mingguan;
            }
            if terbaru.label_plan.is_empty() {
                terbaru.label_plan = lama.label_plan.clone();
            }
            if terbaru.info_reset.is_empty() {
                terbaru.info_reset = lama.info_reset.clone();
            }
            if terbaru.total_token_ekstra.is_empty() {
                terbaru.total_token_ekstra = lama.total_token_ekstra.clone();
            }
            if terbaru.sisa_token_ekstra.is_empty() {
                terbaru.sisa_token_ekstra = lama.sisa_token_ekstra.clone();
            }
            if terbaru.info_limit_video.is_empty() && !terbaru.limit_video_aktif {
                terbaru.limit_video_aktif = lama.limit_video_aktif;
                terbaru.info_limit_video = lama.info_limit_video.clone();
                terbaru.reset_limit_video_millis = lama.reset_limit_video_millis;
            }
            if terbaru.jumlah_tugas_terjadwal <= 0 {
                terbaru.jumlah_tugas_terjadwal = lama.jumlah_tugas_terjadwal;
            }
            if terbaru.daftar_konektor_terdeteksi.is_empty() {
                terbaru.daftar_konektor_terdeteksi = lama.daftar_konektor_terdeteksi.clone();
            }
            if terbaru.izin_terdeteksi.is_empty() {
                terbaru.izin_terdeteksi = lama.izin_terdeteksi.clone();
            }
            if terbaru.interests_iklan_aktif.is_none() {
                terbaru.interests_iklan_aktif = lama.interests_iklan_aktif;
            }
            if terbaru.media_terakhir_url.is_empty() {
                terbaru.media_terakhir_url = lama.media_terakhir_url.clone();
            }
        }
        let untuk_tren = terbaru.clone();
        if let Some(data_url) = avatar_data_url {
            if let Some(path_str) = self.simpan_avatar_data_url(&terbaru.id_akun, data_url) {
                terbaru.path_avatar_lokal = path_str;
            }
        }
        peta.insert(terbaru.id_akun.clone(), terbaru);
        let _ = self.tulis_json("resource.json", &PetaResourceFile { daftar: peta });
        if untuk_tren.persen_kuota_mingguan >= 0 || untuk_tren.persen_kuota_ekstra >= 0 {
            let alias = self
                .muat_semua_akun()
                .into_iter()
                .find(|a| a.id == untuk_tren.id_akun)
                .map(|a| a.alias)
                .unwrap_or_else(|| "Akun".to_string());
            self.catat_snapshot_kuota_harian(&alias, &untuk_tren);
        }
    }

    pub fn catat_snapshot_kuota_harian(&self, nama_akun: &str, info: &InfoResourceMuse) {
        let hari_ini = Local::now().format("%Y-%m-%d").to_string();
        let batas_hari = (Local::now() - Duration::days(13))
            .format("%Y-%m-%d")
            .to_string();
        let ekstra = ringkasan_token_ekstra(
            &info.total_token_ekstra,
            &info.sisa_token_ekstra,
            &info.info_ekstra,
            info.persen_kuota_ekstra,
        );
        let entri = SnapshotKuotaHarian {
            tanggal_iso: hari_ini.clone(),
            id_akun: info.id_akun.clone(),
            nama_akun: nama_akun.to_string(),
            persen_mingguan: info.persen_kuota_mingguan.clamp(-1, 100),
            persen_ekstra_sisa: ekstra.as_ref().map(|e| e.persen_sisa).unwrap_or(-1),
            sisa_token_teks: ekstra
                .as_ref()
                .map(|e| e.sisa_teks.clone())
                .unwrap_or_default(),
            limit_video_aktif: info.limit_video_aktif,
        };
        let mut file = self.baca_json::<TrenKuotaFile>("tren_kuota.json");
        file.daftar
            .retain(|s| s.tanggal_iso >= batas_hari && !(s.tanggal_iso == hari_ini && s.id_akun == info.id_akun));
        file.daftar.push(entri);
        file.daftar
            .sort_by(|a, b| a.tanggal_iso.cmp(&b.tanggal_iso).then(a.nama_akun.cmp(&b.nama_akun)));
        if file.daftar.len() > 280 {
            let buang = file.daftar.len() - 280;
            file.daftar.drain(0..buang);
        }
        let _ = self.tulis_json("tren_kuota.json", &file);
    }

    pub fn muat_tren_kuota_14_hari(&self) -> Vec<SnapshotKuotaHarian> {
        let batas_hari = (Local::now() - Duration::days(13))
            .format("%Y-%m-%d")
            .to_string();
        self.baca_json::<TrenKuotaFile>("tren_kuota.json")
            .daftar
            .into_iter()
            .filter(|s| s.tanggal_iso >= batas_hari)
            .collect()
    }

    pub fn ekspor_tren_csv(&self, path: &Path) -> Result<usize, String> {
        let daftar = self.muat_tren_kuota_14_hari();
        let csv = bangun_csv_tren_kuota(&daftar);
        fs::write(path, csv).map_err(|e| format!("Gagal menyimpan CSV tren: {e}"))?;
        Ok(daftar.len())
    }

    pub fn ekspor_tren_json(&self, path: &Path) -> Result<usize, String> {
        let daftar = self.muat_tren_kuota_14_hari();
        let json = serde_json::to_string_pretty(&TrenKuotaFile {
            daftar: daftar.clone(),
        })
        .map_err(|e| format!("Gagal serialisasi JSON tren: {e}"))?;
        fs::write(path, json).map_err(|e| format!("Gagal menyimpan JSON tren: {e}"))?;
        Ok(daftar.len())
    }

    fn simpan_avatar_data_url(&self, id_akun: &str, data_url: &str) -> Option<String> {
        let (_, body) = data_url.split_once(",")?;
        let bytes = B64.decode(body.trim()).ok()?;
        self.simpan_avatar_bytes_internal(id_akun, &bytes)
    }

    pub fn simpan_avatar_bytes(&self, id_akun: &str, bytes: &[u8]) -> Option<String> {
        let path_str = self.simpan_avatar_bytes_internal(id_akun, bytes)?;
        let mut peta = self.muat_semua_resource();
        let entry = peta.entry(id_akun.to_string()).or_insert_with(|| InfoResourceMuse {
            id_akun: id_akun.to_string(),
            persen_kuota_mingguan: -1,
            persen_kuota_ekstra: -1,
            ..Default::default()
        });
        entry.path_avatar_lokal = path_str.clone();
        let _ = self.tulis_json("resource.json", &PetaResourceFile { daftar: peta });
        Some(path_str)
    }

    fn simpan_avatar_bytes_internal(&self, id_akun: &str, bytes: &[u8]) -> Option<String> {
        if bytes.len() < 16 || bytes.len() > 600_000 {
            return None;
        }
        let valid_img = bytes.starts_with(b"\x89PNG\r\n\x1a\n")
            || bytes.starts_with(b"\xFF\xD8\xFF")
            || bytes.starts_with(b"GIF8")
            || (bytes.len() >= 12 && &bytes[0..4] == b"RIFF" && &bytes[8..12] == b"WEBP");
        if !valid_img {
            return None;
        }
        let bersih: String = id_akun
            .chars()
            .filter(|c| c.is_ascii_alphanumeric() || *c == '_' || *c == '-')
            .take(36)
            .collect();
        let file = self.dir_avatar().join(format!("avatar_{bersih}.img"));
        fs::write(&file, bytes).ok()?;
        Some(file.to_string_lossy().into_owned())
    }

    pub fn muat_log_auto_approve(&self) -> Vec<CatatanAutoApprove> {
        self.baca_json("log_auto_approve.json")
    }

    pub fn tambah_log_auto_approve(&self, mut entri: Vec<CatatanAutoApprove>) {
        if entri.is_empty() {
            return;
        }
        let mut semua = self.muat_log_auto_approve();
        semua.append(&mut entri);
        semua.sort_by_key(|x| x.waktu_millis);
        if semua.len() > 60 {
            let buang = semua.len() - 60;
            semua.drain(0..buang);
        }
        let _ = self.tulis_json("log_auto_approve.json", &semua);
    }

    pub fn bersihkan_log_auto_approve(&self) {
        let _ = self.tulis_json("log_auto_approve.json", &Vec::<CatatanAutoApprove>::new());
    }

    pub fn simpan_url_terakhir_muse(&self, id_akun: &str, url: &str) {
        let mut peta = self.baca_json::<HashMap<String, String>>("url_terakhir.json");
        peta.insert(id_akun.to_string(), url.chars().take(512).collect());
        let _ = self.tulis_json("url_terakhir.json", &peta);
    }

    pub fn ambil_url_terakhir_muse(&self, id_akun: &str) -> String {
        self.baca_json::<HashMap<String, String>>("url_terakhir.json")
            .get(id_akun)
            .cloned()
            .unwrap_or_default()
    }

    pub fn muat_daftar_skill(&self) -> Vec<SkillKantor> {
        let path = self.dir_akar.join("skills_kantor.json");
        if !path.exists() {
            let bawaan = skill_bawaan();
            let _ = self.tulis_json(
                "skills_kantor.json",
                &DaftarSkillFile {
                    daftar: bawaan.clone(),
                },
            );
            return bawaan;
        }
        let daftar = self.baca_json::<DaftarSkillFile>("skills_kantor.json").daftar;
        if daftar.is_empty() {
            let bawaan = skill_bawaan();
            let _ = self.tulis_json(
                "skills_kantor.json",
                &DaftarSkillFile {
                    daftar: bawaan.clone(),
                },
            );
            return bawaan;
        }
        daftar
    }

    pub fn simpan_daftar_skill(&self, daftar: &[SkillKantor]) -> Result<(), String> {
        self.tulis_json(
            "skills_kantor.json",
            &DaftarSkillFile {
                daftar: daftar.to_vec(),
            },
        )
    }

    pub fn pulihkan_skill_bawaan(&self) -> Result<Vec<SkillKantor>, String> {
        let sekarang = self.muat_daftar_skill();
        let peta: HashMap<String, SkillKantor> =
            sekarang.into_iter().map(|s| (s.id.clone(), s)).collect();
        let mut hasil = skill_bawaan();
        for s in peta.into_values() {
            if !s.bawaan {
                hasil.push(s);
            }
        }
        self.simpan_daftar_skill(&hasil)?;
        Ok(hasil)
    }

    pub fn muat_riwayat_misi(&self) -> Vec<MisiKantor> {
        let mut daftar = self.baca_json::<DaftarMisiFile>("riwayat_misi.json").daftar;
        for m in &mut daftar {
            if m.status == StatusMisiKantor::Berjalan {
                m.status = StatusMisiKantor::Dibatalkan;
                m.langkah_sekarang = "Terhenti saat aplikasi ditutup".to_string();
            }
        }
        daftar
    }

    pub fn simpan_misi(&self, misi: MisiKantor) {
        let mut daftar = self.baca_json::<DaftarMisiFile>("riwayat_misi.json").daftar;
        if let Some(pos) = daftar.iter().position(|m| m.id == misi.id) {
            daftar[pos] = misi;
        } else {
            daftar.insert(0, misi);
        }
        daftar.truncate(20);
        let _ = self.tulis_json("riwayat_misi.json", &DaftarMisiFile { daftar });
    }

    pub fn hapus_misi(&self, id_misi: &str) {
        let daftar: Vec<MisiKantor> = self
            .baca_json::<DaftarMisiFile>("riwayat_misi.json")
            .daftar
            .into_iter()
            .filter(|m| m.id != id_misi)
            .collect();
        let _ = self.tulis_json("riwayat_misi.json", &DaftarMisiFile { daftar });
    }

    pub fn ekspor_cadangan_bytes(&self, kata_sandi: &str) -> Result<(Vec<u8>, usize), String> {
        if kata_sandi.len() < 4 {
            return Err("Kata sandi cadangan minimal 4 karakter.".to_string());
        }
        let akun = self.muat_semua_akun();
        let teks_json = serde_json::to_string(&BrankasAkunFile {
            versi: 1,
            daftar_akun: akun.clone(),
        })
        .map_err(|e| format!("Gagal serialisasi akun: {e}"))?;
        let terenkripsi = kripto::enkripsi_cadangan(&teks_json, kata_sandi)?;
        Ok((terenkripsi, akun.len()))
    }

    pub fn impor_cadangan_bytes(
        &self,
        bytes: &[u8],
        kata_sandi: &str,
        gabung: bool,
    ) -> Result<usize, String> {
        let teks = kripto::dekripsi_cadangan(bytes, kata_sandi)?;
        let impor: BrankasAkunFile =
            serde_json::from_str(&teks).map_err(|_| "Isi cadangan tidak valid.".to_string())?;
        let jumlah = impor.daftar_akun.len();
        let akhir = if gabung {
            let mut peta: HashMap<String, AkunMuse> = self
                .muat_semua_akun()
                .into_iter()
                .map(|a| (a.id.clone(), a))
                .collect();
            for a in impor.daftar_akun {
                peta.insert(a.id.clone(), a);
            }
            let mut v: Vec<AkunMuse> = peta.into_values().collect();
            v.sort_by_key(|a| std::cmp::Reverse(a.dibuat_pada_millis));
            v
        } else {
            impor.daftar_akun
        };
        self.simpan_semua_akun(&akhir)?;
        Ok(jumlah)
    }

    pub fn ekspor_cadangan_terenkripsi(&self, path: &Path, kata_sandi: &str) -> Result<usize, String> {
        let (terenkripsi, jumlah) = self.ekspor_cadangan_bytes(kata_sandi)?;
        fs::write(path, terenkripsi).map_err(|e| format!("Gagal menyimpan file cadangan: {e}"))?;
        Ok(jumlah)
    }

    pub fn impor_cadangan_terenkripsi(
        &self,
        path: &Path,
        kata_sandi: &str,
        gabung: bool,
    ) -> Result<usize, String> {
        let bytes = fs::read(path).map_err(|e| format!("Gagal membaca file cadangan: {e}"))?;
        self.impor_cadangan_bytes(&bytes, kata_sandi, gabung)
    }
}

pub fn skill_bawaan() -> Vec<SkillKantor> {
    vec![
        SkillKantor {
            id: "skill_bukti_nyata".to_string(),
            nama: "Eksekusi Berbasis Bukti".to_string(),
            kategori: KategoriSkill::Eksekusi,
            ringkasan: "Wajib memisahkan fakta terukur, asumsi, dan celah yang masih kurang.".to_string(),
            instruksi: "Sebutkan hanya data atau hasil pengamatan nyata dari tools/penelusuran; beri tanda asumsi jika belum pasti dan jangan mengarang angka atau status.".to_string(),
            target_peran: None,
            aktif: true,
            bawaan: true,
        },
        SkillKantor {
            id: "skill_riset_lintas_situs".to_string(),
            nama: "Riset & Sudut Pandang Silang".to_string(),
            kategori: KategoriSkill::Riset,
            ringkasan: "Bandingkan minimal dua sumber dan pisahkan identitas mirip agar tidak rancu.".to_string(),
            instruksi: "Cari informasi dari beberapa sumber relevan, cantumkan konteks pembanding, dan verifikasi apakah dua profil/entitas benar-benar pihak yang sama.".to_string(),
            target_peran: Some(PeranKantor::Riset),
            aktif: true,
            bawaan: true,
        },
        SkillKantor {
            id: "skill_audit_celah".to_string(),
            nama: "Audit Celah & Keamanan".to_string(),
            kategori: KategoriSkill::Audit,
            ringkasan: "Cek logika, potensi bug, risiko privasi, dan kasus batas sebelum disetujui.".to_string(),
            instruksi: "Kritisi asumsi tim, tunjukkan minimal satu potensi risiko atau koreksi konkret, dan pastikan tidak ada instruksi berbahaya atau ambigu.".to_string(),
            target_peran: Some(PeranKantor::Reviewer),
            aktif: true,
            bawaan: true,
        },
        SkillKantor {
            id: "skill_konten_hook".to_string(),
            nama: "Konten Siap Publikasi".to_string(),
            kategori: KategoriSkill::Konten,
            ringkasan: "Susun hook 3 detik pertama, struktur ringkas, dan CTA yang tajam.".to_string(),
            instruksi: "Pastikan output langsung siap pakai dengan hook pembuka kuat, struktur padat tanpa basa-basi, dan ajakan bertindak (CTA) yang jelas.".to_string(),
            target_peran: Some(PeranKantor::Eksekutor),
            aktif: false,
            bawaan: true,
        },
        SkillKantor {
            id: "skill_orkestrasi_mandor".to_string(),
            nama: "Orkestrasi & Keputusan Tegas".to_string(),
            kategori: KategoriSkill::Koordinasi,
            ringkasan: "Mandor menyaring konflik antar anggota menjadi langkah eksekusi terurut.".to_string(),
            instruksi: "Gabungkan pendapat semua anggota tim, putuskan konflik pendapat secara tegas, dan susun daftar aksi prioritas yang langsung bisa dijalankan Boss.".to_string(),
            target_peran: Some(PeranKantor::Mandor),
            aktif: true,
            bawaan: true,
        },
    ]
}
