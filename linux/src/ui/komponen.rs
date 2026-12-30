use std::cell::RefCell;
use std::collections::HashMap;
use std::f64::consts::TAU;
use std::path::Path;
use std::rc::Rc;
use std::sync::mpsc;
use std::time::{Duration, SystemTime, UNIX_EPOCH};

use gtk::gdk::prelude::GdkCairoContextExt;
use gtk::gdk_pixbuf::Pixbuf;
use gtk::glib;
use gtk::prelude::*;

use crate::data::brankas::PenyimpanBrankas;
use crate::data::jaringan;
use crate::data::relay_mobile::{
    PerintahRelay, RingkasanAkunRelay, ServerRelayMobile, SnapshotStatusRelay,
};
use crate::inti::fitur_muse::{apakah_akun_siap_video, buat_kunci_relay_b64};
use crate::inti::format_kuota::ringkasan_token_ekstra;
use crate::inti::model::{
    AkunMuse, InfoResourceMuse, JenisProxy, KonfigurasiProxy, ModeAutoApprove, ModePeramban,
    PeranKantor, URL_BAWAAN_MUSE, VERSI_APLIKASI_LINUX, WarnaPenandaAkun,
};
use crate::inti::pengurai;
use crate::sesi::pengelola_kantor::PengelolaKantor;
use crate::sesi::pengelola_sesi::PengelolaSesi;
use crate::tema::{apakah_tema_gelap, token_canvas};

pub struct KonteksApp {
    pub brankas: PenyimpanBrankas,
    pub pengelola_sesi: Rc<PengelolaSesi>,
    pub pengelola_kantor: Rc<PengelolaKantor>,
    pub provider_css: gtk::CssProvider,
    pub window: gtk::ApplicationWindow,
    pub on_segarkan_semua: Rc<RefCell<Option<Rc<dyn Fn()>>>>,
    pub on_toast: Rc<RefCell<Option<Rc<dyn Fn(&str)>>>>,
    pub on_buka_dialog_akun: Rc<RefCell<Option<Rc<dyn Fn(Option<AkunMuse>)>>>>,
    pub anim_pos_map: Rc<RefCell<HashMap<String, f64>>>,
    pub relay_mobile: Rc<RefCell<Option<ServerRelayMobile>>>,
    pub tx_relay_perintah: mpsc::Sender<PerintahRelay>,
}

impl KonteksApp {
    pub fn segarkan_semua(&self) {
        if let Some(cb) = self.on_segarkan_semua.borrow().as_ref() {
            cb();
        }
    }

    pub fn tampilkan_toast(&self, pesan: &str) {
        if let Some(cb) = self.on_toast.borrow().as_ref() {
            cb(pesan);
        }
    }

    pub fn buka_dialog_akun(&self, akun: Option<AkunMuse>) {
        if let Some(cb) = self.on_buka_dialog_akun.borrow().as_ref() {
            cb(akun);
        }
    }

    pub fn bangun_snapshot_relay(&self) -> SnapshotStatusRelay {
        let semua = self.brankas.muat_semua_akun();
        let peta_res = self.brankas.muat_semua_resource();
        let sesi_map = self.pengelola_sesi.status_semua_sesi();
        let misi = self.pengelola_kantor.misi_sekarang();
        let daftar_akun = semua
            .into_iter()
            .map(|a| {
                let res = peta_res.get(&a.id);
                let sesi = sesi_map.get(&a.id);
                let eks = res.and_then(|r| {
                    ringkasan_token_ekstra(
                        &r.total_token_ekstra,
                        &r.sisa_token_ekstra,
                        &r.info_ekstra,
                        r.persen_kuota_ekstra,
                    )
                });
                RingkasanAkunRelay {
                    id: a.id.clone(),
                    alias: a.alias,
                    email: a.email,
                    persen_mingguan: res.map(|r| r.persen_kuota_mingguan).unwrap_or(-1),
                    sisa_token: eks.as_ref().map(|e| e.sisa_teks.clone()).unwrap_or_default(),
                    persen_ekstra_sisa: eks.as_ref().map(|e| e.persen_sisa).unwrap_or(-1),
                    siap_video: apakah_akun_siap_video(res),
                    info_limit_video: res.map(|r| r.info_limit_video.clone()).unwrap_or_default(),
                    aktif_ram: sesi.is_some(),
                    ram_mb: sesi.map(|s| s.ram_rss_mb).unwrap_or(0.0),
                    status_auth: res.map(|r| r.status_auth.clone()).unwrap_or_default(),
                }
            })
            .collect();
        SnapshotStatusRelay {
            versi: VERSI_APLIKASI_LINUX.to_string(),
            diperbarui_millis: chrono::Utc::now().timestamp_millis(),
            status_kantor: misi
                .as_ref()
                .map(|m| m.status.label().to_string())
                .unwrap_or_else(|| "Idle".to_string()),
            langkah_kantor: misi.map(|m| m.langkah_sekarang).unwrap_or_default(),
            daftar_akun,
        }
    }

    pub fn terapkan_status_relay_mobile(&self) -> Result<Option<String>, String> {
        let mut p = self.brankas.muat_pengaturan();
        if let Some(lama) = self.relay_mobile.borrow_mut().take() {
            lama.hentikan();
        }
        if !p.relay_mobile.aktif {
            return Ok(None);
        }
        if p.relay_mobile.token_kunci_b64.trim().is_empty() {
            p.relay_mobile.token_kunci_b64 = buat_kunci_relay_b64();
            let _ = self.brankas.simpan_pengaturan(p.clone());
        }
        let srv = ServerRelayMobile::mulai(
            p.relay_mobile.port,
            p.relay_mobile.token_kunci_b64.clone(),
            self.bangun_snapshot_relay(),
            self.tx_relay_perintah.clone(),
        )?;
        let url = srv.url_pairing();
        *self.relay_mobile.borrow_mut() = Some(srv);
        Ok(Some(url))
    }

    pub fn perbarui_snapshot_relay(&self) {
        if let Some(srv) = self.relay_mobile.borrow().as_ref() {
            srv.perbarui_snapshot(self.bangun_snapshot_relay());
        }
    }
}

pub fn bersihkan_kotak(kotak: &gtk::Box) {
    while let Some(anak) = kotak.first_child() {
        kotak.remove(&anak);
    }
}

pub fn buat_label(teks: &str, kelas: &[&str]) -> gtk::Label {
    let lbl = gtk::Label::new(Some(teks));
    lbl.set_halign(gtk::Align::Start);
    lbl.set_wrap(true);
    for k in kelas {
        lbl.add_css_class(k);
    }
    lbl
}

pub fn inisial_akun(alias: &str) -> String {
    let potong: String = alias
        .split_whitespace()
        .filter_map(|k| k.chars().next())
        .take(2)
        .collect();
    if !potong.is_empty() {
        potong.to_uppercase()
    } else {
        let fallback: String = alias.chars().take(2).collect::<String>().to_uppercase();
        if fallback.trim().is_empty() {
            "M".to_string()
        } else {
            fallback
        }
    }
}

// =========================================================================
// PRIMITIF GRAFIS MANGA (1:1 DENGAN KomponenKaca.kt)
// =========================================================================

