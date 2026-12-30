use regex::Regex;
use std::sync::OnceLock;

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct RingkasanTokenEkstra {
    pub label_ringkas: String,
    pub total_teks: String,
    pub sisa_teks: String,
    pub persen_sisa: i32,
}

fn regex_token_pecahan() -> &'static Regex {
    static RE: OnceLock<Regex> = OnceLock::new();
    RE.get_or_init(|| {
        Regex::new(r"(?i)([\d.,]+)\s*([kmb])?\s*/\s*([\d.,]+)\s*([kmb])?").expect("regex valid")
    })
}

fn regex_token_tunggal() -> &'static Regex {
    static RE: OnceLock<Regex> = OnceLock::new();
    RE.get_or_init(|| Regex::new(r"(?i)([\d.,]+)\s*([kmb])").expect("regex valid"))
}

pub fn urai_nilai_angka(teks: &str) -> Option<f64> {
    let bersih = teks.trim().replace(' ', "");
    if bersih.is_empty() {
        return None;
    }
    let m = regex_token_tunggal()
        .captures(&bersih)
        .or_else(|| {
            Regex::new(r"([\d.,]+)")
                .ok()
                .and_then(|re| re.captures(&bersih))
        })?;
    let angka_raw = m.get(1)?.as_str().replace(',', "");
    let nilai: f64 = angka_raw.parse().ok()?;
    let unit = m
        .get(2)
        .map(|s| s.as_str().to_ascii_lowercase())
        .unwrap_or_default();
    let mult = match unit.as_str() {
        "k" => 1_000.0,
        "m" => 1_000_000.0,
        "b" => 1_000_000_000.0,
        _ => 1.0,
    };
    Some(nilai * mult)
}

pub fn format_ringkas_token_indonesia(nilai: f64) -> String {
    if !nilai.is_finite() || nilai < 0.0 {
        return "0".to_string();
    }
    if nilai >= 1_000_000_000.0 {
        format_angka(nilai / 1_000_000_000.0, "M")
    } else if nilai >= 1_000_000.0 {
        format_angka(nilai / 1_000_000.0, "Jt")
    } else if nilai >= 1_000.0 {
        format_angka(nilai / 1_000.0, "Rb")
    } else {
        format!("{}", nilai.round() as i64)
    }
}

fn format_angka(v: f64, suffix: &str) -> String {
    let pembulatan = (v * 10.0).round() / 10.0;
    if (pembulatan - pembulatan.round()).abs() < 0.05 {
        format!("{} {}", pembulatan.round() as i64, suffix)
    } else {
        format!("{:.1} {}", pembulatan, suffix)
    }
}

pub fn ringkasan_token_ekstra(
    total_token_ekstra: &str,
    sisa_token_ekstra: &str,
    info_kuota_ekstra: &str,
    persen_kuota_ekstra: i32,
) -> Option<RingkasanTokenEkstra> {
    let mut ui_total_val: Option<f64> = None;
    let mut ui_sisa_val: Option<f64> = None;

    if !info_kuota_ekstra.trim().is_empty() {
        if let Some(cap) = regex_token_pecahan().captures(info_kuota_ekstra) {
            let bagian1 = format!(
                "{}{}",
                cap.get(1).map(|m| m.as_str()).unwrap_or(""),
                cap.get(2).map(|m| m.as_str()).unwrap_or("")
            );
            let bagian2 = format!(
                "{}{}",
                cap.get(3).map(|m| m.as_str()).unwrap_or(""),
                cap.get(4).map(|m| m.as_str()).unwrap_or("")
            );
            let v1 = urai_nilai_angka(&bagian1);
            let v2 = urai_nilai_angka(&bagian2);
            if let (Some(a), Some(b)) = (v1, v2) {
                let low = info_kuota_ekstra.to_ascii_lowercase();
                if low.contains("left") || low.contains("sisa") || low.contains("remaining") {
                    ui_sisa_val = Some(a);
                    ui_total_val = Some(b);
                } else {
                    ui_total_val = Some(b);
                    ui_sisa_val = Some((b - a).max(0.0));
                }
            }
        } else if let Some(tunggal) = regex_token_tunggal()
            .captures(info_kuota_ekstra)
            .and_then(|c| c.get(0))
            .and_then(|m| urai_nilai_angka(m.as_str()))
        {
            ui_sisa_val = Some(tunggal);
            let estimasi_total = if (1..100).contains(&persen_kuota_ekstra) {
                let fraksi_sisa = (100 - persen_kuota_ekstra) as f64 / 100.0;
                (tunggal / fraksi_sisa).max(tunggal)
            } else {
                tunggal
            };
            ui_total_val = Some(estimasi_total);
        }
    }

    let total_val = ui_total_val.or_else(|| urai_nilai_angka(total_token_ekstra));
    let sisa_val = ui_sisa_val.or_else(|| urai_nilai_angka(sisa_token_ekstra));

    let total_final = total_val.or(sisa_val)?;
    let sisa_final = sisa_val.unwrap_or(total_final).min(total_final);

    let persen_sisa = if (0..=100).contains(&persen_kuota_ekstra) {
        (100 - persen_kuota_ekstra).clamp(0, 100)
    } else if total_final > 0.0 {
        ((sisa_final / total_final) * 100.0).round() as i32
    } else {
        0
    }
    .clamp(0, 100);

    let total_teks = format_ringkas_token_indonesia(total_final);
    let sisa_teks = format_ringkas_token_indonesia(sisa_final);
    let label_ringkas = format!("Sisa {sisa_teks} / Total {total_teks}");

    Some(RingkasanTokenEkstra {
        label_ringkas,
        total_teks,
        sisa_teks,
        persen_sisa,
    })
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn konversi_satuan_indonesia_akurat() {
        assert_eq!(urai_nilai_angka("13M"), Some(13_000_000.0));
        assert_eq!(urai_nilai_angka("2.5B"), Some(2_500_000_000.0));
        assert_eq!(format_ringkas_token_indonesia(13_000_000.0), "13 Jt");
        assert_eq!(format_ringkas_token_indonesia(2_500_000_000.0), "2.5 M");
        assert_eq!(format_ringkas_token_indonesia(150_000.0), "150 Rb");
    }

    #[test]
    fn ringkasan_ekstra_menghitung_pecahan_dan_persen() {
        let hasil = ringkasan_token_ekstra("21.4M", "21M", "", 2).expect("harus valid");
        assert_eq!(hasil.total_teks, "21.4 Jt");
        assert_eq!(hasil.sisa_teks, "21 Jt");
        assert_eq!(hasil.persen_sisa, 98);
    }

    #[test]
    fn ringkasan_ekstra_prioritas_teks_ui_mengalahkan_unit_internal() {
        let skydash = ringkasan_token_ekstra(
            "880 M",
            "864.2 M",
            "2% used (21B tokens left)",
            2,
        )
        .expect("harus valid");
        assert_eq!(skydash.sisa_teks, "21 M");
        assert_eq!(skydash.total_teks, "21.4 M");
        assert_eq!(skydash.persen_sisa, 98);

        let naruto = ringkasan_token_ekstra(
            "520 M",
            "520 M",
            "0% used (13B tokens left)",
            0,
        )
        .expect("harus valid");
        assert_eq!(naruto.sisa_teks, "13 M");
        assert_eq!(naruto.total_teks, "13 M");
        assert_eq!(naruto.persen_sisa, 100);
    }
}
