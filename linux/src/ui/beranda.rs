use std::cell::RefCell;
use std::collections::HashMap;
use std::f64::consts::TAU;
use std::rc::Rc;
use std::sync::mpsc;
use std::time::Duration;

use gtk::glib;
use gtk::prelude::*;

use crate::data::jaringan;
use crate::inti::format_kuota::ringkasan_token_ekstra;
use crate::inti::model::{AkunMuse, InfoResourceMuse, ModeAutoApprove, StatusSesiAktif};
use crate::tema::{apakah_tema_gelap, token_canvas};
use crate::ui::komponen::{
    bersihkan_kotak, buat_gelembung_bicara, buat_kontrol_segmen_manga, buat_label,
    buat_lencana_miring, buat_tombol_segidelapan, buat_widget_avatar_berstatus,
    bungkus_panel_koma, label_ringkas_proxy, GayaLencana, GayaOctagon, KonteksApp, OpsiPanelKoma,
};

#[derive(Clone, Copy, PartialEq, Eq)]
enum FilterAkun {
    Semua,
    Aktif,
    Baru,
}

impl FilterAkun {
    fn semua() -> [FilterAkun; 3] {
        [Self::Semua, Self::Aktif, Self::Baru]
    }
}

pub struct HalamanBeranda {
    pub widget: gtk::Box,
    konteks: Rc<KonteksApp>,
    filter_sekarang: Rc<RefCell<FilterAkun>>,
    indeks_fokus: Rc<RefCell<usize>>,
    status_ping: Rc<RefCell<Option<i64>>>,
    sedang_cek_ping: Rc<RefCell<bool>>,
    wadah_gelembung_ping: gtk::Box,
    wadah_segmen: gtk::Box,
    kotak_fokus: gtk::Box,
    wadah_header_grid: gtk::Box,
    grid_kartu: gtk::Grid,
}

impl HalamanBeranda {
    pub fn baru(konteks: &Rc<KonteksApp>) -> Rc<Self> {
        let widget = gtk::Box::new(gtk::Orientation::Vertical, 0);

        let scroll = gtk::ScrolledWindow::builder()
            .hscrollbar_policy(gtk::PolicyType::Never)
            .vexpand(true)
            .build();

        let pembungkus_tengah = gtk::Box::new(gtk::Orientation::Vertical, 18);
        pembungkus_tengah.set_halign(gtk::Align::Center);
        pembungkus_tengah.set_size_request(860, -1);
        pembungkus_tengah.set_margin_top(18);
        pembungkus_tengah.set_margin_bottom(108);
        pembungkus_tengah.set_margin_start(20);
        pembungkus_tengah.set_margin_end(20);

        // Header Gaya Manga Editorial (`HeaderBerandaIos`)
        let header = gtk::Box::new(gtk::Orientation::Horizontal, 12);
        let kol_kiri = gtk::Box::new(gtk::Orientation::Vertical, 4);
        kol_kiri.set_hexpand(true);

        let badge_edisi = buat_lencana_miring(konteks, "月刊 MANGA EDITION", GayaLencana::Merah);
        badge_edisi.set_halign(gtk::Align::Start);
        let judul = buat_label("SkyMuse Management", &["judul-halaman"]);
        let wadah_gelembung_ping = gtk::Box::new(gtk::Orientation::Horizontal, 0);
        wadah_gelembung_ping.set_halign(gtk::Align::Start);

        kol_kiri.append(&badge_edisi);
        kol_kiri.append(&judul);
        kol_kiri.append(&wadah_gelembung_ping);

        let tombol_kanan = gtk::Box::new(gtk::Orientation::Horizontal, 10);
        tombol_kanan.set_valign(gtk::Align::Center);
        let btn_refresh = buat_tombol_segidelapan(
            konteks,
            "↻",
            GayaOctagon::Standar,
            44,
            true,
            "Segarkan status sesi dan ping",
        );
        let btn_tambah = buat_tombol_segidelapan(
            konteks,
            "+",
            GayaOctagon::AksenBiru,
            44,
            true,
            "Tambah akun baru",
        );
        tombol_kanan.append(&btn_refresh);
        tombol_kanan.append(&btn_tambah);

        header.append(&kol_kiri);
        header.append(&tombol_kanan);
        pembungkus_tengah.append(&header);

        // Kontrol Segmen Filter (`KontrolSegmenIos`)
        let wadah_segmen = gtk::Box::new(gtk::Orientation::Vertical, 0);
        pembungkus_tengah.append(&wadah_segmen);

        // Focus Card Deck
        let kotak_fokus = gtk::Box::new(gtk::Orientation::Vertical, 12);
        pembungkus_tengah.append(&kotak_fokus);

        // Header Seksi Semua Kartu + Grid 2 Kolom
        let wadah_header_grid = gtk::Box::new(gtk::Orientation::Horizontal, 8);
        pembungkus_tengah.append(&wadah_header_grid);

        let grid_kartu = gtk::Grid::builder()
            .column_spacing(14)
            .row_spacing(14)
            .column_homogeneous(true)
            .build();
        pembungkus_tengah.append(&grid_kartu);

        scroll.set_child(Some(&pembungkus_tengah));
        widget.append(&scroll);

        let halaman = Rc::new(Self {
            widget,
            konteks: konteks.clone(),
            filter_sekarang: Rc::new(RefCell::new(FilterAkun::Semua)),
            indeks_fokus: Rc::new(RefCell::new(0)),
            status_ping: Rc::new(RefCell::new(None)),
            sedang_cek_ping: Rc::new(RefCell::new(true)),
            wadah_gelembung_ping,
            wadah_segmen,
            kotak_fokus,
            wadah_header_grid,
            grid_kartu,
        });

        {
            let ctx = konteks.clone();
            btn_tambah.connect_clicked(move |_| ctx.buka_dialog_akun(None));
        }
        {
            let hal = halaman.clone();
            btn_refresh.connect_clicked(move |_| {
                hal.perbarui_ping();
                hal.konteks.segarkan_semua();
            });
        }

        halaman.perbarui_ping();
        halaman.segarkan();
        halaman
    }