pub struct OpsiPanelKoma {
    pub potong_kanan_atas: f64,
    pub potong_kiri_bawah: f64,
    pub potong_lain: f64,
    pub jarak_bayangan: f64,
    pub tebal_garis: f64,
    pub sorot_aksen: bool,
    pub gradien_akun: Option<(f64, f64, f64)>,
    pub latar_sekunder: bool,
    pub speedlines_warna: Option<(f64, f64, f64)>,
    pub speedlines_alpha: f64,
    pub halftone_pojok: bool,
    pub halftone_alpha: f64,
    pub caption_bar_tinggi: f64,
}

impl Default for OpsiPanelKoma {
    fn default() -> Self {
        Self {
            potong_kanan_atas: 14.0,
            potong_kiri_bawah: 14.0,
            potong_lain: 2.0,
            jarak_bayangan: 4.0,
            tebal_garis: 1.8,
            sorot_aksen: false,
            gradien_akun: None,
            latar_sekunder: false,
            speedlines_warna: None,
            speedlines_alpha: 0.14,
            halftone_pojok: true,
            halftone_alpha: 0.075,
            caption_bar_tinggi: 0.0,
        }
    }
}

fn path_koma(
    cr: &gtk::cairo::Context,
    x: f64,
    y: f64,
    w: f64,
    h: f64,
    ka: f64,
    kb: f64,
    kl: f64,
) {
    let m = w.min(h);
    let ka = ka.min(m * 0.35);
    let kb = kb.min(m * 0.35);
    let kl = kl.min(m * 0.15);
    cr.new_path();
    cr.move_to(x + kl, y);
    cr.line_to(x + w - ka, y);
    cr.line_to(x + w, y + ka);
    cr.line_to(x + w, y + h - kl);
    cr.line_to(x + w - kl, y + h);
    cr.line_to(x + kb, y + h);
    cr.line_to(x, y + h - kb);
    cr.line_to(x, y + kl);
    cr.close_path();
}

pub fn path_segidelapan(cr: &gtk::cairo::Context, x: f64, y: f64, w: f64, h: f64, potong: f64) {
    let p = potong.min(w.min(h) * 0.34);
    cr.new_path();
    cr.move_to(x + p, y);
    cr.line_to(x + w - p, y);
    cr.line_to(x + w, y + p);
    cr.line_to(x + w, y + h - p);
    cr.line_to(x + w - p, y + h);
    cr.line_to(x + p, y + h);
    cr.line_to(x, y + h - p);
    cr.line_to(x, y + p);
    cr.close_path();
}

pub fn path_jajar_genjang(cr: &gtk::cairo::Context, x: f64, y: f64, w: f64, h: f64, miring: f64) {
    let m = miring.min(w * 0.25);
    cr.new_path();
    cr.move_to(x + m, y);
    cr.line_to(x + w, y);
    cr.line_to(x + w - m, y + h);
    cr.line_to(x, y + h);
    cr.close_path();
}

pub fn bungkus_panel_koma(
    konteks: &Rc<KonteksApp>,
    isi: &impl IsA<gtk::Widget>,
    opsi: OpsiPanelKoma,
) -> gtk::Overlay {
    let overlay = gtk::Overlay::new();
    let kanvas = gtk::DrawingArea::new();
    kanvas.set_can_target(false);

    let ctx_c = konteks.clone();
    kanvas.set_draw_func(move |_area, cr, lw, lh| {
        let peng = ctx_c.brankas.muat_pengaturan();
        let tok = token_canvas(apakah_tema_gelap(peng.mode_tema));

        let pad_r = opsi.jarak_bayangan + 2.0;
        let pad_b = opsi.jarak_bayangan + 2.0;
        let w = (lw as f64 - pad_r).max(16.0);
        let h = (lh as f64 - pad_b).max(16.0);
        let x = 1.0;
        let y = 1.0;

        // 1. Bayangan solid manga
        if opsi.jarak_bayangan > 0.5 {
            path_koma(
                cr,
                x + opsi.jarak_bayangan,
                y + opsi.jarak_bayangan,
                w,
                h,
                opsi.potong_kanan_atas,
                opsi.potong_kiri_bawah,
                opsi.potong_lain,
            );
            let bay = if opsi.sorot_aksen {
                tok.aksen_utama
            } else {
                tok.bayangan_manga
            };
            cr.set_source_rgb(bay.0, bay.1, bay.2);
            let _ = cr.fill();
        }

        // 2. Isi panel + klip konten pola manga
        cr.save().ok();
        path_koma(
            cr,
            x,
            y,
            w,
            h,
            opsi.potong_kanan_atas,
            opsi.potong_kiri_bawah,
            opsi.potong_lain,
        );
        cr.clip();

        if let Some((ar, ag, ab)) = opsi.gradien_akun {
            let pat = gtk::cairo::LinearGradient::new(x, y, x + w, y + h);
            pat.add_color_stop_rgb(0.0, 0.078, 0.078, 0.098);
            pat.add_color_stop_rgb(0.55, ar * 0.92 + 0.05, ag * 0.92 + 0.05, ab * 0.92 + 0.05);
            pat.add_color_stop_rgb(1.0, 0.063, 0.063, 0.082);
            let _ = cr.set_source(&pat);
            cr.rectangle(x, y, w, h);
            let _ = cr.fill();
        } else {
            let bg = if opsi.latar_sekunder {
                tok.kartu_sekunder
            } else {
                tok.kartu_utama
            };
            cr.set_source_rgb(bg.0, bg.1, bg.2);
            cr.rectangle(x, y, w, h);
            let _ = cr.fill();
        }

        // 3. Speedlines radiasi manga
        if let Some((sr, sg, sb)) = opsi.speedlines_warna {
            let cx = x + w * 0.54;
            let cy = y + h * 0.44;
            let r_outer = w.max(h) * 0.85;
            let jumlah = 28;
            for i in 0..jumlah {
                let sudut = (i as f64) * TAU / (jumlah as f64) + if i % 3 == 0 { 0.04 } else { -0.02 };
                let frak = match i % 4 {
                    0 => 0.28,
                    1 => 0.18,
                    2 => 0.24,
                    _ => 0.14,
                };
                let r_in = r_outer * (1.0 - frak);
                cr.set_source_rgba(sr, sg, sb, if i % 2 == 0 { opsi.speedlines_alpha } else { opsi.speedlines_alpha * 0.55 });
                cr.set_line_width(if i % 3 == 0 { 2.0 } else { 1.0 });
                cr.move_to(cx + r_in * sudut.cos(), cy + r_in * sudut.sin());
                cr.line_to(cx + r_outer * sudut.cos(), cy + r_outer * sudut.sin());
                let _ = cr.stroke();
            }
        }

        // 4. Halftone corner fade
        if opsi.halftone_pojok {
            let step = 8.5;
            let area_w = w * 0.72;
            let area_h = h * 0.72;
            let asal_x = x + w - area_w;
            let rows = (area_h / step) as i32;
            let cols = (area_w / step) as i32;
            let dot_col = if opsi.gradien_akun.is_some() {
                (1.0, 1.0, 1.0)
            } else {
                tok.tinta_panel
            };
            for r in 0..=rows {
                let py = y + 3.0 + (r as f64) * step;
                let fy = (1.0 - ((py - y) / h)).clamp(0.0, 1.0);
                if fy <= 0.12 {
                    continue;
                }
                let off_x = if r % 2 == 1 { step * 0.5 } else { 0.0 };
                for c in 0..=cols {
                    let px = asal_x + (c as f64) * step + off_x;
                    if px > x + w - 3.0 {
                        continue;
                    }
                    let fx = ((px - x) / w).clamp(0.0, 1.0);
                    let skala = (fx * fy).clamp(0.0, 1.0);
                    if skala > 0.15 {
                        cr.set_source_rgba(dot_col.0, dot_col.1, dot_col.2, opsi.halftone_alpha * skala);
                        cr.arc(px, py, 1.15 * (0.55 + 0.65 * skala), 0.0, TAU);
                        let _ = cr.fill();
                    }
                }
            }
        }
        // 4b. Caption bar bawah kontras tinggi terklip dalam bentuk Koma
        if opsi.caption_bar_tinggi > 1.0 && h > opsi.caption_bar_tinggi + 8.0 {
            let cap_y = y + h - opsi.caption_bar_tinggi;
            if tok.gelap {
                cr.set_source_rgb(0.961, 0.937, 0.886);
            } else {
                cr.set_source_rgb(0.043, 0.043, 0.055);
            }
            cr.rectangle(x, cap_y, w, opsi.caption_bar_tinggi + 2.0);
            let _ = cr.fill();

            cr.set_source_rgb(tok.tinta_panel.0, tok.tinta_panel.1, tok.tinta_panel.2);
            cr.set_line_width(2.0);
            cr.move_to(x, cap_y);
            cr.line_to(x + w, cap_y);
            let _ = cr.stroke();
        }
        cr.restore().ok();

        // 5. Border tinta tebal
        if opsi.tebal_garis > 0.1 {
            path_koma(
                cr,
                x,
                y,
                w,
                h,
                opsi.potong_kanan_atas,
                opsi.potong_kiri_bawah,
                opsi.potong_lain,
            );
            let brd = if opsi.sorot_aksen {
                tok.aksen_utama
            } else {
                tok.tinta_panel
            };
            cr.set_source_rgb(brd.0, brd.1, brd.2);
            cr.set_line_width(opsi.tebal_garis);
            let _ = cr.stroke();
        }
    });

    let pad_bay = (opsi.jarak_bayangan + 2.0) as i32;
    isi.set_margin_bottom(isi.margin_bottom() + pad_bay);
    isi.set_margin_end(isi.margin_end() + pad_bay);
    kanvas.set_hexpand(true);
    kanvas.set_vexpand(false);
    overlay.set_vexpand(false);
    overlay.set_child(Some(&kanvas));
    overlay.add_overlay(isi);
    overlay.set_measure_overlay(isi, true);
    overlay
}

