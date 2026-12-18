use std::collections::{HashMap, HashSet};

use rand::Rng;

use crate::inti::model::{AkunMuse, MisiKantor, ModeKantor, PeranKantor, StatusMisiKantor};

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum ZonaKantor {
    MejaKerja,
    Meeting,
    Pantry,
    Istirahat,
    JalanJalan,
}

impl ZonaKantor {
    pub fn label(&self) -> &'static str {
        match self {
            Self::MejaKerja => "Meja PC",
            Self::Meeting => "Meeting",
            Self::Pantry => "Pantry",
            Self::Istirahat => "Istirahat",
            Self::JalanJalan => "Keliling",
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum AktivitasKarakter {
    MengetikPc,
    Rapat,
    Berbicara,
    MinumPantry,
    Istirahat,
    Berjalan,
}

impl AktivitasKarakter {
    pub fn label_singkat(&self) -> &'static str {
        match self {
            Self::MengetikPc => "Ngetik PC",
            Self::Rapat => "Meeting",
            Self::Berbicara => "Berbicara",
            Self::MinumPantry => "Ngopi",
            Self::Istirahat => "Istirahat",
            Self::Berjalan => "Berjalan",
        }
    }

    pub fn sfx_manga(&self) -> &'static str {
        match self {
            Self::MengetikPc => "カタカタ",
            Self::Rapat => "会議中",
            Self::Berbicara => "ドン!",
            Self::MinumPantry => "ゴクゴク",
            Self::Istirahat => "フゥ..",
            Self::Berjalan => "トコトコ",
        }
    }
}

#[derive(Debug, Clone, Copy)]
pub struct TitikDenah {
    pub x: f32,
    pub y: f32,
}

#[derive(Debug, Clone)]
pub struct StatusKarakterKantor {
    pub id_akun: String,
    pub alias: String,
    pub peran: PeranKantor,
    pub x: f32,
    pub y: f32,
    pub target_x: f32,
    pub target_y: f32,
    pub waypoint_koridor: Option<TitikDenah>,
    pub zona_tujuan: ZonaKantor,
    pub aktivitas_sekarang: AktivitasKarakter,
    pub aktivitas_tiba: AktivitasKarakter,
    pub sedang_berjalan: bool,
    pub hadap_kanan: bool,
    pub fase_langkah: f32,
    pub sisa_diam_detik: f32,
    pub sorot_aktif: bool,
}

#[derive(Debug, Clone)]
pub struct StatusKucingKantor {
    pub x: f32,
    pub y: f32,
    pub target_x: f32,
    pub target_y: f32,
    pub sedang_berjalan: bool,
    pub tidur: bool,
    pub hadap_kanan: bool,
    pub fase_langkah: f32,
    pub sisa_diam_detik: f32,
}

const TITIK_PUSAT_KORIDOR: TitikDenah = TitikDenah { x: 0.51, y: 0.49 };

const KURSI_MEJA_KERJA: &[TitikDenah] = &[
    TitikDenah { x: 0.135, y: 0.23 },
    TitikDenah { x: 0.355, y: 0.23 },
    TitikDenah { x: 0.135, y: 0.43 },
    TitikDenah { x: 0.355, y: 0.43 },
    TitikDenah { x: 0.245, y: 0.23 },
];

const KURSI_MEETING: &[TitikDenah] = &[
    TitikDenah { x: 0.22, y: 0.58 },
    TitikDenah { x: 0.36, y: 0.58 },
    TitikDenah { x: 0.10, y: 0.73 },
    TitikDenah { x: 0.47, y: 0.73 },
    TitikDenah { x: 0.22, y: 0.88 },
    TitikDenah { x: 0.36, y: 0.88 },
];

const TITIK_PANTRY: &[TitikDenah] = &[
    TitikDenah { x: 0.64, y: 0.26 },
    TitikDenah { x: 0.76, y: 0.26 },
    TitikDenah { x: 0.88, y: 0.26 },
    TitikDenah { x: 0.70, y: 0.37 },
    TitikDenah { x: 0.84, y: 0.37 },
];

const TITIK_ISTIRAHAT: &[TitikDenah] = &[
    TitikDenah { x: 0.66, y: 0.77 },
    TitikDenah { x: 0.85, y: 0.76 },
    TitikDenah { x: 0.57, y: 0.56 },
    TitikDenah { x: 0.79, y: 0.53 },
];