    pub fn perbarui_ping(self: &Rc<Self>) {
        *self.sedang_cek_ping.borrow_mut() = true;
        self.render_gelembung_ping();

        let (tx, rx) = mpsc::channel();
        std::thread::spawn(move || {
            let ms = jaringan::ukur_ping_muse_ms();
            let _ = tx.send(ms);
        });

        let hal = self.clone();
        glib::timeout_add_local(Duration::from_millis(60), move || match rx.try_recv() {
            Ok(ms_opt) => {
                *hal.sedang_cek_ping.borrow_mut() = false;
                *hal.status_ping.borrow_mut() = ms_opt;
                hal.render_gelembung_ping();
                glib::ControlFlow::Break
            }
            Err(mpsc::TryRecvError::Empty) => glib::ControlFlow::Continue,
            Err(mpsc::TryRecvError::Disconnected) => {
                *hal.sedang_cek_ping.borrow_mut() = false;
                hal.render_gelembung_ping();
                glib::ControlFlow::Break
            }
        });
    }

    fn render_gelembung_ping(&self) {
        bersihkan_kotak(&self.wadah_gelembung_ping);
        let sedang = *self.sedang_cek_ping.borrow();
        let ping_opt = *self.status_ping.borrow();

        let (teks, col_dot, col_teks) = if sedang && ping_opt.is_none() {
            (
                "SINKRONISASI...".to_string(),
                (0.11, 0.31, 0.54),
                "teks-utama",
            )
        } else if let Some(ms) = ping_opt {
            (
                format!("ONLINE • {ms} MS"),
                (0.106, 0.420, 0.227),
                "teks-utama",
            )
        } else {
            (
                "OFFLINE • muse.ai".to_string(),
                (0.706, 0.325, 0.035),
                "teks-merah",
            )
        };

        let baris = gtk::Box::new(gtk::Orientation::Horizontal, 6);
        let dot = gtk::DrawingArea::new();
        dot.set_content_width(8);
        dot.set_content_height(8);
        dot.set_valign(gtk::Align::Center);
        dot.set_draw_func(move |_a, cr, _, _| {
            cr.arc(4.0, 4.0, 3.6, 0.0, TAU);
            cr.set_source_rgb(col_dot.0, col_dot.1, col_dot.2);
            let _ = cr.fill();
        });

        let lbl = gtk::Label::new(Some(&teks));
        lbl.add_css_class(col_teks);
        let prov = gtk::CssProvider::new();
        prov.load_from_string("label { font-size: 10.5px; font-weight: 900; letter-spacing: 0.4px; }");
        #[allow(deprecated)]
        lbl.style_context()
            .add_provider(&prov, gtk::STYLE_PROVIDER_PRIORITY_USER);

        baris.append(&dot);
        baris.append(&lbl);
        self.wadah_gelembung_ping
            .append(&buat_gelembung_bicara(&self.konteks, &baris));
    }

    pub fn segarkan(self: &Rc<Self>) {
        self.render_gelembung_ping();
        let semua_akun = self.konteks.brankas.muat_semua_akun();
        let semua_res = self.konteks.brankas.muat_semua_resource();
        let sesi_aktif = self.konteks.pengelola_sesi.status_semua_sesi();

        let total_semua = semua_akun.len();
        let total_aktif = semua_akun
            .iter()
            .filter(|a| sesi_aktif.contains_key(&a.id))
            .count();
        let total_baru = semua_akun
            .iter()
            .filter(|a| a.terakhir_dibuka_millis == 0)
            .count();

        // Segmen Filter
        bersihkan_kotak(&self.wadah_segmen);
        let label_filter = vec![
            format!("Semua ({total_semua})"),
            format!("Aktif ({total_aktif})"),
            format!("Baru ({total_baru})"),
        ];
        let filter_aktif = *self.filter_sekarang.borrow();
        let idx_filter = FilterAkun::semua()
            .iter()
            .position(|f| *f == filter_aktif)
            .unwrap_or(0);
        let hal_f = self.clone();
        let segmen = buat_kontrol_segmen_manga(
            &self.konteks,
            &label_filter,
            idx_filter,
            Rc::new(move |idx| {
                if let Some(f) = FilterAkun::semua().get(idx).copied() {
                    *hal_f.filter_sekarang.borrow_mut() = f;
                    *hal_f.indeks_fokus.borrow_mut() = 0;
                    hal_f.segarkan();
                }
            }),
        );
        self.wadah_segmen.append(&segmen);

        let terfilter: Vec<AkunMuse> = semua_akun
            .iter()
            .filter(|a| match filter_aktif {
                FilterAkun::Semua => true,
                FilterAkun::Aktif => sesi_aktif.contains_key(&a.id),
                FilterAkun::Baru => a.terakhir_dibuka_millis == 0,
            })
            .cloned()
            .collect();

        self.bangun_focus_deck(&terfilter, &semua_res, &sesi_aktif);
        self.bangun_grid_kartu(&semua_akun, &terfilter, &semua_res, &sesi_aktif);
    }