#[derive(Clone, Copy)]
pub enum GayaOctagon {
    Standar,
    AksenMerah,
    AksenBiru,
    Sekunder,
}

pub fn buat_tombol_segidelapan(
    konteks: &Rc<KonteksApp>,
    simbol: &str,
    gaya: GayaOctagon,
    ukuran: i32,
    aktif: bool,
    tooltip: &str,
) -> gtk::Button {
    let btn = gtk::Button::new();
    btn.add_css_class("btn-transparan");
    btn.set_size_request(ukuran + 3, ukuran + 3);
    btn.set_sensitive(aktif);
    btn.set_tooltip_text(Some(tooltip));

    let ov = gtk::Overlay::new();
    ov.set_size_request(ukuran + 3, ukuran + 3);

    let area = gtk::DrawingArea::new();
    area.set_content_width(ukuran + 3);
    area.set_content_height(ukuran + 3);
    let ctx_c = konteks.clone();
    area.set_draw_func(move |_a, cr, lw, lh| {
        let peng = ctx_c.brankas.muat_pengaturan();
        let tok = token_canvas(apakah_tema_gelap(peng.mode_tema));
        let sz = (lw.min(lh) as f64) - 3.5;
        let potong = (sz * 0.23).clamp(6.0, 12.0);

        if aktif {
            path_segidelapan(cr, 3.0, 3.0, sz, sz, potong);
            cr.set_source_rgb(tok.bayangan_manga.0, tok.bayangan_manga.1, tok.bayangan_manga.2);
            let _ = cr.fill();
        }

        path_segidelapan(cr, 1.0, 1.0, sz, sz, potong);
        let fill = match gaya {
            GayaOctagon::Standar | GayaOctagon::AksenBiru => tok.kartu_utama,
            GayaOctagon::Sekunder => tok.kartu_sekunder,
            GayaOctagon::AksenMerah => tok.aksen_utama,
        };
        cr.set_source_rgb(fill.0, fill.1, fill.2);
        let _ = cr.fill_preserve();

        let brd = if aktif { tok.tinta_panel } else { tok.batas_halus };
        cr.set_source_rgb(brd.0, brd.1, brd.2);
        cr.set_line_width(1.7);
        let _ = cr.stroke();
    });

    let gelap = apakah_tema_gelap(konteks.brankas.muat_pengaturan().mode_tema);
    let lbl = gtk::Label::new(Some(simbol));
    lbl.set_halign(gtk::Align::Center);
    lbl.set_valign(gtk::Align::Center);
    lbl.set_margin_end(2);
    lbl.set_margin_bottom(2);
    let prov = gtk::CssProvider::new();
    let gaya_css = if !aktif {
        "label { font-size: 16px; font-weight: 900; opacity: 0.35; }"
    } else {
        match gaya {
            GayaOctagon::AksenMerah => "label { color: #FFFFFF; font-size: 16px; font-weight: 900; }",
            GayaOctagon::AksenBiru => {
                if gelap {
                    "label { color: #6CA6CD; font-size: 20px; font-weight: 900; }"
                } else {
                    "label { color: #1D4E89; font-size: 20px; font-weight: 900; }"
                }
            }
            _ => {
                if gelap {
                    "label { color: #F5F0E4; font-size: 16px; font-weight: 900; }"
                } else {
                    "label { color: #0B0B0E; font-size: 16px; font-weight: 900; }"
                }
            }
        }
    };
    prov.load_from_string(gaya_css);
    #[allow(deprecated)]
    lbl.style_context()
        .add_provider(&prov, gtk::STYLE_PROVIDER_PRIORITY_USER);

    ov.set_child(Some(&area));
    ov.add_overlay(&lbl);
    ov.set_measure_overlay(&lbl, true);
    btn.set_child(Some(&ov));
    btn
}

#[derive(Clone, Copy)]
pub enum GayaLencana {
    Merah,
    Tinta,
    OutlineMerah,
}

