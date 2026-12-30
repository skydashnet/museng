use std::cell::RefCell;
use std::collections::HashMap;
use std::f64::consts::TAU;
use std::rc::Rc;
use std::sync::mpsc;
use std::time::Duration;

use gtk::glib;
use gtk::prelude::*;

use crate::data::brankas::PenyimpanBrankas;
use crate::data::jaringan;
use crate::inti::kripto;
use crate::inti::model::VERSI_APLIKASI_LINUX;
use crate::sesi::pengelola_kantor::PengelolaKantor;
use crate::sesi::pengelola_sesi::PengelolaSesi;
use crate::tema::{apakah_tema_gelap, terapkan_css_tema, token_canvas};
use crate::ui::beranda::HalamanBeranda;
use crate::ui::kantor::HalamanKantor;
use crate::ui::komponen::{
    bersihkan_kotak, buat_label, buat_lencana_miring, bungkus_panel_koma, path_jajar_genjang,
    path_segidelapan, tampilkan_dialog_akun, GayaLencana, KonteksApp, OpsiPanelKoma,
};
use crate::ui::monitor::HalamanMonitor;
use crate::ui::pengaturan::HalamanPengaturan;
use crate::ui::sesi_ram::HalamanSesiRam;

#[derive(Clone, Copy, PartialEq, Eq)]
enum TabNavigasi {
    Beranda,
    Monitor,
    Kantor,
    SesiRam,
    Pengaturan,
}

impl TabNavigasi {
    fn id_stack(&self) -> &'static str {
        match self {
            Self::Beranda => "beranda",
            Self::Monitor => "monitor",
            Self::Kantor => "kantor",
            Self::SesiRam => "sesi",
            Self::Pengaturan => "pengaturan",
        }
    }

    fn label_kanji(&self) -> &'static str {
        match self {
            Self::Beranda => "ホーム",
            Self::Monitor => "監視",
            Self::Kantor => "オフィス",
            Self::SesiRam => "メモリ",
            Self::Pengaturan => "設定",
        }
    }

    fn label_indo(&self) -> &'static str {
        match self {
            Self::Beranda => "Beranda",
            Self::Monitor => "Monitor",
            Self::Kantor => "Kantor",
            Self::SesiRam => "Sesi & RAM",
            Self::Pengaturan => "Pengaturan",
        }
    }
}

