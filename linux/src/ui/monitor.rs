use std::cell::RefCell;
use std::rc::Rc;
use std::sync::mpsc;
use std::time::Duration;

use gtk::glib;
use gtk::prelude::*;

use crate::data::{jaringan, telemetri};
use crate::inti::format_kuota::ringkasan_token_ekstra;
use crate::inti::model::{AktivitasHarian, ModeAutoApprove};
use crate::tema::{apakah_tema_gelap, token_canvas};
use crate::ui::komponen::{
    bersihkan_kotak, buat_label, buat_widget_avatar, label_ringkas_proxy, waktu_relatif_terakhir,
    KonteksApp,
};

pub struct HalamanMonitor {
    pub widget: gtk::Box,
    konteks: Rc<KonteksApp>,
    data_7_hari: Rc<RefCell<Vec<AktivitasHarian>>>,
    label_ram_sistem: gtk::Label,
    label_ram_sesi: gtk::Label,
    label_ping_monitor: gtk::Label,
    kanvas_grafik: gtk::DrawingArea,
    switch_latar: gtk::Switch,
    kotak_kuota: gtk::Box,
    kotak_log: gtk::Box,
}

impl HalamanMonitor {
    pub fn baru(konteks: &Rc<KonteksApp>) -> Rc<Self> {
        let widget = gtk::Box::new(gtk::Orientation::Vertical, 14);
        widget.set_margin_top(18);
        widget.set_margin_bottom(18);
        widget.set_margin_start(18);
        widget.set_margin_end(18);

        let header = gtk::Box::new(gtk::Orientation::Horizontal, 10);
        let kol_h = gtk::Box::new(gtk::Orientation::Vertical, 4);
        kol_h.set_hexpand(true);
        let tag = buat_label("TELEMETRI & KUOTA // MONITOR", &["manga-tag-merah"]);
        tag.set_halign(gtk::Align::Start);
        kol_h.append(&tag);
        kol_h.append(&buat_label("Monitor Sistem & Kuota", &["judul-halaman"]));

        let btn_sinkron = gtk::Button::with_label("Sinkronkan Kuota Tanpa Buka");
        btn_sinkron.add_css_class("btn-utama");
        btn_sinkron.set_valign(gtk::Align::Center);
        let btn_refresh = gtk::Button::with_label("Segarkan");
        btn_refresh.add_css_class("btn-sekunder");
        btn_refresh.set_valign(gtk::Align::Center);

        header.append(&kol_h);
        header.append(&btn_sinkron);
        header.append(&btn_refresh);
        widget.append(&header);

        let scroll = gtk::ScrolledWindow::builder()
            .hscrollbar_policy(gtk::PolicyType::Never)
            .vexpand(true)
            .build();
        let isi = gtk::Box::new(gtk::Orientation::Vertical, 14);
        isi.set_margin_bottom(24);

        // Baris KPI Telemetri Linux
        let baris_kpi = gtk::Box::new(gtk::Orientation::Horizontal, 12);
        baris_kpi.set_homogeneous(true);

        let k1 = gtk::Box::new(gtk::Orientation::Vertical, 4);
        k1.add_css_class("kartu-manga");
        k1.append(&buat_label("RAM SISTEM LINUX", &["teks-sekunder"]));
        let label_ram_sistem = buat_label("-", &["subjudul-bagian"]);
        k1.append(&label_ram_sistem);

        let k2 = gtk::Box::new(gtk::Orientation::Vertical, 4);
        k2.add_css_class("kartu-manga");
        k2.append(&buat_label("PROSES WEBKIT + APP", &["teks-sekunder"]));
        let label_ram_sesi = buat_label("-", &["subjudul-bagian"]);
        k2.append(&label_ram_sesi);

        let k3 = gtk::Box::new(gtk::Orientation::Vertical, 4);
        k3.add_css_class("kartu-manga");
        k3.append(&buat_label("LATENSI MUSE.AI", &["teks-sekunder"]));
        let label_ping_monitor = buat_label("Mengukur...", &["subjudul-bagian"]);
        k3.append(&label_ping_monitor);

        baris_kpi.append(&k1);
        baris_kpi.append(&k2);
        baris_kpi.append(&k3);
        isi.append(&baris_kpi);

        // Grafik 7 Hari
        let kartu_grafik = gtk::Box::new(gtk::Orientation::Vertical, 8);
        kartu_grafik.add_css_class("kartu-manga");
        kartu_grafik.append(&buat_label("AKTIVITAS SESI 7 HARI TERAKHIR", &["subjudul-bagian"]));
        let kanvas_grafik = gtk::DrawingArea::builder()
            .content_height(155)
            .hexpand(true)
            .build();
        kartu_grafik.append(&kanvas_grafik);
        isi.append(&kartu_grafik);

        // Kartu Status & Kuota Akun
        let kartu_kuota = gtk::Box::new(gtk::Orientation::Vertical, 10);
        kartu_kuota.add_css_class("kartu-manga");
        kartu_kuota.append(&buat_label("KUOTA & AUTO-APPROVE PER AKUN", &["subjudul-bagian"]));
        let kotak_kuota = gtk::Box::new(gtk::Orientation::Vertical, 10);
        kartu_kuota.append(&kotak_kuota);
        isi.append(&kartu_kuota);

        // Kartu Auto-Approve Latar + Log
        let kartu_log = gtk::Box::new(gtk::Orientation::Vertical, 10);
        kartu_log.add_css_class("kartu-manga");
        let baris_judul_log = gtk::Box::new(gtk::Orientation::Horizontal, 10);
        let lbl_j = buat_label("AUTO-APPROVE LATAR & LOG KLIK", &["subjudul-bagian"]);
        lbl_j.set_hexpand(true);

        let lbl_latar = buat_label("Aktifkan Latar", &["teks-sekunder"]);
        let switch_latar = gtk::Switch::new();
        switch_latar.set_valign(gtk::Align::Center);
        let btn_clear_log = gtk::Button::with_label("Bersihkan Log");
        btn_clear_log.add_css_class("btn-sekunder");

        baris_judul_log.append(&lbl_j);
        baris_judul_log.append(&lbl_latar);
        baris_judul_log.append(&switch_latar);
        baris_judul_log.append(&btn_clear_log);
        kartu_log.append(&baris_judul_log);

        let kotak_log = gtk::Box::new(gtk::Orientation::Vertical, 6);
        kartu_log.append(&kotak_log);
        isi.append(&kartu_log);

        scroll.set_child(Some(&isi));
        widget.append(&scroll);

        let data_7_hari = Rc::new(RefCell::new(Vec::new()));
        let halaman = Rc::new(Self {
            widget,
            konteks: konteks.clone(),
            data_7_hari: data_7_hari.clone(),
            label_ram_sistem,
            label_ram_sesi,
            label_ping_monitor,
            kanvas_grafik: kanvas_grafik.clone(),
            switch_latar,
            kotak_kuota,
            kotak_log,
        });

        // Draw Cairo 7-day chart
        {
            let ctx = konteks.clone();
            let d7 = data_7_hari.clone();
            kanvas_grafik.set_draw_func(move |_area, cr, w, h| {
                let pengaturan = ctx.brankas.muat_pengaturan();
                let gelap = apakah_tema_gelap(pengaturan.mode_tema);
                let tok = token_canvas(gelap);
                gambar_grafik_7_hari(cr, w as f64, h as f64, &d7.borrow(), tok);
            });
        }

        {
            let ctx = konteks.clone();
            btn_sinkron.connect_clicked(move |_| {
                let (terkirim, dilewati) = ctx.pengelola_sesi.sinkronkan_kuota_semua();
                ctx.tampilkan_toast(&format!(
                    "Sinkron latar dimulai untuk {terkirim} akun ({dilewati} tanpa cookie)"
                ));
                ctx.segarkan_semua();
            });
        }
        {
            let hal = halaman.clone();
            btn_refresh.connect_clicked(move |_| {
                hal.ukur_ping_dan_telemetri();
                hal.segarkan();
            });
        }
        {
            let ctx = konteks.clone();
            halaman.switch_latar.connect_state_set(move |_, aktif| {
                let mut p = ctx.brankas.muat_pengaturan();
                if p.auto_approve_latar_aktif != aktif {
                    p.auto_approve_latar_aktif = aktif;
                    let _ = ctx.brankas.simpan_pengaturan(p);
                    ctx.tampilkan_toast(if aktif {
                        "Auto-Approve latar diaktifkan (loop 5 detik)"
                    } else {
                        "Auto-Approve latar dimatikan"
                    });
                }
                glib::Propagation::Proceed
            });
        }
        {
            let ctx = konteks.clone();
            btn_clear_log.connect_clicked(move |_| {
                let _ = ctx.brankas.bersihkan_log_auto_approve();
                ctx.segarkan_semua();
            });
        }

        halaman.ukur_ping_dan_telemetri();
        halaman.segarkan();
        halaman
    }