pub fn buat_lencana_miring(
    konteks: &Rc<KonteksApp>,
    teks: &str,
    gaya: GayaLencana,
) -> gtk::Overlay {
    let ov = gtk::Overlay::new();
    let area = gtk::DrawingArea::new();
    area.set_can_target(false);

    let ctx_c = konteks.clone();
    area.set_draw_func(move |_a, cr, lw, lh| {
        let peng = ctx_c.brankas.muat_pengaturan();
        let tok = token_canvas(apakah_tema_gelap(peng.mode_tema));
        let w = (lw as f64 - 2.0).max(12.0);
        let h = (lh as f64 - 2.0).max(10.0);
        path_jajar_genjang(cr, 1.0, 1.0, w, h, 7.0);
        let fill = match gaya {
            GayaLencana::Merah => tok.aksen_utama,
            GayaLencana::Tinta => tok.tinta_panel,
            GayaLencana::OutlineMerah => tok.kartu_utama,
        };
        cr.set_source_rgb(fill.0, fill.1, fill.2);
        let _ = cr.fill_preserve();
        cr.set_source_rgb(tok.tinta_panel.0, tok.tinta_panel.1, tok.tinta_panel.2);
        cr.set_line_width(1.3);
        let _ = cr.stroke();
    });

    let lbl = gtk::Label::new(Some(teks));
    lbl.set_margin_start(12);
    lbl.set_margin_end(12);
    lbl.set_margin_top(4);
    lbl.set_margin_bottom(4);
    let gelap = apakah_tema_gelap(konteks.brankas.muat_pengaturan().mode_tema);
    let prov = gtk::CssProvider::new();
    let css = match gaya {
        GayaLencana::Merah => "label { color: #FFFFFF; font-size: 10px; font-weight: 900; letter-spacing: 0.6px; }",
        GayaLencana::Tinta => {
            if gelap {
                "label { color: #101014; font-size: 11px; font-weight: 900; letter-spacing: 0.5px; }"
            } else {
                "label { color: #FFFCF4; font-size: 11px; font-weight: 900; letter-spacing: 0.5px; }"
            }
        }
        GayaLencana::OutlineMerah => {
            if gelap {
                "label { color: #E63946; font-size: 10px; font-weight: 900; letter-spacing: 0.4px; }"
            } else {
                "label { color: #D62828; font-size: 10px; font-weight: 900; letter-spacing: 0.4px; }"
            }
        }
    };
    prov.load_from_string(css);
    #[allow(deprecated)]
    lbl.style_context()
        .add_provider(&prov, gtk::STYLE_PROVIDER_PRIORITY_USER);

    area.set_hexpand(false);
    area.set_vexpand(false);
    ov.set_vexpand(false);
    ov.set_valign(gtk::Align::Start);
    ov.set_child(Some(&area));
    ov.add_overlay(&lbl);
    ov.set_measure_overlay(&lbl, true);
    ov
}

pub fn buat_gelembung_bicara(
    konteks: &Rc<KonteksApp>,
    isi: &impl IsA<gtk::Widget>,
) -> gtk::Overlay {
    let ov = gtk::Overlay::new();
    let area = gtk::DrawingArea::new();
    area.set_can_target(false);

    let ctx_c = konteks.clone();
    area.set_draw_func(move |_a, cr, lw, lh| {
        let peng = ctx_c.brankas.muat_pengaturan();
        let tok = token_canvas(apakah_tema_gelap(peng.mode_tema));
        let w = (lw as f64 - 4.0).max(20.0);
        let h_badan = (lh as f64 - 7.0).max(12.0);
        let p = 5.0_f64.min(w.min(h_badan) * 0.25);
        let ekor = 5.0;
        let e_mulai = (w * 0.14).max(p + 4.0);
        let e_ujung = (e_mulai - ekor * 0.9).max(3.0);
        let e_akhir = (e_mulai + ekor * 1.4).min(w - p - 4.0);

        // Bayangan
        let draw_poly = |cr: &gtk::cairo::Context, dx: f64, dy: f64| {
            cr.new_path();
            cr.move_to(1.0 + dx + p, 1.0 + dy);
            cr.line_to(1.0 + dx + w - p, 1.0 + dy);
            cr.line_to(1.0 + dx + w, 1.0 + dy + p);
            cr.line_to(1.0 + dx + w, 1.0 + dy + h_badan - p);
            cr.line_to(1.0 + dx + w - p, 1.0 + dy + h_badan);
            cr.line_to(1.0 + dx + e_akhir, 1.0 + dy + h_badan);
            cr.line_to(1.0 + dx + e_ujung, 1.0 + dy + h_badan + ekor);
            cr.line_to(1.0 + dx + e_mulai, 1.0 + dy + h_badan);
            cr.line_to(1.0 + dx + p, 1.0 + dy + h_badan);
            cr.line_to(1.0 + dx, 1.0 + dy + h_badan - p);
            cr.line_to(1.0 + dx, 1.0 + dy + p);
            cr.close_path();
        };

        draw_poly(cr, 2.0, 2.0);
        cr.set_source_rgb(tok.bayangan_manga.0, tok.bayangan_manga.1, tok.bayangan_manga.2);
        let _ = cr.fill();

        draw_poly(cr, 0.0, 0.0);
        cr.set_source_rgb(tok.kartu_utama.0, tok.kartu_utama.1, tok.kartu_utama.2);
        let _ = cr.fill_preserve();
        cr.set_source_rgb(tok.tinta_panel.0, tok.tinta_panel.1, tok.tinta_panel.2);
        cr.set_line_width(1.4);
        let _ = cr.stroke();
    });

    isi.set_margin_start(11);
    isi.set_margin_end(13);
    isi.set_margin_top(4);
    isi.set_margin_bottom(9);
    area.set_hexpand(false);
    area.set_vexpand(false);
    ov.set_vexpand(false);
    ov.set_valign(gtk::Align::Start);
    ov.set_child(Some(&area));
    ov.add_overlay(isi);
    ov.set_measure_overlay(isi, true);
    ov
}