const TITIK_KORIDOR: &[TitikDenah] = &[
    TitikDenah { x: 0.51, y: 0.49 },
    TitikDenah { x: 0.48, y: 0.30 },
    TitikDenah { x: 0.55, y: 0.63 },
    TitikDenah { x: 0.58, y: 0.49 },
    TitikDenah { x: 0.44, y: 0.50 },
];

const TITIK_KUCING: &[TitikDenah] = &[
    TitikDenah { x: 0.74, y: 0.74 },
    TitikDenah { x: 0.61, y: 0.78 },
    TitikDenah { x: 0.51, y: 0.50 },
    TitikDenah { x: 0.66, y: 0.30 },
    TitikDenah { x: 0.18, y: 0.39 },
    TitikDenah { x: 0.84, y: 0.65 },
];

pub fn buat_kucing_awal() -> StatusKucingKantor {
    StatusKucingKantor {
        x: 0.74,
        y: 0.74,
        target_x: 0.74,
        target_y: 0.74,
        sedang_berjalan: false,
        tidur: true,
        hadap_kanan: true,
        fase_langkah: 0.0,
        sisa_diam_detik: 5.5,
    }
}

pub fn langkahkan_kucing(kucing: &StatusKucingKantor, dt_detik: f32) -> StatusKucingKantor {
    let dt = dt_detik.clamp(0.01, 0.25);
    let dx = kucing.target_x - kucing.x;
    let dy = kucing.target_y - kucing.y;
    let jarak = dx.hypot(dy);
    let mut rng = rand::thread_rng();

    if jarak > 0.012 {
        let laju = 0.095 * dt;
        let rasio = (laju / jarak).min(1.0);
        let nx = kucing.x + dx * rasio;
        let ny = kucing.y + dy * rasio;
        let tiba = (kucing.target_x - nx).hypot(kucing.target_y - ny) <= 0.012;
        StatusKucingKantor {
            x: if tiba { kucing.target_x } else { nx },
            y: if tiba { kucing.target_y } else { ny },
            target_x: kucing.target_x,
            target_y: kucing.target_y,
            sedang_berjalan: !tiba,
            tidur: tiba && rng.gen_bool(0.55),
            hadap_kanan: if dx.abs() > 0.005 {
                dx >= 0.0
            } else {
                kucing.hadap_kanan
            },
            fase_langkah: if tiba { 0.0 } else { kucing.fase_langkah + dt * 7.5 },
            sisa_diam_detik: if tiba { rng.gen_range(4.0..9.0) } else { 0.0 },
        }
    } else {
        let sisa = kucing.sisa_diam_detik - dt;
        if sisa <= 0.0 {
            let titik_baru = TITIK_KUCING[rng.gen_range(0..TITIK_KUCING.len())];
            let geser_x = rng.gen_range(-0.02..0.02);
            let geser_y = rng.gen_range(-0.02..0.02);
            StatusKucingKantor {
                x: kucing.x,
                y: kucing.y,
                target_x: (titik_baru.x + geser_x).clamp(0.08, 0.90),
                target_y: (titik_baru.y + geser_y).clamp(0.18, 0.90),
                sedang_berjalan: true,
                tidur: false,
                hadap_kanan: titik_baru.x >= kucing.x,
                fase_langkah: 0.0,
                sisa_diam_detik: 0.0,
            }
        } else {
            StatusKucingKantor {
                sedang_berjalan: false,
                sisa_diam_detik: sisa,
                ..kucing.clone()
            }
        }
    }
}

fn titik_di_zona(zona: ZonaKantor, indeks_kursi: usize) -> TitikDenah {
    let daftar = match zona {
        ZonaKantor::MejaKerja => KURSI_MEJA_KERJA,
        ZonaKantor::Meeting => KURSI_MEETING,
        ZonaKantor::Pantry => TITIK_PANTRY,
        ZonaKantor::Istirahat => TITIK_ISTIRAHAT,
        ZonaKantor::JalanJalan => TITIK_KORIDOR,
    };
    daftar[indeks_kursi % daftar.len()]
}

fn hitung_zona_posisi(x: f32, y: f32) -> ZonaKantor {
    if (x - 0.5).abs() < 0.14 && (y - 0.5).abs() < 0.14 {
        return ZonaKantor::JalanJalan;
    }
    if x < 0.48 {
        if y < 0.49 {
            ZonaKantor::MejaKerja
        } else {
            ZonaKantor::Meeting
        }
    } else if y < 0.47 {
        ZonaKantor::Pantry
    } else {
        ZonaKantor::Istirahat
    }
}