    fn bangun_focus_deck(
        self: &Rc<Self>,
        daftar: &[AkunMuse],
        peta_res: &HashMap<String, InfoResourceMuse>,
        peta_sesi: &HashMap<String, StatusSesiAktif>,
    ) {
        bersihkan_kotak(&self.kotak_fokus);
        if daftar.is_empty() {
            let isi_kosong = gtk::Box::new(gtk::Orientation::Vertical, 10);
            isi_kosong.set_margin_top(16);
            isi_kosong.set_margin_bottom(16);
            isi_kosong.set_margin_start(16);
            isi_kosong.set_margin_end(16);
            isi_kosong.append(&buat_label("Belum ada akun di brankas", &["subjudul-bagian"]));
            isi_kosong.append(&buat_label(
                "Tambahkan akun Muse pertama atau impor cadangan .musebak di Pengaturan untuk mulai.",
                &["teks-sekunder"],
            ));
            let btn = gtk::Button::with_label("TAMBAH AKUN SEKARANG");
            btn.add_css_class("btn-utama");
            btn.set_halign(gtk::Align::Start);
            let ctx = self.konteks.clone();
            btn.connect_clicked(move |_| ctx.buka_dialog_akun(None));
            isi_kosong.append(&btn);
            self.kotak_fokus
                .append(&bungkus_panel_koma(&self.konteks, &isi_kosong, OpsiPanelKoma::default()));
            return;
        }

        let mut idx = *self.indeks_fokus.borrow();
        if idx >= daftar.len() {
            idx = 0;
            *self.indeks_fokus.borrow_mut() = 0;
        }
        let akun = &daftar[idx];
        let res = peta_res.get(&akun.id);
        let sesi = peta_sesi.get(&akun.id);
        let gelap = apakah_tema_gelap(self.konteks.brankas.muat_pengaturan().mode_tema);

        // Efek Tumpukan Kartu Mengintip (Apple Wallet / Manga Deck Stack)
        let stack_ov = gtk::Overlay::new();
        if daftar.len() > 1 {
            let back_cards = gtk::DrawingArea::new();
            back_cards.set_can_target(false);
            let c_bg_2 = daftar.get((idx + 1) % daftar.len()).map(|a| a.warna_penanda.rgb());
            let c_bg_3 = if daftar.len() > 2 {
                daftar.get((idx + 2) % daftar.len()).map(|a| a.warna_penanda.rgb())
            } else {
                None
            };
            back_cards.set_draw_func(move |_a, cr, lw, _lh| {
                let w = lw as f64;
                if let Some((r3, g3, b3)) = c_bg_3 {
                    cr.set_source_rgb(r3 * 0.7, g3 * 0.7, b3 * 0.7);
                    cr.rectangle(26.0, 0.0, (w - 52.0).max(20.0), 14.0);
                    let _ = cr.fill();
                }
                if let Some((r2, g2, b2)) = c_bg_2 {
                    cr.set_source_rgb(r2 * 0.85, g2 * 0.85, b2 * 0.85);
                    cr.rectangle(14.0, 8.0, (w - 28.0).max(20.0), 14.0);
                    let _ = cr.fill();
                }
            });
            stack_ov.set_child(Some(&back_cards));
        }

        // Isi Kartu Fokus Utama
        let badan_utama = gtk::Box::new(gtk::Orientation::Vertical, 0);
        badan_utama.set_size_request(-1, 214);
        badan_utama.set_margin_top(if daftar.len() > 1 { 16 } else { 0 });

        let ov_kartu_isi = gtk::Overlay::new();
        ov_kartu_isi.set_vexpand(true);
        ov_kartu_isi.set_hexpand(true);

        // Stempel Kanji "ドン!!" besar miring di kanan atas
        let lbl_sfx = gtk::Label::new(Some("ドン!!"));
        lbl_sfx.set_halign(gtk::Align::End);
        lbl_sfx.set_valign(gtk::Align::Start);
        lbl_sfx.set_margin_top(38);
        lbl_sfx.set_margin_end(26);
        let prov_sfx = gtk::CssProvider::new();
        prov_sfx.load_from_string(
            "label { color: rgba(255,255,255,0.28); font-size: 34px; font-weight: 900; letter-spacing: 2px; }",
        );
        #[allow(deprecated)]
        lbl_sfx
            .style_context()
            .add_provider(&prov_sfx, gtk::STYLE_PROVIDER_PRIORITY_USER);

        let kolom_dalam = gtk::Box::new(gtk::Orientation::Vertical, 0);
        kolom_dalam.set_vexpand(true);

        // Baris Atas: Avatar + Nama + Email + Menu •••
        let baris_atas = gtk::Box::new(gtk::Orientation::Horizontal, 12);
        baris_atas.set_margin_top(18);
        baris_atas.set_margin_start(18);
        baris_atas.set_margin_end(14);
        baris_atas.set_margin_bottom(14);

        let avatar = buat_widget_avatar_berstatus(akun, res, 54, sesi.is_some(), true);
        let kol_id = gtk::Box::new(gtk::Orientation::Vertical, 2);
        kol_id.set_hexpand(true);
        kol_id.set_valign(gtk::Align::Center);

        let lbl_nama = gtk::Label::new(Some(&akun.alias));
        lbl_nama.set_halign(gtk::Align::Start);
        let prov_putih = gtk::CssProvider::new();
        prov_putih.load_from_string("label { color: #FFFFFF; font-size: 19px; font-weight: 900; }");
        #[allow(deprecated)]
        lbl_nama
            .style_context()
            .add_provider(&prov_putih, gtk::STYLE_PROVIDER_PRIORITY_USER);

        let sub_email = format!(
            "{}{}",
            if akun.email.trim().is_empty() {
                akun.url_awal.trim_start_matches("https://").to_string()
            } else {
                akun.email.clone()
            },
            if akun.mode_auto_approve != ModeAutoApprove::Mati {
                format!(" • Auto: {}", akun.mode_auto_approve.label())
            } else {
                String::new()
            }
        );
        let lbl_sub = gtk::Label::new(Some(&sub_email));
        lbl_sub.set_halign(gtk::Align::Start);
        let prov_sub = gtk::CssProvider::new();
        prov_sub.load_from_string("label { color: rgba(255,255,255,0.90); font-size: 13px; }");
        #[allow(deprecated)]
        lbl_sub
            .style_context()
            .add_provider(&prov_sub, gtk::STYLE_PROVIDER_PRIORITY_USER);

        kol_id.append(&lbl_nama);
        kol_id.append(&lbl_sub);

        // Menu Titik Tiga Popover (Edit / Tidurkan / Hapus)
        let btn_menu = gtk::MenuButton::new();
        btn_menu.set_has_frame(false);
        btn_menu.add_css_class("btn-transparan");
        let lbl_dots = gtk::Label::new(Some("•••"));
        #[allow(deprecated)]
        lbl_dots
            .style_context()
            .add_provider(&prov_putih, gtk::STYLE_PROVIDER_PRIORITY_USER);
        btn_menu.set_child(Some(&lbl_dots));
        btn_menu.set_valign(gtk::Align::Start);

        let pop_box = gtk::Box::new(gtk::Orientation::Vertical, 4);
        pop_box.set_margin_top(6);
        pop_box.set_margin_bottom(6);
        pop_box.set_margin_start(6);
        pop_box.set_margin_end(6);
        let pop = gtk::Popover::builder().child(&pop_box).build();
        btn_menu.set_popover(Some(&pop));

        let b_edit = gtk::Button::with_label("Ubah Profil & Proxy");
        b_edit.add_css_class("btn-sekunder");
        pop_box.append(&b_edit);
        {
            let ctx = self.konteks.clone();
            let ak = akun.clone();
            let p = pop.clone();
            b_edit.connect_clicked(move |_| {
                p.popdown();
                ctx.buka_dialog_akun(Some(ak.clone()));
            });
        }
        if sesi.is_some() {
            let b_tidur = gtk::Button::with_label("Tidurkan Sesi");
            b_tidur.add_css_class("btn-sekunder");
            pop_box.append(&b_tidur);
            let ctx = self.konteks.clone();
            let id_a = akun.id.clone();
            let al = akun.alias.clone();
            let p = pop.clone();
            b_tidur.connect_clicked(move |_| {
                p.popdown();
                ctx.pengelola_sesi.tidurkan_sesi(&id_a);
                ctx.tampilkan_toast(&format!("Sesi '{al}' ditidurkan"));
                ctx.segarkan_semua();
            });
        }
        let b_hapus = gtk::Button::with_label("Hapus Akun");
        b_hapus.add_css_class("btn-bahaya");
        pop_box.append(&b_hapus);
        {
            let ctx = self.konteks.clone();
            let id_a = akun.id.clone();
            let al = akun.alias.clone();
            let p = pop.clone();
            b_hapus.connect_clicked(move |_| {
                p.popdown();
                konfirmasi_hapus_akun(&ctx, &id_a, &al);
            });
        }

        baris_atas.append(&avatar);
        baris_atas.append(&kol_id);
        baris_atas.append(&btn_menu);
        kolom_dalam.append(&baris_atas);

        let spacer_kartu = gtk::Box::new(gtk::Orientation::Vertical, 0);
        spacer_kartu.set_vexpand(true);
        kolom_dalam.append(&spacer_kartu);

        // Bar Bawah Kontras Tinggi (`latarCaption` #0B0B0E / #F5EFE2)
        let baris_caption = gtk::Box::new(gtk::Orientation::Horizontal, 12);
        let prov_caption = gtk::CssProvider::new();
        let (cap_bg, cap_fg) = if gelap {
            ("#F5EFE2", "#0B0B0E")
        } else {
            ("#0B0B0E", "#F5EFE2")
        };
        prov_caption.load_from_string(&format!(
            "box {{ background-color: {cap_bg}; border-top: 2px solid {cap_bg}; padding: 12px 18px 14px 18px; }}"
        ));
        #[allow(deprecated)]
        baris_caption
            .style_context()
            .add_provider(&prov_caption, gtk::STYLE_PROVIDER_PRIORITY_USER);

        let (info_atas, info_bawah) = format_info_focus_card(akun, res, sesi);
        let kol_cap = gtk::Box::new(gtk::Orientation::Vertical, 2);
        kol_cap.set_hexpand(true);
        let lbl_c1 = gtk::Label::new(Some(&info_atas.to_uppercase()));
        lbl_c1.set_halign(gtk::Align::Start);
        let prov_c1 = gtk::CssProvider::new();
        prov_c1.load_from_string(&format!(
            "label {{ color: {cap_fg}; font-size: 14.5px; font-weight: 900; }}"
        ));
        #[allow(deprecated)]
        lbl_c1
            .style_context()
            .add_provider(&prov_c1, gtk::STYLE_PROVIDER_PRIORITY_USER);

        let lbl_c2 = gtk::Label::new(Some(&info_bawah));
        lbl_c2.set_halign(gtk::Align::Start);
        let prov_c2 = gtk::CssProvider::new();
        prov_c2.load_from_string(&format!(
            "label {{ color: {cap_fg}; opacity: 0.82; font-size: 12.5px; font-weight: 600; }}"
        ));
        #[allow(deprecated)]
        lbl_c2
            .style_context()
            .add_provider(&prov_c2, gtk::STYLE_PROVIDER_PRIORITY_USER);

        kol_cap.append(&lbl_c1);
        kol_cap.append(&lbl_c2);

        let btn_buka_fokus = buat_tombol_segidelapan(
            &self.konteks,
            "↗",
            GayaOctagon::AksenMerah,
            44,
            true,
            &format!("Buka Muse untuk {}", akun.alias),
        );
        {
            let ctx = self.konteks.clone();
            let id_a = akun.id.clone();
            btn_buka_fokus.connect_clicked(move |_| {
                if let Err(err) = ctx.pengelola_sesi.buka_jendela_akun(&id_a) {
                    ctx.tampilkan_toast(&format!("Gagal membuka: {err}"));
                }
                ctx.segarkan_semua();
            });
        }

        baris_caption.append(&kol_cap);
        baris_caption.append(&btn_buka_fokus);
        kolom_dalam.append(&baris_caption);

        ov_kartu_isi.set_child(Some(&kolom_dalam));
        ov_kartu_isi.add_overlay(&lbl_sfx);

        let panel_fokus = bungkus_panel_koma(
            &self.konteks,
            &ov_kartu_isi,
            OpsiPanelKoma {
                potong_kanan_atas: 22.0,
                potong_kiri_bawah: 18.0,
                potong_lain: 2.0,
                jarak_bayangan: 5.0,
                tebal_garis: 2.2,
                gradien_akun: Some(akun.warna_penanda.rgb()),
                speedlines_warna: Some((1.0, 1.0, 1.0)),
                speedlines_alpha: 0.16,
                halftone_pojok: true,
                halftone_alpha: 0.16,
                ..Default::default()
            },
        );
        panel_fokus.set_vexpand(true);
        panel_fokus.set_hexpand(true);
        badan_utama.append(&panel_fokus);
        if daftar.len() > 1 {
            stack_ov.add_overlay(&badan_utama);
            stack_ov.set_measure_overlay(&badan_utama, true);
        } else {
            stack_ov.set_child(Some(&badan_utama));
        }
        self.kotak_fokus.append(&stack_ov);

        // Baris Indikator Dot + `1 / N` + Tombol Octagon `<` `>`
        let baris_ind = gtk::Box::new(gtk::Orientation::Horizontal, 8);
        let area_dots = gtk::DrawingArea::new();
        let maks_dots = daftar.len().min(8);
        let aktif_mod = idx % maks_dots;
        area_dots.set_content_width((maks_dots as i32) * 14 + 28);
        area_dots.set_content_height(14);
        area_dots.set_hexpand(true);
        let ctx_d = self.konteks.clone();
        area_dots.set_draw_func(move |_a, cr, _w, h| {
            let tok = token_canvas(apakah_tema_gelap(ctx_d.brankas.muat_pengaturan().mode_tema));
            let mut x = 2.0;
            let cy = (h as f64 - 6.0) / 2.0;
            for i in 0..maks_dots {
                let is_on = i == aktif_mod;
                let dw = if is_on { 24.0 } else { 7.0 };
                let col = if is_on { tok.aksen_tint } else { tok.batas_halus };
                cr.set_source_rgb(col.0, col.1, col.2);
                cr.rectangle(x, cy, dw, 6.0);
                let _ = cr.fill();
                x += dw + 6.0;
            }
        });

        let lbl_angka = buat_label(
            &format!("{} / {}", idx + 1, daftar.len()),
            &["teks-sekunder"],
        );
        lbl_angka.set_wrap(false);
        lbl_angka.set_valign(gtk::Align::Center);

        let btn_prev = buat_tombol_segidelapan(
            &self.konteks,
            "‹",
            GayaOctagon::Standar,
            40,
            daftar.len() > 1 && idx > 0,
            "Kartu sebelumnya",
        );
        let btn_next = buat_tombol_segidelapan(
            &self.konteks,
            "›",
            GayaOctagon::Standar,
            40,
            daftar.len() > 1 && idx + 1 < daftar.len(),
            "Kartu berikutnya",
        );

        {
            let hal = self.clone();
            btn_prev.connect_clicked(move |_| {
                let mut i = hal.indeks_fokus.borrow_mut();
                if *i > 0 {
                    *i -= 1;
                }
                drop(i);
                hal.segarkan();
            });
        }
        {
            let hal = self.clone();
            let len = daftar.len();
            btn_next.connect_clicked(move |_| {
                let mut i = hal.indeks_fokus.borrow_mut();
                if *i + 1 < len {
                    *i += 1;
                }
                drop(i);
                hal.segarkan();
            });
        }

        baris_ind.append(&area_dots);
        baris_ind.append(&lbl_angka);
        baris_ind.append(&btn_prev);
        baris_ind.append(&btn_next);
        self.kotak_fokus.append(&baris_ind);
    }