pub fn buat_kontrol_segmen_manga(
    konteks: &Rc<KonteksApp>,
    daftar_label: &[String],
    indeks_aktif: usize,
    on_pilih: Rc<dyn Fn(usize)>,
) -> gtk::Overlay {
    let n = daftar_label.len().max(1);
    let kunci = format!(
        "seg_{n}_{}",
        daftar_label.first().map(|s| s.split(' ').next().unwrap_or("")).unwrap_or("")
    );
    let target_pos = (indeks_aktif.min(n - 1)) as f64;
    let pos_awal = {
        let mut map = konteks.anim_pos_map.borrow_mut();
        *map.entry(kunci.clone()).or_insert(target_pos)
    };
    let pos_anim = Rc::new(RefCell::new(pos_awal));

    let ov_track = gtk::Overlay::new();
    let area_thumb_geser = gtk::DrawingArea::new();
    area_thumb_geser.set_can_target(false);
    area_thumb_geser.set_hexpand(true);
    area_thumb_geser.set_vexpand(false);
    {
        let ctx_c = konteks.clone();
        let pa = pos_anim.clone();
        area_thumb_geser.set_draw_func(move |_a, cr, lw, lh| {
            let p = ctx_c.brankas.muat_pengaturan();
            let tok = token_canvas(apakah_tema_gelap(p.mode_tema));
            let inner_w = (lw as f64 - 8.0).max(20.0);
            let inner_h = (lh as f64 - 8.0).max(16.0);
            let seg_w = inner_w / (n as f64);
            let x = 4.0 + (*pa.borrow()).clamp(0.0, (n - 1) as f64) * seg_w;
            path_jajar_genjang(cr, x + 2.0, 4.0, (seg_w - 4.0).max(12.0), inner_h, 8.0);
            cr.set_source_rgb(tok.tinta_panel.0, tok.tinta_panel.1, tok.tinta_panel.2);
            let _ = cr.fill();
        });
    }

    if (pos_awal - target_pos).abs() > 0.005 {
        let pa = pos_anim.clone();
        let ctx_a = konteks.clone();
        let k_a = kunci.clone();
        let area_a = area_thumb_geser.clone();
        glib::timeout_add_local(Duration::from_millis(16), move || {
            let mut cur = *pa.borrow();
            let diff = target_pos - cur;
            if diff.abs() < 0.006 {
                *pa.borrow_mut() = target_pos;
                ctx_a.anim_pos_map.borrow_mut().insert(k_a.clone(), target_pos);
                area_a.queue_draw();
                glib::ControlFlow::Break
            } else {
                cur += diff * 0.30;
                *pa.borrow_mut() = cur;
                ctx_a.anim_pos_map.borrow_mut().insert(k_a.clone(), cur);
                area_a.queue_draw();
                glib::ControlFlow::Continue
            }
        });
    }

    let baris = gtk::Box::new(gtk::Orientation::Horizontal, 4);
    baris.set_homogeneous(true);
    baris.set_margin_start(5);
    baris.set_margin_end(5);
    baris.set_margin_top(4);
    baris.set_margin_bottom(4);

    let gelap = apakah_tema_gelap(konteks.brankas.muat_pengaturan().mode_tema);

    for (idx, label) in daftar_label.iter().enumerate() {
        let aktif = idx == indeks_aktif;
        let btn = gtk::Button::new();
        btn.add_css_class("btn-transparan");
        btn.set_hexpand(true);
        let teks = label.to_uppercase();
        let lbl = gtk::Label::new(Some(&teks));
        lbl.set_halign(gtk::Align::Center);
        lbl.set_valign(gtk::Align::Center);
        lbl.set_margin_top(7);
        lbl.set_margin_bottom(7);
        lbl.set_margin_start(8);
        lbl.set_margin_end(8);
        let prov = gtk::CssProvider::new();
        let css = if aktif {
            if gelap {
                "label { color: #101014; font-size: 12px; font-weight: 900; letter-spacing: 0.4px; }"
            } else {
                "label { color: #FFFCF4; font-size: 12px; font-weight: 900; letter-spacing: 0.4px; }"
            }
        } else if gelap {
            "label { color: #F5F0E4; font-size: 12px; font-weight: 700; letter-spacing: 0.4px; }"
        } else {
            "label { color: #0B0B0E; font-size: 12px; font-weight: 700; letter-spacing: 0.4px; }"
        };
        prov.load_from_string(css);
        #[allow(deprecated)]
        lbl.style_context()
            .add_provider(&prov, gtk::STYLE_PROVIDER_PRIORITY_USER);
        btn.set_child(Some(&lbl));

        let cb = on_pilih.clone();
        btn.connect_clicked(move |_| cb(idx));
        baris.append(&btn);
    }

    ov_track.set_child(Some(&area_thumb_geser));
    ov_track.add_overlay(&baris);
    ov_track.set_measure_overlay(&baris, true);

    bungkus_panel_koma(
        konteks,
        &ov_track,
        OpsiPanelKoma {
            potong_kanan_atas: 10.0,
            potong_kiri_bawah: 10.0,
            potong_lain: 0.0,
            jarak_bayangan: 3.0,
            tebal_garis: 1.8,
            latar_sekunder: true,
            halftone_pojok: false,
            ..Default::default()
        },
    )
}

pub fn buat_widget_avatar_berstatus(
    akun: &AkunMuse,
    resource: Option<&InfoResourceMuse>,
    ukuran: i32,
    aktif_ram: bool,
    bingkai_putih: bool,
) -> gtk::Overlay {
    let ov = gtk::Overlay::new();
    ov.set_size_request(ukuran, ukuran);
    ov.set_halign(gtk::Align::Center);
    ov.set_valign(gtk::Align::Center);

    let path_lokal = resource
        .map(|r| r.path_avatar_lokal.as_str())
        .unwrap_or("")
        .trim();

    let pixbuf_opt = if !path_lokal.is_empty() && Path::new(path_lokal).exists() {
        Pixbuf::from_file(path_lokal).ok().and_then(|pb| {
            let src_w = pb.width().max(1) as f64;
            let src_h = pb.height().max(1) as f64;
            let skala = (ukuran as f64) / src_w.min(src_h);
            let dst_w = (src_w * skala).round() as i32;
            let dst_h = (src_h * skala).round() as i32;
            pb.scale_simple(dst_w.max(ukuran), dst_h.max(ukuran), gtk::gdk_pixbuf::InterpType::Bilinear)
        })
    } else {
        None
    };

    let inisial = inisial_akun(&akun.alias);
    let (r, g, b) = akun.warna_penanda.rgb();
    let area = gtk::DrawingArea::new();
    area.set_content_width(ukuran);
    area.set_content_height(ukuran);
    area.set_draw_func(move |_area, cr, w, h| {
        let cx = w as f64 / 2.0;
        let cy = h as f64 / 2.0;
        let rad = (w.min(h) as f64 / 2.0) - 2.0;

        cr.save().ok();
        cr.arc(cx, cy, rad, 0.0, TAU);
        cr.clip();

        if let Some(ref pb) = pixbuf_opt {
            let ox = cx - (pb.width() as f64) / 2.0;
            let oy = cy - (pb.height() as f64) / 2.0;
            cr.set_source_pixbuf(pb, ox, oy);
            let _ = cr.paint();
        } else {
            cr.set_source_rgb(r, g, b);
            let _ = cr.paint();
            cr.set_source_rgb(1.0, 1.0, 1.0);
            cr.select_font_face("Sans", gtk::cairo::FontSlant::Normal, gtk::cairo::FontWeight::Bold);
            cr.set_font_size((ukuran as f64 * 0.36).max(11.0));
            if let Ok(ext) = cr.text_extents(&inisial) {
                let tx = cx - (ext.width() / 2.0 + ext.x_bearing());
                let ty = cy - (ext.height() / 2.0 + ext.y_bearing());
                cr.move_to(tx, ty);
                let _ = cr.show_text(&inisial);
            }
        }
        cr.restore().ok();

        cr.arc(cx, cy, rad, 0.0, TAU);
        cr.set_line_width(1.9);
        if bingkai_putih {
            cr.set_source_rgba(1.0, 1.0, 1.0, 0.82);
        } else {
            cr.set_source_rgb(0.05, 0.05, 0.06);
        }
        let _ = cr.stroke();
    });

    ov.set_child(Some(&area));

    if aktif_ram {
        let dot = gtk::DrawingArea::new();
        dot.set_content_width(13);
        dot.set_content_height(13);
        dot.set_halign(gtk::Align::End);
        dot.set_valign(gtk::Align::End);
        dot.set_draw_func(|_a, cr, _, _| {
            cr.arc(6.5, 6.5, 6.0, 0.0, TAU);
            cr.set_source_rgb(1.0, 0.99, 0.96);
            let _ = cr.fill();
            cr.arc(6.5, 6.5, 4.2, 0.0, TAU);
            cr.set_source_rgb(0.106, 0.420, 0.227);
            let _ = cr.fill();
        });
        ov.add_overlay(&dot);
    }

    ov
}

pub fn buat_widget_avatar(
    akun: &AkunMuse,
    resource: Option<&InfoResourceMuse>,
    ukuran: i32,
) -> gtk::Overlay {
    buat_widget_avatar_berstatus(akun, resource, ukuran, false, false)
}

