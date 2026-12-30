use std::collections::HashMap;
use std::sync::OnceLock;

use aes_gcm::aead::{Aead, KeyInit};
use aes_gcm::{Aes256Gcm, Nonce};
use base64::{engine::general_purpose::STANDARD as B64, Engine as _};
use rand::RngCore;
use regex::Regex;

use crate::inti::format_kuota::ringkasan_token_ekstra;
use crate::inti::model::{AkunMuse, InfoResourceMuse, SnapshotKuotaHarian};

fn regex_limit_video() -> &'static Regex {
    static RE: OnceLock<Regex> = OnceLock::new();
    RE.get_or_init(|| {
        Regex::new(
            r"(?i)(video\s+(?:generation\s+)?limit|7[- ]?day\s+video|weekly\s+video\s+limit|reached\s+your\s+video|limit\s+(?:pembuatan\s+|generasi\s+)?video|batas\s+(?:pembuatan\s+|generasi\s+)?video|kuota\s+video\s+habis|视频生成.{0,8}(?:限制|上限|用完)|7\s*天.{0,6}视频|비디오\s*생성\s*(?:한도|제한)|7일.{0,6}비디오)"
        ).expect("regex limit video valid")
    })
}

fn regex_url_media() -> &'static Regex {
    static RE: OnceLock<Regex> = OnceLock::new();
    RE.get_or_init(|| {
        Regex::new(
            r#"(?i)https?://[^\s"'<>)\]]+\.(?:png|jpe?g|webp|gif|mp4|webm|mov)(?:\?[^\s"'<>)\]]*)?"#,
        )
        .expect("regex url media valid")
    })
}

pub fn deteksi_limit_video(teks: &str) -> Option<String> {
    let bersih = teks.trim();
    if bersih.is_empty() {
        return None;
    }
    for baris in bersih.lines() {
        let trimmed = baris.trim();
        if trimmed.is_empty() || trimmed.len() > 220 {
            continue;
        }
        if regex_limit_video().is_match(trimmed) {
            return Some(trimmed.chars().take(120).collect());
        }
    }
    if let Some(m) = regex_limit_video().find(bersih) {
        let awal = m.start().saturating_sub(24);
        let akhir = (m.end() + 48).min(bersih.len());
        let mut s = awal;
        while s < bersih.len() && !bersih.is_char_boundary(s) {
            s += 1;
        }
        let mut e = akhir;
        while e > s && !bersih.is_char_boundary(e) {
            e -= 1;
        }
        return Some(bersih[s..e].trim().chars().take(120).collect());
    }
    None
}

pub fn apakah_akun_siap_video(res: Option<&InfoResourceMuse>) -> bool {
    match res {
        Some(r) => {
            r.status_auth != "invalid"
                && !r.limit_video_aktif
                && (r.persen_kuota_mingguan != 0 || r.persen_kuota_ekstra < 100)
        }
        None => true,
    }
}

pub fn pilih_akun_handoff_kuota(
    daftar: &[AkunMuse],
    peta_res: &HashMap<String, InfoResourceMuse>,
    id_gagal: &str,
    butuh_video: bool,
) -> Option<AkunMuse> {
    let indeks_mulai = daftar
        .iter()
        .position(|a| a.id == id_gagal)
        .map(|i| i + 1)
        .unwrap_or(0);
    for offset in 0..daftar.len() {
        let kandidat = &daftar[(indeks_mulai + offset) % daftar.len()];
        if kandidat.id == id_gagal {
            continue;
        }
        let res = peta_res.get(&kandidat.id);
        if let Some(r) = res {
            if r.status_auth == "invalid" {
                continue;
            }
            if butuh_video && r.limit_video_aktif {
                continue;
            }
            let ada_ekstra = ringkasan_token_ekstra(
                &r.total_token_ekstra,
                &r.sisa_token_ekstra,
                &r.info_ekstra,
                r.persen_kuota_ekstra,
            )
            .is_some_and(|e| e.persen_sisa > 2);
            let kuota_ok = r.persen_kuota_mingguan < 0 || r.persen_kuota_mingguan > 5 || ada_ekstra;
            if !kuota_ok {
                continue;
            }
        }
        return Some(kandidat.clone());
    }
    None
}

pub fn ekstrak_url_media_dari_teks(teks: &str) -> Vec<String> {
    let mut hasil = Vec::new();
    for m in regex_url_media().find_iter(teks) {
        let u = m.as_str().trim_end_matches([',', '.', ';', ':']).to_string();
        if !hasil.contains(&u) {
            hasil.push(u);
            if hasil.len() >= 6 {
                break;
            }
        }
    }
    hasil
}

pub fn bangun_csv_tren_kuota(daftar: &[SnapshotKuotaHarian]) -> String {
    let mut out = String::from(
        "tanggal,id_akun,nama_akun,persen_mingguan_sisa,persen_ekstra_sisa,sisa_token,limit_video_aktif\n",
    );
    for s in daftar {
        let nama_aman = s.nama_akun.replace('"', "\"\"");
        let token_aman = s.sisa_token_teks.replace('"', "\"\"");
        out.push_str(&format!(
            "{},{},\"{}\",{},{},\"{}\",{}\n",
            s.tanggal_iso,
            s.id_akun,
            nama_aman,
            s.persen_mingguan,
            s.persen_ekstra_sisa,
            token_aman,
            s.limit_video_aktif
        ));
    }
    out
}

