use serde::Deserialize;

use crate::inti::model::URL_BAWAAN_MUSE;

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct EntriCookieTerurai {
    pub domain: String,
    pub jalur: String,
    pub aman: bool,
    pub http_only: bool,
    pub kedaluwarsa_detik: Option<i64>,
    pub nama: String,
    pub nilai: String,
}

#[derive(Debug, Deserialize)]
struct CookieJsonDto {
    name: Option<String>,
    value: Option<String>,
    domain: Option<String>,
    path: Option<String>,
    secure: Option<bool>,
    #[serde(rename = "httpOnly")]
    http_only: Option<bool>,
    #[serde(rename = "expirationDate")]
    expiration_date: Option<f64>,
}

pub fn urai_cookie_mentah(mentah: &str) -> Vec<EntriCookieTerurai> {
    let trimmed = mentah.trim();
    if trimmed.is_empty() {
        return Vec::new();
    }
    if trimmed.starts_with('[') {
        if let Ok(daftar) = serde_json::from_str::<Vec<CookieJsonDto>>(trimmed) {
            return daftar
                .into_iter()
                .filter_map(|c| {
                    let nama = c.name?.trim().to_string();
                    let nilai = c.value?;
                    if nama.is_empty() {
                        return None;
                    }
                    Some(EntriCookieTerurai {
                        domain: c.domain.unwrap_or_else(|| ".muse.ai".to_string()),
                        jalur: c.path.unwrap_or_else(|| "/".to_string()),
                        aman: c.secure.unwrap_or(true),
                        http_only: c.http_only.unwrap_or(false),
                        kedaluwarsa_detik: c.expiration_date.map(|v| v.round() as i64),
                        nama,
                        nilai,
                    })
                })
                .collect();
        }
    }

    let mut hasil = Vec::new();
    for baris in trimmed.lines() {
        let mut b = baris.trim();
        let mut http_only_ns = false;
        if let Some(rest) = b.strip_prefix("#HttpOnly_") {
            http_only_ns = true;
            b = rest.trim();
        }
        if b.is_empty() || b.starts_with('#') {
            continue;
        }
        let kolom: Vec<&str> = b.split('\t').collect();
        if kolom.len() >= 7 {
            let nama = kolom[5].trim();
            let nilai = kolom[6];
            if !nama.is_empty() {
                hasil.push(EntriCookieTerurai {
                    domain: kolom[0].trim().to_string(),
                    jalur: kolom[2].trim().to_string(),
                    aman: kolom[3].trim().eq_ignore_ascii_case("TRUE"),
                    http_only: http_only_ns,
                    kedaluwarsa_detik: kolom[4].trim().parse::<i64>().ok(),
                    nama: nama.to_string(),
                    nilai: nilai.to_string(),
                });
            }
            continue;
        }

        for pasangan in b.split(';') {
            let bagian: Vec<&str> = pasangan.splitn(2, '=').collect();
            if bagian.len() == 2 {
                let nama = bagian[0].trim();
                let nilai = bagian[1].trim();
                if !nama.is_empty() {
                    hasil.push(EntriCookieTerurai {
                        domain: ".muse.ai".to_string(),
                        jalur: "/".to_string(),
                        aman: true,
                        http_only: false,
                        kedaluwarsa_detik: None,
                        nama: nama.to_string(),
                        nilai: nilai.to_string(),
                    });
                }
            }
        }
    }
    hasil
}

pub fn normalisasi_url_awal(url: &str) -> String {
    let dipangkas = url.trim();
    if dipangkas.is_empty() {
        return URL_BAWAAN_MUSE.to_string();
    }
    if dipangkas.starts_with("https://") || dipangkas.starts_with("http://") {
        dipangkas.to_string()
    } else {
        format!("https://{dipangkas}")
    }
}

pub fn buat_suffix_direktori(id_akun: &str) -> String {
    let bersih: String = id_akun
        .chars()
        .filter(|c| c.is_ascii_alphanumeric() || *c == '_' || *c == '-')
        .take(48)
        .collect();
    if bersih.is_empty() {
        "muse_default".to_string()
    } else {
        format!("muse_{bersih}")
    }
}

pub fn apakah_origin_muse_dipercaya(url: Option<&str>) -> bool {
    let Some(u) = url else { return false };
    let low = u.trim().to_ascii_lowercase();
    let Some(rest) = low.strip_prefix("https://") else {
        return false;
    };
    let host = rest.split(['/', ':', '?']).next().unwrap_or("");
    host == "muse.ai" || host.ends_with(".muse.ai")
}

pub fn apakah_lebih_baru_semantik(versi_kandidat: &str, versi_saat_ini: &str) -> bool {
    let parse_bagian = |v: &str| -> Vec<u32> {
        let bersih = v
            .trim()
            .trim_start_matches(['v', 'V'])
            .trim_start_matches("linux-v");
        bersih
            .split(['.', '-', '+'])
            .take(4)
            .filter_map(|p| p.parse::<u32>().ok())
            .collect()
    };
    let a = parse_bagian(versi_kandidat);
    let b = parse_bagian(versi_saat_ini);
    if a.is_empty() {
        return false;
    }
    let len = a.len().max(b.len());
    for i in 0..len {
        let va = *a.get(i).unwrap_or(&0);
        let vb = *b.get(i).unwrap_or(&0);
        if va != vb {
            return va > vb;
        }
    }
    false
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn urai_cookie_mendukung_json_netscape_dan_header() {
        let dari_json = urai_cookie_mentah(
            r#"[{"name":"sid","value":"abc123","domain":".muse.ai","path":"/","secure":true}]"#,
        );
        assert_eq!(dari_json.len(), 1);
        assert_eq!(dari_json[0].nama, "sid");

        let dari_netscape = urai_cookie_mentah(".muse.ai\tTRUE\t/\tTRUE\t1900000000\ttok\txyz");
        assert_eq!(dari_netscape.len(), 1);
        assert_eq!(dari_netscape[0].nilai, "xyz");

        let dari_header = urai_cookie_mentah("a=1; b=2");
        assert_eq!(dari_header.len(), 2);
    }

    #[test]
    fn semver_dan_origin_tervalidasi() {
        assert!(apakah_lebih_baru_semantik("linux-v0.2.0", "0.1.0"));
        assert!(!apakah_lebih_baru_semantik("0.1.0", "0.1.0"));
        assert!(apakah_origin_muse_dipercaya(Some("https://app.muse.ai/chat")));
        assert!(!apakah_origin_muse_dipercaya(Some("https://evil.com/muse.ai")));
    }
}