pub fn format_durasi_singkat(dibuka_pada_millis: i64) -> String {
    if dibuka_pada_millis <= 0 {
        return "Baru".to_string();
    }
    let sekarang = SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map(|d| d.as_millis() as i64)
        .unwrap_or(0);
    let selisih_detik = ((sekarang - dibuka_pada_millis).max(0)) / 1000;
    if selisih_detik < 60 {
        format!("{selisih_detik}d")
    } else if selisih_detik < 3600 {
        format!("{}m", selisih_detik / 60)
    } else {
        format!("{}j {}m", selisih_detik / 3600, (selisih_detik % 3600) / 60)
    }
}

pub fn waktu_relatif_terakhir(ts_millis: i64) -> String {
    if ts_millis <= 0 {
        return "Belum pernah dibuka".to_string();
    }
    let dt = chrono::DateTime::from_timestamp_millis(ts_millis)
        .map(|utc| utc.with_timezone(&chrono::Local));
    match dt {
        Some(local) => local.format("%d %b, %H:%M").to_string(),
        None => "-".to_string(),
    }
}

pub fn label_ringkas_proxy(proxy: &KonfigurasiProxy) -> String {
    match proxy.jenis {
        JenisProxy::TanpaProxy => "Direct".to_string(),
        JenisProxy::Http => format!("HTTP {}:{}", proxy.host, proxy.port),
        JenisProxy::Socks5 => format!("SOCKS5 {}:{}", proxy.host, proxy.port),
    }
}