    fn bangun_grid_kartu(
        self: &Rc<Self>,
        semua_akun: &[AkunMuse],
        daftar: &[AkunMuse],
        peta_res: &HashMap<String, InfoResourceMuse>,
        peta_sesi: &HashMap<String, StatusSesiAktif>,
    ) {
        bersihkan_kotak(&self.wadah_header_grid);
        while let Some(anak) = self.grid_kartu.first_child() {
            self.grid_kartu.remove(&anak);
        }

        if daftar.is_empty() {
            return;
        }

        let badge_kiri = buat_lencana_miring(
            &self.konteks,
            &format!("SEMUA KARTU • {}", daftar.len()),
            GayaLencana::Tinta,
        );
        let sp = gtk::Box::new(gtk::Orientation::Horizontal, 0);
        sp.set_hexpand(true);
        let badge_kanan = buat_lencana_miring(
            &self.konteks,
            if daftar.len() > 1 {
                "PILIH & ATUR URUTAN!"
            } else {
                "KETUK KARTU"
            },
            GayaLencana::OutlineMerah,
        );
        self.wadah_header_grid.append(&badge_kiri);
        self.wadah_header_grid.append(&sp);
        self.wadah_header_grid.append(&badge_kanan);

        let idx_fokus = (*self.indeks_fokus.borrow()).min(daftar.len() - 1);
        let id_terpilih = &daftar[idx_fokus].id;

        for (i, akun) in daftar.iter().enumerate() {
            let terpilih = &akun.id == id_terpilih;
            let res = peta_res.get(&akun.id);
            let sesi = peta_sesi.get(&akun.id);
            let aktif_ram = sesi.is_some();

            let isi = gtk::Box::new(gtk::Orientation::Vertical, 10);
            isi.set_margin_top(14);
            isi.set_margin_bottom(14);
            isi.set_margin_start(14);
            isi.set_margin_end(14);

            // Baris Atas: Avatar + Aksi Geser + Tombol Octagon Buka `↗`
            let atas = gtk::Box::new(gtk::Orientation::Horizontal, 6);
            let avatar = buat_widget_avatar_berstatus(akun, res, 48, aktif_ram, false);

            let sp_a = gtk::Box::new(gtk::Orientation::Horizontal, 0);
            sp_a.set_hexpand(true);

            let pos_asli = semua_akun.iter().position(|a| a.id == akun.id);
            let btn_naik = gtk::Button::with_label("↑");
            btn_naik.add_css_class("btn-sekunder");
            btn_naik.set_sensitive(pos_asli.is_some_and(|p| p > 0));
            btn_naik.set_tooltip_text(Some("Geser kartu naik"));

            let btn_turun = gtk::Button::with_label("↓");
            btn_turun.add_css_class("btn-sekunder");
            btn_turun.set_sensitive(pos_asli.is_some_and(|p| p + 1 < semua_akun.len()));
            btn_turun.set_tooltip_text(Some("Geser kartu turun"));

            let btn_buka = buat_tombol_segidelapan(
                &self.konteks,
                "↗",
                if terpilih {
                    GayaOctagon::AksenMerah
                } else {
                    GayaOctagon::Sekunder
                },
                38,
                true,
                &format!("Buka {}", akun.alias),
            );

            atas.append(&avatar);
            atas.append(&sp_a);
            if semua_akun.len() > 1 {
                atas.append(&btn_naik);
                atas.append(&btn_turun);
            }
            atas.append(&btn_buka);
            isi.append(&atas);

            // Identitas Kartu (Klik area ini memfokuskan kartu)
            let btn_pilih = gtk::Button::new();
            btn_pilih.add_css_class("btn-transparan");
            let kol_nama = gtk::Box::new(gtk::Orientation::Vertical, 2);
            let lbl_alias = buat_label(&akun.alias, &["subjudul-bagian"]);
            let status_sub = match res {
                Some(r) if r.status_auth == "invalid" => "Perlu login ulang".to_string(),
                _ if aktif_ram => format!("Aktif • {} MB", sesi.map(|s| s.ram_rss_mb as i32).unwrap_or(0)),
                Some(r) if !r.tipe_vm.is_empty() || !r.status_vm.is_empty() => {
                    format!("{} • {}", r.tipe_vm, r.status_vm)
                }
                _ => format!("{} • {}x dibuka", akun.mode_peramban.label(), akun.jumlah_dibuka),
            };
            let lbl_sub = buat_label(
                &status_sub,
                &[if aktif_ram { "teks-hijau" } else { "teks-sekunder" }],
            );
            kol_nama.append(&lbl_alias);
            kol_nama.append(&lbl_sub);
            btn_pilih.set_child(Some(&kol_nama));
            isi.append(&btn_pilih);

            // Kotak Tracker Dalam (`kartu-tracker-dalam` Persis Android!)
            let tracker_box = gtk::Box::new(gtk::Orientation::Vertical, 6);
            tracker_box.add_css_class("kartu-tracker-dalam");

            let label_plan = res
                .map(|r| r.label_plan.as_str())
                .filter(|s| !s.trim().is_empty())
                .unwrap_or("Kuota Mingguan");
            let teks_nilai = match res {
                Some(r) if r.status_auth == "invalid" => "Logout".to_string(),
                Some(r) => format!("{}%", r.persen_kuota_mingguan.clamp(0, 100)),
                None => "--".to_string(),
            };
            let baris_p1 = gtk::Box::new(gtk::Orientation::Horizontal, 6);
            let l_plan = buat_label(label_plan, &["teks-sekunder"]);
            l_plan.set_hexpand(true);
            let l_val = buat_label(
                &teks_nilai,
                &[match res {
                    Some(r) if r.persen_kuota_mingguan <= 15 => "teks-merah",
                    _ => "teks-hijau",
                }],
            );
            baris_p1.append(&l_plan);
            baris_p1.append(&l_val);
            tracker_box.append(&baris_p1);

            let pb_w = gtk::ProgressBar::new();
            let fr_w = res
                .filter(|r| r.status_auth != "invalid")
                .map(|r| (r.persen_kuota_mingguan.clamp(0, 100) as f64) / 100.0)
                .unwrap_or(0.0);
            pb_w.set_fraction(fr_w);
            pb_w.add_css_class(match res {
                Some(r) if r.persen_kuota_mingguan <= 15 => "bar-merah",
                _ => "bar-hijau",
            });
            tracker_box.append(&pb_w);

            if let Some(r) = res {
                if !r.info_reset.trim().is_empty() {
                    tracker_box.append(&buat_label(&r.info_reset, &["teks-sekunder"]));
                }
            }

            let sep = gtk::Separator::new(gtk::Orientation::Horizontal);
            tracker_box.append(&sep);

            let ringkasan_ekstra = res.and_then(|r| {
                ringkasan_token_ekstra(
                    &r.total_token_ekstra,
                    &r.sisa_token_ekstra,
                    &r.info_ekstra,
                    r.persen_kuota_ekstra,
                )
            });
            let persen_ekstra_sisa = res
                .filter(|r| r.status_auth != "invalid" && r.persen_kuota_ekstra >= 0)
                .map(|r| 100 - r.persen_kuota_ekstra.clamp(0, 100));

            let baris_e1 = gtk::Box::new(gtk::Orientation::Horizontal, 6);
            let l_ek = buat_label(
                res.map(|r| r.label_ekstra.as_str())
                    .filter(|s| !s.trim().is_empty())
                    .unwrap_or("Token tambahan"),
                &["teks-sekunder"],
            );
            l_ek.set_hexpand(true);
            baris_e1.append(&l_ek);
            if let Some(ps) = persen_ekstra_sisa {
                baris_e1.append(&buat_label(&format!("{ps}% sisa"), &["teks-biru"]));
            }
            tracker_box.append(&baris_e1);

            let pb_e = gtk::ProgressBar::new();
            pb_e.set_fraction(
                persen_ekstra_sisa
                    .map(|p| (p as f64) / 100.0)
                    .unwrap_or(0.0),
            );
            pb_e.add_css_class("bar-biru");
            tracker_box.append(&pb_e);

            let total_t = ringkasan_ekstra
                .as_ref()
                .map(|k| k.total_teks.as_str())
                .filter(|s| !s.is_empty())
                .unwrap_or("-");
            let sisa_t = ringkasan_ekstra
                .as_ref()
                .map(|k| k.sisa_teks.as_str())
                .filter(|s| !s.is_empty())
                .unwrap_or("-");

            let baris_e2 = gtk::Box::new(gtk::Orientation::Horizontal, 6);
            let l_tot = buat_label(&format!("Total: {total_t}"), &["teks-sekunder"]);
            l_tot.set_hexpand(true);
            let l_sis = buat_label(
                &format!("Sisa: {sisa_t}"),
                &[if sisa_t != "-" { "teks-biru" } else { "teks-sekunder" }],
            );
            baris_e2.append(&l_tot);
            baris_e2.append(&l_sis);
            tracker_box.append(&baris_e2);

            isi.append(&tracker_box);

            let panel_grid = bungkus_panel_koma(
                &self.konteks,
                &isi,
                OpsiPanelKoma {
                    potong_kanan_atas: 16.0,
                    potong_kiri_bawah: 14.0,
                    potong_lain: 2.0,
                    jarak_bayangan: 4.0,
                    tebal_garis: if terpilih { 2.2 } else { 1.7 },
                    sorot_aksen: terpilih,
                    speedlines_warna: Some(akun.warna_penanda.rgb()),
                    speedlines_alpha: 0.14,
                    halftone_pojok: true,
                    halftone_alpha: 0.09,
                    ..Default::default()
                },
            );

            {
                let hal = self.clone();
                btn_pilih.connect_clicked(move |_| {
                    *hal.indeks_fokus.borrow_mut() = i;
                    hal.segarkan();
                });
            }
            {
                let ctx = self.konteks.clone();
                let id_a = akun.id.clone();
                btn_buka.connect_clicked(move |_| {
                    if let Err(err) = ctx.pengelola_sesi.buka_jendela_akun(&id_a) {
                        ctx.tampilkan_toast(&format!("Gagal membuka: {err}"));
                    }
                    ctx.segarkan_semua();
                });
            }
            {
                let ctx = self.konteks.clone();
                let id_a = akun.id.clone();
                btn_naik.connect_clicked(move |_| geser_urutan_akun(&ctx, &id_a, -1));
            }
            {
                let ctx = self.konteks.clone();
                let id_a = akun.id.clone();
                btn_turun.connect_clicked(move |_| geser_urutan_akun(&ctx, &id_a, 1));
            }

            let col = (i % 2) as i32;
            let row = (i / 2) as i32;
            self.grid_kartu.attach(&panel_grid, col, row, 1, 1);
        }
    }
}