pub fn buat_kunci_relay_b64() -> String {
    let mut kunci = [0u8; 32];
    rand::thread_rng().fill_bytes(&mut kunci);
    B64.encode(kunci)
}

pub fn enkripsi_payload_relay_b64(plaintext: &str, kunci_b64: &str) -> Result<String, String> {
    let kunci = B64
        .decode(kunci_b64.trim())
        .map_err(|_| "Kunci relay base64 tidak valid.")?;
    if kunci.len() != 32 {
        return Err("Panjang kunci relay harus 32 byte (AES-256).".to_string());
    }
    let mut nonce = [0u8; 12];
    rand::thread_rng().fill_bytes(&mut nonce);
    let cipher = Aes256Gcm::new_from_slice(&kunci).map_err(|_| "Gagal inisialisasi AES-256-GCM.")?;
    let ciphertext = cipher
        .encrypt(Nonce::from_slice(&nonce), plaintext.as_bytes())
        .map_err(|_| "Gagal enkripsi payload relay.")?;
    let mut gabungan = Vec::with_capacity(12 + ciphertext.len());
    gabungan.extend_from_slice(&nonce);
    gabungan.extend_from_slice(&ciphertext);
    Ok(B64.encode(gabungan))
}

pub fn dekripsi_payload_relay_b64(token_b64: &str, kunci_b64: &str) -> Result<String, String> {
    let kunci = B64
        .decode(kunci_b64.trim())
        .map_err(|_| "Kunci relay base64 tidak valid.")?;
    if kunci.len() != 32 {
        return Err("Panjang kunci relay harus 32 byte (AES-256).".to_string());
    }
    let gabungan = B64
        .decode(token_b64.trim())
        .map_err(|_| "Token relay base64 tidak valid.")?;
    if gabungan.len() <= 12 + 16 {
        return Err("Payload relay terlalu pendek.".to_string());
    }
    let (nonce, ciphertext) = gabungan.split_at(12);
    let cipher = Aes256Gcm::new_from_slice(&kunci).map_err(|_| "Gagal inisialisasi dekripsi relay.")?;
    let polos = cipher
        .decrypt(Nonce::from_slice(nonce), ciphertext)
        .map_err(|_| "Dekripsi relay gagal (kunci salah atau data rusak).")?;
    String::from_utf8(polos).map_err(|_| "Isi payload relay bukan UTF-8 valid.".to_string())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn deteksi_limit_video_multibahasa() {
        assert!(deteksi_limit_video("You reached your 7-day video generation limit.").is_some());
        assert!(deteksi_limit_video("Batas pembuatan video 7 hari tercapai").is_some());
        assert!(deteksi_limit_video("视频生成已达上限，请稍后再试").is_some());
        assert!(deteksi_limit_video("비디오 생성 한도에 도달했습니다").is_some());
        assert!(deteksi_limit_video("Weekly limit resets on Dec 26").is_none());
    }

    #[test]
    fn handoff_kuota_memilih_akun_siap_berikutnya() {
        let a1 = AkunMuse {
            id: "1".into(),
            alias: "Satu".into(),
            ..Default::default()
        };
        let a2 = AkunMuse {
            id: "2".into(),
            alias: "Dua".into(),
            ..Default::default()
        };
        let a3 = AkunMuse {
            id: "3".into(),
            alias: "Tiga".into(),
            ..Default::default()
        };
        let mut peta = HashMap::new();
        peta.insert(
            "1".into(),
            InfoResourceMuse {
                id_akun: "1".into(),
                persen_kuota_mingguan: 0,
                persen_kuota_ekstra: 100,
                ..Default::default()
            },
        );
        peta.insert(
            "2".into(),
            InfoResourceMuse {
                id_akun: "2".into(),
                persen_kuota_mingguan: 80,
                limit_video_aktif: true,
                ..Default::default()
            },
        );
        peta.insert(
            "3".into(),
            InfoResourceMuse {
                id_akun: "3".into(),
                persen_kuota_mingguan: 75,
                limit_video_aktif: false,
                ..Default::default()
            },
        );
        let pilihan = pilih_akun_handoff_kuota(&[a1, a2, a3], &peta, "1", true).expect("harus ketemu");
        assert_eq!(pilihan.id, "3");
    }

    #[test]
    fn ekstrak_media_dan_relay_e2ee_bolak_balik() {
        let urls = ekstrak_url_media_dari_teks(
            "Hasil: https://cdn.muse.ai/out/render1.png dan https://cdn.muse.ai/v/clip.mp4.",
        );
        assert_eq!(urls.len(), 2);
        let kunci = buat_kunci_relay_b64();
        let enc = enkripsi_payload_relay_b64(r#"{"ok":true}"#, &kunci).expect("enc");
        let dec = dekripsi_payload_relay_b64(&enc, &kunci).expect("dec");
        assert_eq!(dec, r#"{"ok":true}"#);
        let salah = buat_kunci_relay_b64();
        assert!(dekripsi_payload_relay_b64(&enc, &salah).is_err());
    }

    #[test]
    fn csv_tren_kuota_terbentuk_valid() {
        let csv = bangun_csv_tren_kuota(&[SnapshotKuotaHarian {
            tanggal_iso: "2026-12-30".into(),
            id_akun: "a1".into(),
            nama_akun: "Skydash".into(),
            persen_mingguan: 93,
            persen_ekstra_sisa: 98,
            sisa_token_teks: "21 M".into(),
            limit_video_aktif: false,
        }]);
        assert!(csv.contains("2026-12-30,a1,\"Skydash\",93,98,\"21 M\",false"));
    }
}