pub fn tampilkan_dialog_akun(konteks: &Rc<KonteksApp>, akun_lama: Option<AkunMuse>) {
    let adalah_edit = akun_lama.is_some();
    let draf = akun_lama.unwrap_or_else(|| AkunMuse {
        id: uuid::Uuid::new_v4().to_string(),
        url_awal: URL_BAWAAN_MUSE.to_string(),
        ..AkunMuse::default()
    });

    let dialog = gtk::Window::builder()
        .title(if adalah_edit {
            "Ubah Profil Akun Muse"
        } else {
            "Tambah Akun Muse"
        })
        .transient_for(&konteks.window)
        .modal(true)
        .default_width(640)
        .default_height(720)
        .build();
    dialog.add_css_class("latar-utama");

    let gulir = gtk::ScrolledWindow::builder()
        .hscrollbar_policy(gtk::PolicyType::Never)
        .vexpand(true)
        .build();

    let akar = gtk::Box::new(gtk::Orientation::Vertical, 14);
    akar.set_margin_top(16);
    akar.set_margin_bottom(16);
    akar.set_margin_start(16);
    akar.set_margin_end(16);

    let lencana = buat_lencana_miring(
        konteks,
        if adalah_edit {
            "PROFIL AKUN // EDIT"
        } else {
            "PROFIL AKUN // BARU"
        },
        GayaLencana::Merah,
    );
    lencana.set_halign(gtk::Align::Start);
    akar.append(&lencana);

    // Bagian Identitas
    let kartu_id = gtk::Box::new(gtk::Orientation::Vertical, 8);
    kartu_id.set_margin_top(14);
    kartu_id.set_margin_bottom(14);
    kartu_id.set_margin_start(14);
    kartu_id.set_margin_end(14);
    kartu_id.append(&buat_label("Identitas Akun", &["subjudul-bagian"]));

    let entry_alias = gtk::Entry::builder()
        .placeholder_text("Nama Alias (mis. Muse 1 / Tim Riset)")
        .text(&draf.alias)
        .build();
    let entry_email = gtk::Entry::builder()
        .placeholder_text("Email / Catatan Identifier Akun")
        .text(&draf.email)
        .build();
    let entry_url = gtk::Entry::builder()
        .placeholder_text("https://muse.ai")
        .text(if draf.url_awal.trim().is_empty() {
            URL_BAWAAN_MUSE
        } else {
            &draf.url_awal
        })
        .build();
    let entry_catatan = gtk::Entry::builder()
        .placeholder_text("Catatan opsional")
        .text(&draf.catatan)
        .build();

    kartu_id.append(&buat_label("Alias", &["teks-sekunder"]));
    kartu_id.append(&entry_alias);
    kartu_id.append(&buat_label("Email Akun", &["teks-sekunder"]));
    kartu_id.append(&entry_email);
    kartu_id.append(&buat_label("URL Awal", &["teks-sekunder"]));
    kartu_id.append(&entry_url);
    kartu_id.append(&buat_label("Catatan", &["teks-sekunder"]));
    kartu_id.append(&entry_catatan);

    kartu_id.append(&buat_label("Warna Kartu Penanda", &["teks-sekunder"]));
    let warna_terpilih = Rc::new(RefCell::new(draf.warna_penanda));
    let baris_warna = gtk::Box::new(gtk::Orientation::Horizontal, 6);
    let tombol_warna: Rc<RefCell<Vec<(WarnaPenandaAkun, gtk::Button)>>> =
        Rc::new(RefCell::new(Vec::new()));

    for warna in WarnaPenandaAkun::semua() {
        let btn = gtk::Button::with_label(warna.label());
        let prov = gtk::CssProvider::new();
        let sedang_ini = *warna == draf.warna_penanda;
        let gaya_border = if sedang_ini {
            "2.5px solid #D62828"
        } else {
            "1.5px solid #0B0B0E"
        };
        prov.load_from_string(&format!(
            "button {{ background-color: {}; background-image: none; color: #FFFFFF; border: {gaya_border}; border-radius: 4px; padding: 4px 8px; font-size: 11px; font-weight: 800; }}",
            warna.hex()
        ));
        #[allow(deprecated)]
        btn.style_context()
            .add_provider(&prov, gtk::STYLE_PROVIDER_PRIORITY_USER);
        tombol_warna.borrow_mut().push((*warna, btn.clone()));
        baris_warna.append(&btn);
    }

    for (w, btn) in tombol_warna.borrow().iter() {
        let warna_target = *w;
        let warna_state = warna_terpilih.clone();
        let semua_btn = tombol_warna.clone();
        btn.connect_clicked(move |_| {
            *warna_state.borrow_mut() = warna_target;
            for (cand, b) in semua_btn.borrow().iter() {
                let prov = gtk::CssProvider::new();
                let brd = if *cand == warna_target {
                    "2.5px solid #D62828"
                } else {
                    "1.5px solid #0B0B0E"
                };
                prov.load_from_string(&format!(
                    "button {{ background-color: {}; background-image: none; color: #FFFFFF; border: {brd}; border-radius: 4px; padding: 4px 8px; font-size: 11px; font-weight: 800; }}",
                    cand.hex()
                ));
                #[allow(deprecated)]
                b.style_context()
                    .add_provider(&prov, gtk::STYLE_PROVIDER_PRIORITY_USER);
            }
        });
    }
    kartu_id.append(&baris_warna);
    akar.append(&bungkus_panel_koma(konteks, &kartu_id, OpsiPanelKoma::default()));

    // Bagian Perilaku & Kantor
    let kartu_peran = gtk::Box::new(gtk::Orientation::Vertical, 8);
    kartu_peran.set_margin_top(14);
    kartu_peran.set_margin_bottom(14);
    kartu_peran.set_margin_start(14);
    kartu_peran.set_margin_end(14);
    kartu_peran.append(&buat_label("Peramban, Auto-Approve & Kantor", &["subjudul-bagian"]));

    let baris_combo = gtk::Box::new(gtk::Orientation::Horizontal, 10);
    baris_combo.set_homogeneous(true);

    let daftar_peramban = [ModePeramban::Desktop, ModePeramban::Mobile];
    let list_peramban_str: Vec<&str> = daftar_peramban.iter().map(|m| m.label()).collect();
    let dd_peramban = gtk::DropDown::from_strings(&list_peramban_str);
    dd_peramban.set_selected(match draf.mode_peramban {
        ModePeramban::Desktop => 0,
        ModePeramban::Mobile => 1,
    });

    let daftar_approve = [
        ModeAutoApprove::Mati,
        ModeAutoApprove::Terfilter,
        ModeAutoApprove::Penuh,
    ];
    let list_approve_str: Vec<&str> = daftar_approve.iter().map(|m| m.label()).collect();
    let dd_approve = gtk::DropDown::from_strings(&list_approve_str);
    dd_approve.set_selected(match draf.mode_auto_approve {
        ModeAutoApprove::Mati => 0,
        ModeAutoApprove::Terfilter => 1,
        ModeAutoApprove::Penuh => 2,
    });

    let kol_mode = gtk::Box::new(gtk::Orientation::Vertical, 4);
    kol_mode.append(&buat_label("Mode Peramban", &["teks-sekunder"]));
    kol_mode.append(&dd_peramban);
    let kol_app = gtk::Box::new(gtk::Orientation::Vertical, 4);
    kol_app.append(&buat_label("Auto-Approve Bawaan", &["teks-sekunder"]));
    kol_app.append(&dd_approve);
    baris_combo.append(&kol_mode);
    baris_combo.append(&kol_app);
    kartu_peran.append(&baris_combo);

    let semua_peran = PeranKantor::semua();
    let list_peran_str: Vec<&str> = semua_peran.iter().map(|p| p.label()).collect();
    let dd_peran = gtk::DropDown::from_strings(&list_peran_str);
    let idx_peran = semua_peran
        .iter()
        .position(|p| *p == draf.peran_kantor)
        .unwrap_or(4);
    dd_peran.set_selected(idx_peran as u32);
    let entry_keahlian = gtk::Entry::builder()
        .placeholder_text("Keahlian Khusus (mis. Riset Fakta, Copywriting, Rust QA)")
        .text(&draf.keahlian_kantor)
        .build();

    kartu_peran.append(&buat_label("Peran di Kantor Muse", &["teks-sekunder"]));
    kartu_peran.append(&dd_peran);
    kartu_peran.append(&buat_label("Keahlian Khusus Kantor", &["teks-sekunder"]));
    kartu_peran.append(&entry_keahlian);
    akar.append(&bungkus_panel_koma(konteks, &kartu_peran, OpsiPanelKoma::default()));

    // Bagian Proxy Terisolasi
    let kartu_proxy = gtk::Box::new(gtk::Orientation::Vertical, 8);
    kartu_proxy.set_margin_top(14);
    kartu_proxy.set_margin_bottom(14);
    kartu_proxy.set_margin_start(14);
    kartu_proxy.set_margin_end(14);
    kartu_proxy.append(&buat_label("Proxy Terisolasi (Per Sesi WebKit)", &["subjudul-bagian"]));

    let daftar_jenis = [JenisProxy::TanpaProxy, JenisProxy::Http, JenisProxy::Socks5];
    let list_jenis_str: Vec<&str> = daftar_jenis.iter().map(|j| j.label()).collect();
    let dd_jenis = gtk::DropDown::from_strings(&list_jenis_str);
    dd_jenis.set_selected(match draf.proxy.jenis {
        JenisProxy::TanpaProxy => 0,
        JenisProxy::Http => 1,
        JenisProxy::Socks5 => 2,
    });

    let baris_hp = gtk::Box::new(gtk::Orientation::Horizontal, 8);
    let entry_host = gtk::Entry::builder()
        .placeholder_text("Host / IP (mis. 127.0.0.1)")
        .text(&draf.proxy.host)
        .hexpand(true)
        .build();
    let entry_port = gtk::Entry::builder()
        .placeholder_text("Port (mis. 8080)")
        .text(if draf.proxy.port > 0 {
            draf.proxy.port.to_string()
        } else {
            String::new()
        })
        .width_chars(8)
        .build();
    baris_hp.append(&entry_host);
    baris_hp.append(&entry_port);

    let baris_auth = gtk::Box::new(gtk::Orientation::Horizontal, 8);
    baris_auth.set_homogeneous(true);
    let entry_user_proxy = gtk::Entry::builder()
        .placeholder_text("Username proxy (opsional)")
        .text(&draf.proxy.nama_pengguna)
        .build();
    let entry_pass_proxy = gtk::PasswordEntry::builder()
        .placeholder_text("Password proxy (opsional)")
        .show_peek_icon(true)
        .build();
    entry_pass_proxy.set_text(&draf.proxy.kata_sandi);
    baris_auth.append(&entry_user_proxy);
    baris_auth.append(&entry_pass_proxy);

    let baris_uji = gtk::Box::new(gtk::Orientation::Horizontal, 8);
    let btn_uji_proxy = gtk::Button::with_label("Uji Koneksi Proxy");
    btn_uji_proxy.add_css_class("btn-sekunder");
    let lbl_hasil_uji = buat_label("Belum diuji", &["teks-sekunder"]);
    lbl_hasil_uji.set_hexpand(true);
    baris_uji.append(&btn_uji_proxy);
    baris_uji.append(&lbl_hasil_uji);

    {
        let dd_j = dd_jenis.clone();
        let e_h = entry_host.clone();
        let e_p = entry_port.clone();
        let e_u = entry_user_proxy.clone();
        let e_pw = entry_pass_proxy.clone();
        let lbl_res = lbl_hasil_uji.clone();
        btn_uji_proxy.connect_clicked(move |btn| {
            let jenis = daftar_jenis
                .get(dd_j.selected() as usize)
                .copied()
                .unwrap_or(JenisProxy::TanpaProxy);
            let port = e_p.text().trim().parse::<u16>().unwrap_or(0);
            let cfg = KonfigurasiProxy {
                jenis,
                host: e_h.text().trim().to_string(),
                port,
                nama_pengguna: e_u.text().trim().to_string(),
                kata_sandi: e_pw.text().to_string(),
            };
            btn.set_sensitive(false);
            lbl_res.set_text("Menguji jalur proxy ke api.ipify.org...");
            let (tx, rx) = mpsc::channel();
            std::thread::spawn(move || {
                let res = jaringan::uji_koneksi_proxy(&cfg);
                let _ = tx.send(res);
            });
            let btn_c = btn.clone();
            let lbl_c = lbl_res.clone();
            glib::timeout_add_local(Duration::from_millis(60), move || match rx.try_recv() {
                Ok(Ok((ms, ip))) => {
                    btn_c.set_sensitive(true);
                    lbl_c.remove_css_class("teks-merah");
                    lbl_c.add_css_class("teks-hijau");
                    lbl_c.set_text(&format!("Tersambung ({ms} ms) - IP Keluar: {ip}"));
                    glib::ControlFlow::Break
                }
                Ok(Err(err)) => {
                    btn_c.set_sensitive(true);
                    lbl_c.remove_css_class("teks-hijau");
                    lbl_c.add_css_class("teks-merah");
                    lbl_c.set_text(&format!("Gagal: {err}"));
                    glib::ControlFlow::Break
                }
                Err(mpsc::TryRecvError::Empty) => glib::ControlFlow::Continue,
                Err(mpsc::TryRecvError::Disconnected) => {
                    btn_c.set_sensitive(true);
                    glib::ControlFlow::Break
                }
            });
        });
    }

    kartu_proxy.append(&buat_label("Jenis Proxy", &["teks-sekunder"]));
    kartu_proxy.append(&dd_jenis);
    kartu_proxy.append(&buat_label("Host & Port", &["teks-sekunder"]));
    kartu_proxy.append(&baris_hp);
    kartu_proxy.append(&baris_auth);
    kartu_proxy.append(&baris_uji);
    akar.append(&bungkus_panel_koma(konteks, &kartu_proxy, OpsiPanelKoma::default()));

    // Bagian Import Cookie
    let kartu_cookie = gtk::Box::new(gtk::Orientation::Vertical, 8);
    kartu_cookie.set_margin_top(14);
    kartu_cookie.set_margin_bottom(14);
    kartu_cookie.set_margin_start(14);
    kartu_cookie.set_margin_end(14);
    kartu_cookie.append(&buat_label("Import Cookie Sesi (JSON / Netscape / Header)", &["subjudul-bagian"]));

    let buffer_cookie = gtk::TextBuffer::new(None);
    buffer_cookie.set_text(&draf.cookie_sesi_mentah);
    let tv_cookie = gtk::TextView::with_buffer(&buffer_cookie);
    tv_cookie.set_wrap_mode(gtk::WrapMode::WordChar);
    tv_cookie.set_size_request(-1, 110);
    let scroll_cookie = gtk::ScrolledWindow::builder()
        .min_content_height(110)
        .max_content_height(160)
        .child(&tv_cookie)
        .build();

    let ringkasan_awal = pengurai::urai_cookie_mentah(&draf.cookie_sesi_mentah).len();
    let lbl_info_cookie = buat_label(
        &format!("{ringkasan_awal} cookie valid terurai dari teks."),
        &["teks-sekunder"],
    );
    {
        let lbl_c = lbl_info_cookie.clone();
        buffer_cookie.connect_changed(move |buf| {
            let teks = buf.text(&buf.start_iter(), &buf.end_iter(), false);
            let n = pengurai::urai_cookie_mentah(&teks).len();
            lbl_c.set_text(&format!("{n} cookie valid terurai dari teks."));
        });
    }

    let btn_hapus_cookie = gtk::Button::with_label("Kosongkan Teks Cookie");
    btn_hapus_cookie.add_css_class("btn-sekunder");
    {
        let buf = buffer_cookie.clone();
        btn_hapus_cookie.connect_clicked(move |_| buf.set_text(""));
    }

    kartu_cookie.append(&scroll_cookie);
    let baris_info_cookie = gtk::Box::new(gtk::Orientation::Horizontal, 8);
    lbl_info_cookie.set_hexpand(true);
    baris_info_cookie.append(&lbl_info_cookie);
    baris_info_cookie.append(&btn_hapus_cookie);
    kartu_cookie.append(&baris_info_cookie);
    akar.append(&bungkus_panel_koma(konteks, &kartu_cookie, OpsiPanelKoma::default()));

    // Tombol Aksi Modal
    let baris_tombol = gtk::Box::new(gtk::Orientation::Horizontal, 10);
    baris_tombol.set_halign(gtk::Align::End);
    let btn_batal = gtk::Button::with_label("Batal");
    btn_batal.add_css_class("btn-sekunder");
    let btn_simpan = gtk::Button::with_label(if adalah_edit {
        "SIMPAN PERUBAHAN"
    } else {
        "SIMPAN AKUN"
    });
    btn_simpan.add_css_class("btn-utama");
    baris_tombol.append(&btn_batal);
    baris_tombol.append(&btn_simpan);
    akar.append(&baris_tombol);

    gulir.set_child(Some(&akar));
    dialog.set_child(Some(&gulir));

    {
        let dlg = dialog.clone();
        btn_batal.connect_clicked(move |_| dlg.close());
    }

    {
        let ctx = konteks.clone();
        let dlg = dialog.clone();
        let draf_id = draf.id.clone();
        let cookie_lama = draf.cookie_sesi_mentah.clone();
        let cookie_versi_lama = draf.cookie_sesi_versi;
        let dibuat_lama = draf.dibuat_pada_millis;
        let dibuka_lama = draf.terakhir_dibuka_millis;
        let jumlah_lama = draf.jumlah_dibuka;

        btn_simpan.connect_clicked(move |_| {
            let alias = entry_alias.text().trim().to_string();
            if alias.is_empty() {
                ctx.tampilkan_toast("Nama alias akun tidak boleh kosong");
                return;
            }
            let cookie_baru = buffer_cookie
                .text(&buffer_cookie.start_iter(), &buffer_cookie.end_iter(), false)
                .trim()
                .to_string();
            let cookie_berubah = cookie_baru != cookie_lama.trim();
            let versi_baru = if cookie_baru.is_empty() {
                cookie_versi_lama
            } else if cookie_berubah || cookie_versi_lama == 0 {
                cookie_versi_lama + 1
            } else {
                cookie_versi_lama
            };

            let jenis = daftar_jenis
                .get(dd_jenis.selected() as usize)
                .copied()
                .unwrap_or(JenisProxy::TanpaProxy);
            let port = entry_port.text().trim().parse::<u16>().unwrap_or(0);
            let sekarang = SystemTime::now()
                .duration_since(UNIX_EPOCH)
                .map(|d| d.as_millis() as i64)
                .unwrap_or(0);

            let akun = AkunMuse {
                id: draf_id.clone(),
                alias,
                email: entry_email.text().trim().to_string(),
                warna_penanda: *warna_terpilih.borrow(),
                catatan: entry_catatan.text().trim().to_string(),
                url_awal: pengurai::normalisasi_url_awal(&entry_url.text()),
                mode_peramban: daftar_peramban
                    .get(dd_peramban.selected() as usize)
                    .copied()
                    .unwrap_or(ModePeramban::Desktop),
                mode_auto_approve: daftar_approve
                    .get(dd_approve.selected() as usize)
                    .copied()
                    .unwrap_or(ModeAutoApprove::Mati),
                peran_kantor: semua_peran
                    .get(dd_peran.selected() as usize)
                    .copied()
                    .unwrap_or(PeranKantor::Umum),
                keahlian_kantor: entry_keahlian.text().trim().to_string(),
                proxy: KonfigurasiProxy {
                    jenis,
                    host: entry_host.text().trim().to_string(),
                    port,
                    nama_pengguna: entry_user_proxy.text().trim().to_string(),
                    kata_sandi: entry_pass_proxy.text().to_string(),
                },
                cookie_sesi_mentah: cookie_baru,
                cookie_sesi_versi: versi_baru,
                dibuat_pada_millis: if dibuat_lama > 0 { dibuat_lama } else { sekarang },
                terakhir_dibuka_millis: dibuka_lama,
                jumlah_dibuka: jumlah_lama,
            };

            if let Err(err) = ctx.brankas.simpan_atau_perbarui_akun(akun) {
                ctx.tampilkan_toast(&format!("Gagal menyimpan akun: {err}"));
                return;
            }
            ctx.tampilkan_toast("Profil akun disimpan");
            ctx.segarkan_semua();
            dlg.close();
        });
    }

    dialog.present();
}