    pub fn ukur_ping_dan_telemetri(&self) {
        self.label_ping_monitor.set_text("Mengukur...");
        let (tx, rx) = mpsc::channel();
        std::thread::spawn(move || {
            let _ = tx.send(jaringan::ukur_ping_muse_ms());
        });
        let lbl = self.label_ping_monitor.clone();
        glib::timeout_add_local(Duration::from_millis(60), move || match rx.try_recv() {
            Ok(Some(ms)) => {
                lbl.set_text(&format!("{ms} ms (Online)"));
                glib::ControlFlow::Break
            }
            Ok(None) => {
                lbl.set_text("Timeout / Offline");
                glib::ControlFlow::Break
            }
            Err(mpsc::TryRecvError::Empty) => glib::ControlFlow::Continue,
            Err(mpsc::TryRecvError::Disconnected) => glib::ControlFlow::Break,
        });
    }

    pub fn segarkan(self: &Rc<Self>) {
        let sys = telemetri::ukur_telemetri_sistem();
        let sesi_aktif = self.konteks.pengelola_sesi.status_semua_sesi();
        let total_webkit_mb: f32 = sesi_aktif.values().map(|s| s.ram_rss_mb).sum();
        self.label_ram_sistem.set_text(&format!(
            "{:.1} GB / {:.1} GB ({}%)",
            sys.ram_terpakai_gb, sys.ram_total_gb, sys.ram_sistem_persen
        ));
        self.label_ram_sesi.set_text(&format!(
            "{:.1} MB App | {:.1} MB WebKit ({} sesi)",
            sys.rss_aplikasi_mb,
            total_webkit_mb,
            sesi_aktif.len()
        ));

        let riwayat_7 = self.konteks.brankas.ambil_riwayat_7_hari();
        *self.data_7_hari.borrow_mut() = riwayat_7;
        self.kanvas_grafik.queue_draw();

        let peng = self.konteks.brankas.muat_pengaturan();
        if self.switch_latar.is_active() != peng.auto_approve_latar_aktif {
            self.switch_latar.set_active(peng.auto_approve_latar_aktif);
        }

        // Daftar kuota akun
        bersihkan_kotak(&self.kotak_kuota);
        let akun_list = self.konteks.brankas.muat_semua_akun();
        let peta_res = self.konteks.brankas.muat_semua_resource();

        if akun_list.is_empty() {
            self.kotak_kuota.append(&buat_label(
                "Belum ada akun terdaftar.",
                &["teks-sekunder"],
            ));
        } else {
            for akun in akun_list {
                let res = peta_res.get(&akun.id);
                let baris = gtk::Box::new(gtk::Orientation::Vertical, 6);
                baris.add_css_class("kartu-sekunder");

                let atas = gtk::Box::new(gtk::Orientation::Horizontal, 10);
                atas.append(&buat_widget_avatar(&akun, res, 38));

                let kol_nama = gtk::Box::new(gtk::Orientation::Vertical, 2);
                kol_nama.set_hexpand(true);
                kol_nama.append(&buat_label(&akun.alias, &["subjudul-bagian"]));
                let vm_teks = match res {
                    Some(r) if !r.tipe_vm.is_empty() => format!(
                        "VM: {} ({}) | {} | Sinkron: {}",
                        r.tipe_vm,
                        r.status_vm,
                        label_ringkas_proxy(&akun.proxy),
                        waktu_relatif_terakhir(r.sinkron_pada_millis)
                    ),
                    _ => format!(
                        "VM belum tersinkron | {}",
                        label_ringkas_proxy(&akun.proxy)
                    ),
                };
                kol_nama.append(&buat_label(&vm_teks, &["teks-sekunder"]));

                let opsi_approve = [
                    ModeAutoApprove::Mati,
                    ModeAutoApprove::Terfilter,
                    ModeAutoApprove::Penuh,
                ];
                let str_approve: Vec<&str> = opsi_approve.iter().map(|m| m.label()).collect();
                let dd_app = gtk::DropDown::from_strings(&str_approve);
                dd_app.set_selected(match akun.mode_auto_approve {
                    ModeAutoApprove::Mati => 0,
                    ModeAutoApprove::Terfilter => 1,
                    ModeAutoApprove::Penuh => 2,
                });
                dd_app.set_valign(gtk::Align::Center);
                {
                    let ctx = self.konteks.clone();
                    let id_akun = akun.id.clone();
                    dd_app.connect_selected_notify(move |dd| {
                        let baru = opsi_approve
                            .get(dd.selected() as usize)
                            .copied()
                            .unwrap_or(ModeAutoApprove::Mati);
                        if let Some(mut akun_edit) = ctx
                            .brankas
                            .muat_semua_akun()
                            .into_iter()
                            .find(|a| a.id == id_akun)
                        {
                            if akun_edit.mode_auto_approve != baru {
                                akun_edit.mode_auto_approve = baru;
                                let alias_t = akun_edit.alias.clone();
                                let _ = ctx.brankas.simpan_atau_perbarui_akun(akun_edit);
                                ctx.tampilkan_toast(&format!(
                                    "Auto-Approve '{alias_t}' -> {}",
                                    baru.label()
                                ));
                            }
                        }
                    });
                }

                let btn_buka = gtk::Button::with_label("Buka");
                btn_buka.add_css_class("btn-sekunder");
                btn_buka.set_valign(gtk::Align::Center);
                {
                    let ctx = self.konteks.clone();
                    let id = akun.id.clone();
                    btn_buka.connect_clicked(move |_| {
                        if let Err(e) = ctx.pengelola_sesi.buka_jendela_akun(&id) {
                            ctx.tampilkan_toast(&e);
                        }
                        ctx.segarkan_semua();
                    });
                }

                atas.append(&kol_nama);
                atas.append(&dd_app);
                atas.append(&btn_buka);
                baris.append(&atas);

                if let Some(r) = res {
                    let pb = gtk::ProgressBar::new();
                    pb.set_fraction((r.persen_kuota_mingguan.clamp(0, 100) as f64) / 100.0);
                    pb.add_css_class("bar-hijau");
                    let info_eks = match ringkasan_token_ekstra(
                        &r.total_token_ekstra,
                        &r.sisa_token_ekstra,
                        &r.info_ekstra,
                        r.persen_kuota_ekstra,
                    ) {
                        Some(k) => format!(
                            "Ekstra: sisa {} dari {} ({}%)",
                            k.sisa_teks, k.total_teks, k.persen_sisa
                        ),
                        None => "Ekstra: belum tersedia".to_string(),
                    };
                    let detail = format!(
                        "{}: {}% {} | {info_eks}",
                        if r.label_plan.is_empty() {
                            "Weekly"
                        } else {
                            &r.label_plan
                        },
                        r.persen_kuota_mingguan,
                        r.info_reset
                    );
                    baris.append(&pb);
                    baris.append(&buat_label(&detail, &["teks-sekunder"]));
                }

                self.kotak_kuota.append(&baris);
            }
        }

        // Log Auto-Approve
        bersihkan_kotak(&self.kotak_log);
        let log_list = self.konteks.brankas.muat_log_auto_approve();
        if log_list.is_empty() {
            self.kotak_log.append(&buat_label(
                "Belum ada aksi persetujuan otomatis yang tercatat.",
                &["teks-sekunder"],
            ));
        } else {
            for entri in log_list.iter().take(20) {
                let row = gtk::Box::new(gtk::Orientation::Horizontal, 8);
                row.append(&buat_label(
                    &format!("[{}] {}", entri.nama_akun, entri.label_tombol),
                    &["teks-utama"],
                ));
                let w = buat_label(
                    &waktu_relatif_terakhir(entri.waktu_millis),
                    &["teks-sekunder"],
                );
                w.set_halign(gtk::Align::End);
                w.set_hexpand(true);
                row.append(&w);
                self.kotak_log.append(&row);
            }
        }
    }
}