fn format_info_focus_card(
    akun: &AkunMuse,
    res: Option<&InfoResourceMuse>,
    sesi: Option<&StatusSesiAktif>,
) -> (String, String) {
    let atas = match res {
        Some(r) if r.status_auth == "invalid" => {
            if r.label_plan.is_empty() {
                "Perlu login ulang".to_string()
            } else {
                format!("Perlu login ulang • {}", r.label_plan)
            }
        }
        Some(r) if !r.label_plan.is_empty() => {
            format!("Sisa {}% • {}", r.persen_kuota_mingguan, r.label_plan)
        }
        Some(r) if !r.status_vm.is_empty() => {
            format!("VM {} • {}", r.status_vm, r.tipe_vm)
        }
        _ if sesi.is_some() => {
            let s = sesi.expect("sesi ada");
            if s.ram_rss_mb > 0.0 {
                format!("Aktif • {} MB", s.ram_rss_mb as i32)
            } else {
                "Aktif di RAM".to_string()
            }
        }
        _ => format!("Siaga • {}", akun.mode_peramban.label()),
    };

    let ringkasan_ekstra = res.and_then(|r| {
        ringkasan_token_ekstra(
            &r.total_token_ekstra,
            &r.sisa_token_ekstra,
            &r.info_ekstra,
            r.persen_kuota_ekstra,
        )
    });
    let bawah = if let Some(k) = ringkasan_ekstra {
        format!(
            "Tambahan: Sisa {} / Total {} ({}% sisa)",
            k.sisa_teks, k.total_teks, k.persen_sisa
        )
    } else if let Some(r) = res.filter(|r| !r.info_reset.trim().is_empty()) {
        r.info_reset.clone()
    } else if let Some(s) = sesi {
        format!("RAM {} MB • {}", s.ram_rss_mb as i32, label_ringkas_proxy(&akun.proxy))
    } else {
        format!("{} • {}x dibuka", label_ringkas_proxy(&akun.proxy), akun.jumlah_dibuka)
    };

    (atas, bawah)
}