pub fn jalankan_jendela_utama(app: &gtk::Application) {
    let brankas = PenyimpanBrankas::baru_bawaan();
    let pengelola_sesi = PengelolaSesi::baru(brankas.clone());
    let pengelola_kantor = PengelolaKantor::baru(brankas.clone(), pengelola_sesi.clone());

    let provider_css = gtk::CssProvider::new();
    if let Some(display) = gtk::gdk::Display::default() {
        gtk::style_context_add_provider_for_display(
            &display,
            &provider_css,
            gtk::STYLE_PROVIDER_PRIORITY_APPLICATION,
        );
    }
    let pengaturan_awal = brankas.muat_pengaturan();
    terapkan_css_tema(&provider_css, pengaturan_awal.mode_tema);

    let window = gtk::ApplicationWindow::builder()
        .application(app)
        .title(&format!("SkyMuse Management v{VERSI_APLIKASI_LINUX}"))
        .default_width(1080)
        .default_height(860)
        .build();
    window.add_css_class("latar-utama");

    let (tx_relay, rx_relay) = mpsc::channel();
    let konteks = Rc::new(KonteksApp {
        brankas: brankas.clone(),
        pengelola_sesi: pengelola_sesi.clone(),
        pengelola_kantor: pengelola_kantor.clone(),
        provider_css,
        window: window.clone(),
        on_segarkan_semua: Rc::new(RefCell::new(None)),
        on_toast: Rc::new(RefCell::new(None)),
        on_buka_dialog_akun: Rc::new(RefCell::new(None)),
        anim_pos_map: Rc::new(RefCell::new(HashMap::new())),
        relay_mobile: Rc::new(RefCell::new(None)),
        tx_relay_perintah: tx_relay,
    });

    {
        let ctx_w = Rc::downgrade(&konteks);
        *konteks.on_buka_dialog_akun.borrow_mut() = Some(Rc::new(move |akun| {
            if let Some(c) = ctx_w.upgrade() {
                tampilkan_dialog_akun(&c, akun);
            }
        }));
    }

    let overlay_utama = gtk::Overlay::new();
    let stack_pin = gtk::Stack::new();
    stack_pin.set_transition_type(gtk::StackTransitionType::Crossfade);
    overlay_utama.set_child(Some(&stack_pin));

    let label_toast = gtk::Label::new(None);
    label_toast.add_css_class("toast-banner");
    label_toast.set_halign(gtk::Align::Center);
    label_toast.set_valign(gtk::Align::End);
    label_toast.set_margin_bottom(96);
    label_toast.set_visible(false);
    overlay_utama.add_overlay(&label_toast);

    let token_toast: Rc<RefCell<u64>> = Rc::new(RefCell::new(0));
    {
        let lbl = label_toast.clone();
        let tok_ref = token_toast.clone();
        *konteks.on_toast.borrow_mut() = Some(Rc::new(move |pesan: &str| {
            let id_sekarang = {
                let mut t = tok_ref.borrow_mut();
                *t += 1;
                *t
            };
            lbl.set_text(pesan);
            lbl.set_visible(true);
            let lbl_c = lbl.clone();
            let tok_c = tok_ref.clone();
            glib::timeout_add_local_once(Duration::from_millis(3200), move || {
                if *tok_c.borrow() == id_sekarang {
                    lbl_c.set_visible(false);
                }
            });
        }));
    }

    // Latar Kertas Halftone Manga + Overlay Navigasi Kapsul Mengambang di Bawah
    let overlay_konten = gtk::Overlay::new();

    let latar_halftone = gtk::DrawingArea::new();
    latar_halftone.set_can_target(false);
    latar_halftone.set_hexpand(true);
    latar_halftone.set_vexpand(true);
    {
        let ctx_c = konteks.clone();
        let tile_halftone = gtk::cairo::ImageSurface::create(gtk::cairo::Format::ARgb32, 24, 24).ok();
        if let Some(ref tile) = tile_halftone {
            if let Ok(tcr) = gtk::cairo::Context::new(tile) {
                tcr.set_source_rgba(0.043, 0.043, 0.055, 0.055);
                for (dx, dy) in [(6.0, 6.0), (18.0, 18.0)] {
                    tcr.arc(dx, dy, 1.05, 0.0, TAU);
                    let _ = tcr.fill();
                }
            }
        }
        latar_halftone.set_draw_func(move |_a, cr, _w, _h| {
            let p = ctx_c.brankas.muat_pengaturan();
            let tok = token_canvas(apakah_tema_gelap(p.mode_tema));
            cr.set_source_rgb(tok.latar_utama.0, tok.latar_utama.1, tok.latar_utama.2);
            let _ = cr.paint();

            if !tok.gelap {
                if let Some(ref tile) = tile_halftone {
                    let pat = gtk::cairo::SurfacePattern::create(tile);
                    pat.set_extend(gtk::cairo::Extend::Repeat);
                    let _ = cr.set_source(&pat);
                    let _ = cr.paint();
                }
            }
        });
    }

    let stack_konten = gtk::Stack::new();
    stack_konten.set_hexpand(true);
    stack_konten.set_vexpand(true);
    stack_konten.set_transition_type(gtk::StackTransitionType::SlideLeftRight);
    stack_konten.set_transition_duration(240);

    let hal_beranda = HalamanBeranda::baru(&konteks);
    let hal_monitor = HalamanMonitor::baru(&konteks);
    let hal_kantor = HalamanKantor::baru(&konteks);
    let hal_sesi = HalamanSesiRam::baru(&konteks);
    let hal_pengaturan = HalamanPengaturan::baru(&konteks);

    stack_konten.add_named(&hal_beranda.widget, Some(TabNavigasi::Beranda.id_stack()));
    stack_konten.add_named(&hal_monitor.widget, Some(TabNavigasi::Monitor.id_stack()));
    stack_konten.add_named(&hal_kantor.widget, Some(TabNavigasi::Kantor.id_stack()));
    stack_konten.add_named(&hal_sesi.widget, Some(TabNavigasi::SesiRam.id_stack()));
    stack_konten.add_named(
        &hal_pengaturan.widget,
        Some(TabNavigasi::Pengaturan.id_stack()),
    );

    overlay_konten.set_child(Some(&latar_halftone));
    overlay_konten.add_overlay(&stack_konten);
    overlay_konten.set_measure_overlay(&stack_konten, true);

    // Kapsul Navigasi Mengambang di Bawah (BilahNavigasiUtama)
    let tab_aktif = Rc::new(RefCell::new(TabNavigasi::Beranda));
    let wadah_nav_bawah = gtk::Box::new(gtk::Orientation::Horizontal, 0);
    wadah_nav_bawah.set_halign(gtk::Align::Center);
    wadah_nav_bawah.set_valign(gtk::Align::End);
    wadah_nav_bawah.set_margin_bottom(14);
    wadah_nav_bawah.set_size_request(580, -1);

    let bangun_nav_bawah: Rc<RefCell<Option<Rc<dyn Fn()>>>> = Rc::new(RefCell::new(None));
    {
        let wnb = wadah_nav_bawah.clone();
        let ctx = konteks.clone();
        let ta = tab_aktif.clone();
        let stk = stack_konten.clone();
        let self_fn_ref = bangun_nav_bawah.clone();

        let fn_render: Rc<dyn Fn()> = Rc::new(move || {
            bersihkan_kotak(&wnb);
            let sedang = *ta.borrow();
            let gelap = apakah_tema_gelap(ctx.brankas.muat_pengaturan().mode_tema);

            let baris = gtk::Box::new(gtk::Orientation::Horizontal, 6);
            baris.set_homogeneous(true);
            baris.set_margin_start(10);
            baris.set_margin_end(10);
            baris.set_margin_top(6);
            baris.set_margin_bottom(6);

            let daftar_tab = [
                TabNavigasi::Beranda,
                TabNavigasi::Monitor,
                TabNavigasi::Kantor,
                TabNavigasi::SesiRam,
                TabNavigasi::Pengaturan,
            ];
            let target_slot = daftar_tab.iter().position(|t| *t == sedang).unwrap_or(0) as f64;
            let kunci_nav = "nav_bawah".to_string();
            let pos_awal = {
                let mut m = ctx.anim_pos_map.borrow_mut();
                *m.entry(kunci_nav.clone()).or_insert(target_slot)
            };
            let pos_nav = Rc::new(RefCell::new(pos_awal));

            let ov_lensa = gtk::Overlay::new();
            let area_lensa = gtk::DrawingArea::new();
            area_lensa.set_can_target(false);
            area_lensa.set_hexpand(true);
            area_lensa.set_vexpand(false);
            {
                let ctx_c = ctx.clone();
                let pn = pos_nav.clone();
                let ta_draw = ta.clone();
                area_lensa.set_draw_func(move |_a, cr, lw, lh| {
                    if *ta_draw.borrow() == TabNavigasi::Kantor {
                        return;
                    }
                    let p = ctx_c.brankas.muat_pengaturan();
                    let tok = token_canvas(apakah_tema_gelap(p.mode_tema));
                    let inner_w = (lw as f64 - 20.0).max(50.0);
                    let slot_w = inner_w / 5.0;
                    let x = 10.0 + (*pn.borrow()).clamp(0.0, 4.0) * slot_w;
                    let h = (lh as f64 - 16.0).max(16.0);
                    path_jajar_genjang(cr, x + 4.0, 8.0, (slot_w - 8.0).max(20.0), h, 8.0);
                    cr.set_source_rgb(tok.tinta_panel.0, tok.tinta_panel.1, tok.tinta_panel.2);
                    let _ = cr.fill();
                });
            }

            if (pos_awal - target_slot).abs() > 0.005 {
                let pn = pos_nav.clone();
                let ctx_a = ctx.clone();
                let k_a = kunci_nav.clone();
                let area_a = area_lensa.clone();
                glib::timeout_add_local(Duration::from_millis(16), move || {
                    let mut cur = *pn.borrow();
                    let diff = target_slot - cur;
                    if diff.abs() < 0.008 {
                        *pn.borrow_mut() = target_slot;
                        ctx_a.anim_pos_map.borrow_mut().insert(k_a.clone(), target_slot);
                        area_a.queue_draw();
                        glib::ControlFlow::Break
                    } else {
                        cur += diff * 0.30;
                        *pn.borrow_mut() = cur;
                        ctx_a.anim_pos_map.borrow_mut().insert(k_a.clone(), cur);
                        area_a.queue_draw();
                        glib::ControlFlow::Continue
                    }
                });
            }

            for (idx_tab, tab) in daftar_tab.into_iter().enumerate() {
                let terpilih = tab == sedang;
                let btn = gtk::Button::new();
                btn.add_css_class("btn-transparan");
                btn.set_hexpand(true);

                if tab == TabNavigasi::Kantor {
                    let ov_okt = gtk::Overlay::new();
                    let area = gtk::DrawingArea::new();
                    area.set_content_width(94);
                    area.set_content_height(50);
                    let ctx_c = ctx.clone();
                    area.set_draw_func(move |_a, cr, lw, lh| {
                        let p = ctx_c.brankas.muat_pengaturan();
                        let tok = token_canvas(apakah_tema_gelap(p.mode_tema));
                        let w = (lw as f64) - 6.0;
                        let h = (lh as f64) - 6.0;
                        path_segidelapan(cr, 4.0, 4.0, w, h, 10.0);
                        cr.set_source_rgb(tok.bayangan_manga.0, tok.bayangan_manga.1, tok.bayangan_manga.2);
                        let _ = cr.fill();

                        path_segidelapan(cr, 1.5, 1.5, w, h, 10.0);
                        let fill = if terpilih {
                            tok.aksen_utama
                        } else {
                            tok.kartu_sekunder
                        };
                        cr.set_source_rgb(fill.0, fill.1, fill.2);
                        let _ = cr.fill_preserve();
                        cr.set_source_rgb(tok.tinta_panel.0, tok.tinta_panel.1, tok.tinta_panel.2);
                        cr.set_line_width(if terpilih { 2.2 } else { 1.7 });
                        let _ = cr.stroke();
                    });

                    let col = gtk::Box::new(gtk::Orientation::Vertical, 1);
                    col.set_valign(gtk::Align::Center);
                    col.set_halign(gtk::Align::Center);
                    let lbl_k = gtk::Label::new(Some(tab.label_kanji()));
                    let lbl_i = gtk::Label::new(Some(tab.label_indo()));
                    let prov = gtk::CssProvider::new();
                    let css_col = if terpilih {
                        "label { color: #FFFFFF; font-size: 11px; font-weight: 900; }"
                    } else if gelap {
                        "label { color: #F5F0E4; font-size: 11px; font-weight: 800; }"
                    } else {
                        "label { color: #0B0B0E; font-size: 11px; font-weight: 800; }"
                    };
                    prov.load_from_string(css_col);
                    #[allow(deprecated)]
                    lbl_k.style_context().add_provider(&prov, gtk::STYLE_PROVIDER_PRIORITY_USER);
                    #[allow(deprecated)]
                    lbl_i.style_context().add_provider(&prov, gtk::STYLE_PROVIDER_PRIORITY_USER);
                    col.append(&lbl_k);
                    col.append(&lbl_i);

                    ov_okt.set_child(Some(&area));
                    ov_okt.add_overlay(&col);
                    ov_okt.set_measure_overlay(&col, true);
                    btn.set_child(Some(&ov_okt));
                } else {
                    let col = gtk::Box::new(gtk::Orientation::Vertical, 1);
                    col.set_valign(gtk::Align::Center);
                    col.set_halign(gtk::Align::Center);
                    col.set_margin_top(6);
                    col.set_margin_bottom(6);
                    let lbl_k = gtk::Label::new(Some(tab.label_kanji()));
                    let lbl_i = gtk::Label::new(Some(tab.label_indo()));
                    let prov_k = gtk::CssProvider::new();
                    let prov_i = gtk::CssProvider::new();
                    let (col_k, col_i) = if terpilih {
                        if gelap {
                            ("#101014", "#101014")
                        } else {
                            ("#FFFCF4", "#FFFCF4")
                        }
                    } else if gelap {
                        ("#B3ACA0", "#F5F0E4")
                    } else {
                        ("#4A463E", "#0B0B0E")
                    };
                    prov_k.load_from_string(&format!(
                        "label {{ color: {col_k}; font-size: 9.5px; font-weight: 900; }}"
                    ));
                    prov_i.load_from_string(&format!(
                        "label {{ color: {col_i}; font-size: 11px; font-weight: 800; }}"
                    ));
                    #[allow(deprecated)]
                    lbl_k.style_context().add_provider(&prov_k, gtk::STYLE_PROVIDER_PRIORITY_USER);
                    #[allow(deprecated)]
                    lbl_i.style_context().add_provider(&prov_i, gtk::STYLE_PROVIDER_PRIORITY_USER);
                    col.append(&lbl_k);
                    col.append(&lbl_i);
                    btn.set_child(Some(&col));
                }

                let ta_c = ta.clone();
                let stk_c = stk.clone();
                let ctx_c = ctx.clone();
                let fn_c = self_fn_ref.clone();
                btn.connect_clicked(move |_| {
                    let lama = *ta_c.borrow();
                    let idx_lama = daftar_tab.iter().position(|t| *t == lama).unwrap_or(0);
                    stk_c.set_transition_type(if idx_tab >= idx_lama {
                        gtk::StackTransitionType::SlideLeft
                    } else {
                        gtk::StackTransitionType::SlideRight
                    });
                    *ta_c.borrow_mut() = tab;
                    stk_c.set_visible_child_name(tab.id_stack());
                    if let Some(f) = fn_c.borrow().as_ref() {
                        f();
                    }
                    ctx_c.segarkan_semua();
                });
                baris.append(&btn);
            }

            ov_lensa.set_child(Some(&area_lensa));
            ov_lensa.add_overlay(&baris);
            ov_lensa.set_measure_overlay(&baris, true);

            let kapsul = bungkus_panel_koma(
                &ctx,
                &ov_lensa,
                OpsiPanelKoma {
                    potong_kanan_atas: 14.0,
                    potong_kiri_bawah: 14.0,
                    potong_lain: 2.0,
                    jarak_bayangan: 4.0,
                    tebal_garis: 2.0,
                    halftone_pojok: false,
                    ..Default::default()
                },
            );
            kapsul.set_hexpand(true);
            wnb.append(&kapsul);
        });

        *bangun_nav_bawah.borrow_mut() = Some(fn_render.clone());
        fn_render();
    }

    overlay_konten.add_overlay(&wadah_nav_bawah);

    // Segarkan Semua Callback
    {
        let b = hal_beranda.clone();
        let m = hal_monitor.clone();
        let k = hal_kantor.clone();
        let s = hal_sesi.clone();
        let p = hal_pengaturan.clone();
        let l_bg = latar_halftone.clone();
        let nav_fn = bangun_nav_bawah.clone();
        let ctx_r = konteks.clone();
        *konteks.on_segarkan_semua.borrow_mut() = Some(Rc::new(move || {
            l_bg.queue_draw();
            if let Some(f) = nav_fn.borrow().as_ref() {
                f();
            }
            b.segarkan();
            m.segarkan();
            k.segarkan();
            s.segarkan();
            p.segarkan();
            ctx_r.perbarui_snapshot_relay();
        }));
    }

    // Mobile Relay PWA E2EE: aktifkan otomatis bila dihidupkan di Pengaturan
    if let Err(err) = konteks.terapkan_status_relay_mobile() {
        konteks.tampilkan_toast(&format!("Relay mobile gagal mulai: {err}"));
    }
    {
        let ctx_p = konteks.clone();
        glib::timeout_add_local(Duration::from_millis(250), move || {
            while let Ok(perintah) = rx_relay.try_recv() {
                match perintah.cmd.as_str() {
                    "segarkan" => {
                        let _ = ctx_p.pengelola_sesi.sinkronkan_kuota_semua();
                        ctx_p.segarkan_semua();
                    }
                    "switch_video_ready" => match ctx_p.pengelola_sesi.buka_akun_siap_video() {
                        Ok(ak) => {
                            ctx_p.tampilkan_toast(&format!("Relay membuka akun siap video: {}", ak.alias));
                            ctx_p.segarkan_semua();
                        }
                        Err(e) => ctx_p.tampilkan_toast(&e),
                    },
                    "buka" if !perintah.id_akun.is_empty() => {
                        let _ = ctx_p.pengelola_sesi.buka_jendela_akun(&perintah.id_akun);
                        ctx_p.segarkan_semua();
                    }
                    _ => {}
                }
            }
            glib::ControlFlow::Continue
        });
    }

    // Listener Perubahan Sesi WebKit
    {
        let ctx = konteks.clone();
        pengelola_sesi.tambah_pendengar_perubahan(Rc::new(move || {
            ctx.segarkan_semua();
        }));
    }

    // Timer Telemetri Berkala tiap 15 detik
    {
        let m = hal_monitor.clone();
        let s = hal_sesi.clone();
        glib::timeout_add_local(Duration::from_secs(15), move || {
            m.segarkan();
            s.segarkan();
            glib::ControlFlow::Continue
        });
    }

    // Cek Pembaruan Rilis GitHub diam-diam saat startup
    {
        let ctx = konteks.clone();
        let (tx, rx) = mpsc::channel();
        std::thread::spawn(move || {
            let _ = tx.send(jaringan::periksa_pembaruan_github());
        });
        glib::timeout_add_local(Duration::from_millis(120), move || match rx.try_recv() {
            Ok(Ok(info)) if info.ada_pembaruan => {
                ctx.tampilkan_toast(&format!(
                    "Pembaruan v{} tersedia di GitHub Releases (cek Pengaturan)",
                    info.versi_terbaru
                ));
                glib::ControlFlow::Break
            }
            Ok(_) | Err(mpsc::TryRecvError::Disconnected) => glib::ControlFlow::Break,
            Err(mpsc::TryRecvError::Empty) => glib::ControlFlow::Continue,
        });
    }

    // PIN Gate Stack
    stack_pin.add_named(&overlay_konten, Some("utama"));
    if pengaturan_awal.pin_aktif() {
        let gerbang = bangun_gerbang_pin(&konteks, &stack_pin);
        stack_pin.add_named(&gerbang, Some("pin"));
        stack_pin.set_visible_child_name("pin");
    } else {
        stack_pin.set_visible_child_name("utama");
    }

    {
        let ps = pengelola_sesi.clone();
        let rm = konteks.relay_mobile.clone();
        window.connect_close_request(move |_| {
            if let Some(srv) = rm.borrow_mut().take() {
                srv.hentikan();
            }
            ps.tidurkan_semua();
            glib::Propagation::Proceed
        });
    }

    window.set_child(Some(&overlay_utama));
    konteks.segarkan_semua();
    window.present();
}