pub fn sinkronkan_daftar_karakter(
    sebelumnya: &[StatusKarakterKantor],
    daftar_akun: &[AkunMuse],
    misi_aktif: Option<&MisiKantor>,
    zona_manual: Option<ZonaKantor>,
    id_peserta_terpilih: &HashSet<String>,
) -> Vec<StatusKarakterKantor> {
    let peta_lama: HashMap<&str, &StatusKarakterKantor> =
        sebelumnya.iter().map(|c| (c.id_akun.as_str(), c)).collect();
    let misi_berjalan = misi_aktif.is_some_and(|m| m.status == StatusMisiKantor::Berjalan);

    daftar_akun
        .iter()
        .enumerate()
        .map(|(indeks, akun)| {
            let (zona_target, akt_tiba, sorot) =
                tentukan_target_karakter(akun, misi_aktif, zona_manual, id_peserta_terpilih);
            let lama = peta_lama.get(akun.id.as_str()).copied();
            let awal_zona = if misi_berjalan {
                zona_target
            } else {
                zona_manual.unwrap_or(ZonaKantor::Istirahat)
            };
            let t_awal = titik_di_zona(awal_zona, indeks);
            let t_tujuan = titik_di_zona(zona_target, indeks);

            match lama {
                None => StatusKarakterKantor {
                    id_akun: akun.id.clone(),
                    alias: akun.alias.clone(),
                    peran: akun.peran_kantor,
                    x: t_awal.x,
                    y: t_awal.y,
                    target_x: t_tujuan.x,
                    target_y: t_tujuan.y,
                    waypoint_koridor: None,
                    zona_tujuan: zona_target,
                    aktivitas_sekarang: akt_tiba,
                    aktivitas_tiba: akt_tiba,
                    sedang_berjalan: false,
                    hadap_kanan: t_tujuan.x < 0.5,
                    fase_langkah: 0.0,
                    sisa_diam_detik: 3.0 + (indeks % 3) as f32 * 1.4,
                    sorot_aktif: sorot,
                },
                Some(prev) => {
                    let perlu_pindah_aksa =
                        misi_berjalan || zona_manual.is_some() || prev.zona_tujuan == ZonaKantor::MejaKerja || prev.zona_tujuan == ZonaKantor::Meeting;
                    let zona_tetap_aman =
                        !perlu_pindah_aksa && (prev.zona_tujuan == ZonaKantor::Istirahat || prev.zona_tujuan == ZonaKantor::Pantry || prev.zona_tujuan == ZonaKantor::JalanJalan);
                    if zona_tetap_aman {
                        StatusKarakterKantor {
                            alias: akun.alias.clone(),
                            peran: akun.peran_kantor,
                            sorot_aktif: sorot,
                            ..prev.clone()
                        }
                    } else if prev.zona_tujuan != zona_target || prev.aktivitas_tiba != akt_tiba {
                        let zona_asal = hitung_zona_posisi(prev.x, prev.y);
                        let jarak_langsung = (t_tujuan.x - prev.x).hypot(t_tujuan.y - prev.y);
                        let butuh_koridor = zona_asal != zona_target && jarak_langsung > 0.16;
                        StatusKarakterKantor {
                            alias: akun.alias.clone(),
                            peran: akun.peran_kantor,
                            target_x: t_tujuan.x,
                            target_y: t_tujuan.y,
                            waypoint_koridor: if butuh_koridor {
                                Some(TITIK_PUSAT_KORIDOR)
                            } else {
                                None
                            },
                            zona_tujuan: zona_target,
                            aktivitas_sekarang: if jarak_langsung > 0.03 {
                                AktivitasKarakter::Berjalan
                            } else {
                                akt_tiba
                            },
                            aktivitas_tiba: akt_tiba,
                            sedang_berjalan: jarak_langsung > 0.03,
                            hadap_kanan: t_tujuan.x >= prev.x,
                            sorot_aktif: sorot,
                            ..prev.clone()
                        }
                    } else {
                        StatusKarakterKantor {
                            alias: akun.alias.clone(),
                            peran: akun.peran_kantor,
                            sorot_aktif: sorot,
                            ..prev.clone()
                        }
                    }
                }
            }
        })
        .collect()
}