fn geser_urutan_akun(konteks: &Rc<KonteksApp>, id_akun: &str, delta: isize) {
    let mut daftar = konteks.brankas.muat_semua_akun();
    let Some(idx) = daftar.iter().position(|a| a.id == id_akun) else {
        return;
    };
    let target = idx as isize + delta;
    if target < 0 || (target as usize) >= daftar.len() {
        return;
    }
    daftar.swap(idx, target as usize);
    if let Err(err) = konteks.brankas.simpan_semua_akun(&daftar) {
        konteks.tampilkan_toast(&format!("Gagal menyimpan urutan: {err}"));
        return;
    }
    konteks.segarkan_semua();
}

fn konfirmasi_hapus_akun(konteks: &Rc<KonteksApp>, id_akun: &str, alias: &str) {
    let dlg = gtk::Window::builder()
        .title("Hapus Akun Muse")
        .transient_for(&konteks.window)
        .modal(true)
        .default_width(380)
        .build();
    dlg.add_css_class("latar-utama");

    let kotak = gtk::Box::new(gtk::Orientation::Vertical, 12);
    kotak.set_margin_top(18);
    kotak.set_margin_bottom(18);
    kotak.set_margin_start(18);
    kotak.set_margin_end(18);

    kotak.append(&buat_label(&format!("Hapus {alias}?"), &["subjudul-bagian"]));
    kotak.append(&buat_label(
        "Akun akan dihapus dari brankas terenkripsi dan sesi aktifnya dihentikan.",
        &["teks-sekunder"],
    ));

    let baris = gtk::Box::new(gtk::Orientation::Horizontal, 8);
    baris.set_halign(gtk::Align::End);
    let btn_batal = gtk::Button::with_label("Batal");
    btn_batal.add_css_class("btn-sekunder");
    let btn_ya = gtk::Button::with_label("Hapus");
    btn_ya.add_css_class("btn-utama");
    baris.append(&btn_batal);
    baris.append(&btn_ya);
    kotak.append(&baris);
    dlg.set_child(Some(&kotak));

    {
        let d = dlg.clone();
        btn_batal.connect_clicked(move |_| d.close());
    }
    {
        let ctx = konteks.clone();
        let d = dlg.clone();
        let id = id_akun.to_string();
        let nama = alias.to_string();
        btn_ya.connect_clicked(move |_| {
            ctx.pengelola_sesi.tidurkan_sesi(&id);
            let _ = ctx.pengelola_sesi.reset_cookie_akun(&id);
            if let Err(err) = ctx.brankas.hapus_akun(&id) {
                ctx.tampilkan_toast(&format!("Gagal menghapus: {err}"));
            } else {
                ctx.tampilkan_toast(&format!("Akun '{nama}' dihapus"));
            }
            ctx.segarkan_semua();
            d.close();
        });
    }
    dlg.present();
}