fn gambar_grafik_7_hari(
    cr: &gtk::cairo::Context,
    w: f64,
    h: f64,
    data: &[AktivitasHarian],
    tok: crate::tema::TokenWarnaCanvas,
) {
    cr.set_source_rgb(tok.kartu_utama.0, tok.kartu_utama.1, tok.kartu_utama.2);
    let _ = cr.paint();

    if data.is_empty() {
        return;
    }

    let maks = data
        .iter()
        .map(|d| d.jumlah_sesi)
        .max()
        .unwrap_or(1)
        .max(1) as f64;
    let pad_x = 18.0;
    let pad_top = 20.0;
    let pad_bot = 28.0;
    let area_w = (w - pad_x * 2.0).max(40.0);
    let area_h = (h - pad_top - pad_bot).max(20.0);
    let slot_w = area_w / data.len() as f64;
    let bar_w = (slot_w * 0.56).clamp(16.0, 56.0);

    // Garis dasar
    cr.set_source_rgb(tok.tinta_panel.0, tok.tinta_panel.1, tok.tinta_panel.2);
    cr.set_line_width(1.5);
    cr.move_to(pad_x, pad_top + area_h);
    cr.line_to(w - pad_x, pad_top + area_h);
    let _ = cr.stroke();

    cr.select_font_face("Sans", gtk::cairo::FontSlant::Normal, gtk::cairo::FontWeight::Bold);

    for (idx, item) in data.iter().enumerate() {
        let cx = pad_x + slot_w * (idx as f64 + 0.5);
        let x0 = cx - bar_w / 2.0;
        let rasio = (item.jumlah_sesi as f64 / maks).clamp(0.0, 1.0);
        let bh = if item.jumlah_sesi > 0 {
            (rasio * area_h).max(6.0)
        } else {
            3.0
        };
        let y0 = pad_top + area_h - bh;

        if idx + 1 == data.len() {
            cr.set_source_rgb(tok.aksen_utama.0, tok.aksen_utama.1, tok.aksen_utama.2);
        } else {
            cr.set_source_rgb(tok.tinta_panel.0, tok.tinta_panel.1, tok.tinta_panel.2);
        }
        cr.rectangle(x0, y0, bar_w, bh);
        let _ = cr.fill();

        // Nilai di atas batang
        cr.set_font_size(11.0);
        cr.set_source_rgb(tok.teks_utama.0, tok.teks_utama.1, tok.teks_utama.2);
        let val_str = item.jumlah_sesi.to_string();
        if let Ok(ext) = cr.text_extents(&val_str) {
            cr.move_to(cx - ext.width() / 2.0, y0 - 5.0);
            let _ = cr.show_text(&val_str);
        }

        // Label hari di bawah
        cr.set_source_rgb(tok.teks_sekunder.0, tok.teks_sekunder.1, tok.teks_sekunder.2);
        if let Ok(ext) = cr.text_extents(&item.label_hari) {
            cr.move_to(cx - ext.width() / 2.0, pad_top + area_h + 17.0);
            let _ = cr.show_text(&item.label_hari);
        }
    }
}