pub fn langkahkan_simulasi(
    karakter_list: &[StatusKarakterKantor],
    dt_detik: f32,
    sedang_misi_berjalan: bool,
    zona_manual: Option<ZonaKantor>,
) -> Vec<StatusKarakterKantor> {
    let dt = dt_detik.clamp(0.01, 0.25);
    let mut rng = rand::thread_rng();

    karakter_list
        .iter()
        .enumerate()
        .map(|(indeks, k)| {
            let (dest_x, dest_y, lewat_koridor) = if let Some(wp) = k.waypoint_koridor {
                (wp.x, wp.y, true)
            } else {
                (k.target_x, k.target_y, false)
            };

            let dx = dest_x - k.x;
            let dy = dest_y - k.y;
            let jarak = dx.hypot(dy);

            if jarak > 0.015 {
                let kecepatan = if k.sorot_aktif { 0.23 } else { 0.16 };
                let langkah = kecepatan * dt;
                let rasio = (langkah / jarak).min(1.0);
                let nx = k.x + dx * rasio;
                let ny = k.y + dy * rasio;
                let sampai_titik = (dest_x - nx).hypot(dest_y - ny) <= 0.015;

                if sampai_titik && lewat_koridor {
                    return StatusKarakterKantor {
                        x: dest_x,
                        y: dest_y,
                        waypoint_koridor: None,
                        aktivitas_sekarang: AktivitasKarakter::Berjalan,
                        sedang_berjalan: true,
                        hadap_kanan: k.target_x >= dest_x,
                        fase_langkah: k.fase_langkah + dt * 9.0,
                        ..k.clone()
                    };
                }

                let tiba_akhir = sampai_titik && !lewat_koridor;
                StatusKarakterKantor {
                    x: if tiba_akhir { k.target_x } else { nx },
                    y: if tiba_akhir { k.target_y } else { ny },
                    aktivitas_sekarang: if tiba_akhir {
                        k.aktivitas_tiba
                    } else {
                        AktivitasKarakter::Berjalan
                    },
                    sedang_berjalan: !tiba_akhir,
                    hadap_kanan: if dx.abs() > 0.005 {
                        dx >= 0.0
                    } else {
                        k.hadap_kanan
                    },
                    fase_langkah: if tiba_akhir { 0.0 } else { k.fase_langkah + dt * 9.0 },
                    sisa_diam_detik: if tiba_akhir {
                        rng.gen_range(4.0..8.5)
                    } else {
                        0.0
                    },
                    ..k.clone()
                }
            } else if !sedang_misi_berjalan && zona_manual.is_none() {
                let sisa = k.sisa_diam_detik - dt;
                if sisa <= 0.0 {
                    let zona_baru = match rng.gen_range(0..100) {
                        0..=62 => ZonaKantor::Istirahat,
                        63..=87 => ZonaKantor::Pantry,
                        _ => ZonaKantor::JalanJalan,
                    };
                    let akt_baru = match zona_baru {
                        ZonaKantor::Pantry => AktivitasKarakter::MinumPantry,
                        ZonaKantor::Istirahat => AktivitasKarakter::Istirahat,
                        _ => AktivitasKarakter::Berjalan,
                    };
                    let t_baru = titik_di_zona(zona_baru, indeks + rng.gen_range(0..4));
                    let zona_asal = hitung_zona_posisi(k.x, k.y);
                    let butuh_koridor = zona_asal != zona_baru && (t_baru.x - k.x).hypot(t_baru.y - k.y) > 0.16;
                    StatusKarakterKantor {
                        target_x: t_baru.x,
                        target_y: t_baru.y,
                        waypoint_koridor: if butuh_koridor {
                            Some(TITIK_PUSAT_KORIDOR)
                        } else {
                            None
                        },
                        zona_tujuan: zona_baru,
                        aktivitas_tiba: akt_baru,
                        aktivitas_sekarang: AktivitasKarakter::Berjalan,
                        sedang_berjalan: true,
                        hadap_kanan: t_baru.x >= k.x,
                        sisa_diam_detik: 0.0,
                        ..k.clone()
                    }
                } else {
                    StatusKarakterKantor {
                        sedang_berjalan: false,
                        aktivitas_sekarang: k.aktivitas_tiba,
                        sisa_diam_detik: sisa,
                        ..k.clone()
                    }
                }
            } else {
                StatusKarakterKantor {
                    sedang_berjalan: false,
                    aktivitas_sekarang: k.aktivitas_tiba,
                    ..k.clone()
                }
            }
        })
        .collect()
}