fn bangun_gerbang_pin(konteks: &Rc<KonteksApp>, stack_pin: &gtk::Stack) -> gtk::Box {
    let luar = gtk::Box::new(gtk::Orientation::Vertical, 0);
    luar.set_valign(gtk::Align::Center);
    luar.set_halign(gtk::Align::Center);

    let isi = gtk::Box::new(gtk::Orientation::Vertical, 12);
    isi.set_margin_top(20);
    isi.set_margin_bottom(20);
    isi.set_margin_start(20);
    isi.set_margin_end(20);
    isi.set_width_request(360);

    let tag = buat_lencana_miring(konteks, "BRANKAS TERKUNCI", GayaLencana::Merah);
    tag.set_halign(gtk::Align::Start);
    isi.append(&tag);
    isi.append(&buat_label("Masukkan PIN SkyMuse", &["subjudul-bagian"]));
    isi.append(&buat_label(
        "Brankas akun dilindungi PIN. Masukkan PIN untuk membuka sesi Linux.",
        &["teks-sekunder"],
    ));

    let e_pin = gtk::PasswordEntry::builder()
        .placeholder_text("PIN Brankas")
        .show_peek_icon(true)
        .build();
    let lbl_err = buat_label("", &["teks-merah"]);
    lbl_err.set_visible(false);
    let btn_buka = gtk::Button::with_label("BUKA BRANKAS");
    btn_buka.add_css_class("btn-utama");

    isi.append(&e_pin);
    isi.append(&lbl_err);
    isi.append(&btn_buka);
    luar.append(&bungkus_panel_koma(konteks, &isi, OpsiPanelKoma::default()));

    let buka_aksi: Rc<dyn Fn()> = {
        let ctx = konteks.clone();
        let stk = stack_pin.clone();
        let ep = e_pin.clone();
        let le = lbl_err.clone();
        Rc::new(move || {
            let p = ctx.brankas.muat_pengaturan();
            let hash = p.pin_hash.as_deref().unwrap_or("");
            let salt = p.pin_salt.as_deref().unwrap_or("");
            if kripto::hitung_hash_pin(ep.text().trim(), salt) == hash {
                stk.set_visible_child_name("utama");
            } else {
                le.set_text("PIN tidak sesuai.");
                le.set_visible(true);
            }
        })
    };

    let b1 = buka_aksi.clone();
    btn_buka.connect_clicked(move |_| b1());
    let b2 = buka_aksi;
    e_pin.connect_activate(move |_| b2());

    luar
}