fn tentukan_target_karakter(
    akun: &AkunMuse,
    misi_aktif: Option<&MisiKantor>,
    zona_manual: Option<ZonaKantor>,
    id_peserta_terpilih: &HashSet<String>,
) -> (ZonaKantor, AktivitasKarakter, bool) {
    if let Some(m) = misi_aktif {
        if m.status == StatusMisiKantor::Berjalan {
            let bagian_tim =
                m.daftar_id_peserta.contains(&akun.id) || m.id_mandor == akun.id;
            let teks_langkah = m.langkah_sekarang.to_ascii_lowercase();
            let disebut = !akun.alias.trim().is_empty()
                && teks_langkah.contains(&akun.alias.trim().to_ascii_lowercase());
            if bagian_tim {
                if m.mode == ModeKantor::DiskusiBergilir {
                    return (
                        ZonaKantor::Meeting,
                        if disebut {
                            AktivitasKarakter::Berbicara
                        } else {
                            AktivitasKarakter::Rapat
                        },
                        disebut,
                    );
                }
                if teks_langkah.contains("koordinasi") || teks_langkah.contains("merangkum") || teks_langkah.contains("menyatukan") {
                    return (
                        ZonaKantor::Meeting,
                        if disebut {
                            AktivitasKarakter::Berbicara
                        } else {
                            AktivitasKarakter::Rapat
                        },
                        disebut,
                    );
                }
                return (ZonaKantor::MejaKerja, AktivitasKarakter::MengetikPc, disebut);
            }
            return (ZonaKantor::Istirahat, AktivitasKarakter::Istirahat, false);
        }
    }

    if let Some(manual) = zona_manual {
        let terlibat = id_peserta_terpilih.is_empty() || id_peserta_terpilih.contains(&akun.id);
        if terlibat {
            let akt = match manual {
                ZonaKantor::MejaKerja => AktivitasKarakter::MengetikPc,
                ZonaKantor::Meeting => AktivitasKarakter::Rapat,
                ZonaKantor::Pantry => AktivitasKarakter::MinumPantry,
                ZonaKantor::Istirahat => AktivitasKarakter::Istirahat,
                ZonaKantor::JalanJalan => AktivitasKarakter::Berjalan,
            };
            return (manual, akt, false);
        }
        return (ZonaKantor::Istirahat, AktivitasKarakter::Istirahat, false);
    }

    (ZonaKantor::Istirahat, AktivitasKarakter::Istirahat, false)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn karakter_idle_default_istirahat_bukan_di_meja_pc() {
        let akun = AkunMuse {
            id: "a1".into(),
            alias: "Naruto".into(),
            ..Default::default()
        };
        let hasil = sinkronkan_daftar_karakter(&[], &[akun], None, None, &HashSet::new());
        assert_eq!(hasil[0].zona_tujuan, ZonaKantor::Istirahat);
        assert_eq!(hasil[0].aktivitas_tiba, AktivitasKarakter::Istirahat);
    }

    #[test]
    fn routing_lintas_zona_pakai_waypoint_koridor() {
        let lama = StatusKarakterKantor {
            id_akun: "a1".into(),
            alias: "Naruto".into(),
            peran: PeranKantor::Mandor,
            x: 0.78,
            y: 0.74,
            target_x: 0.78,
            target_y: 0.74,
            waypoint_koridor: None,
            zona_tujuan: ZonaKantor::Istirahat,
            aktivitas_sekarang: AktivitasKarakter::Istirahat,
            aktivitas_tiba: AktivitasKarakter::Istirahat,
            sedang_berjalan: false,
            hadap_kanan: true,
            fase_langkah: 0.0,
            sisa_diam_detik: 2.0,
            sorot_aktif: false,
        };
        let akun = AkunMuse {
            id: "a1".into(),
            alias: "Naruto".into(),
            ..Default::default()
        };
        let hasil = sinkronkan_daftar_karakter(&[lama], &[akun], None, Some(ZonaKantor::MejaKerja), &HashSet::new());
        assert!(hasil[0].waypoint_koridor.is_some());
    }
}
