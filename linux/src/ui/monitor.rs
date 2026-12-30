use std::cell::RefCell;
use std::f64::consts::TAU;
use std::rc::Rc;
use std::sync::mpsc;
use std::time::Duration;

use gtk::glib;
use gtk::prelude::*;

use crate::data::{jaringan, telemetri};
use crate::inti::format_kuota::ringkasan_token_ekstra;
use crate::inti::model::{AktivitasHarian, ModeAutoApprove, SnapshotKuotaHarian};
use crate::tema::{apakah_tema_gelap, token_canvas, TokenWarnaCanvas};
use crate::ui::komponen::{
    bersihkan_kotak, buat_label, buat_lencana_miring, buat_tombol_segidelapan, buat_widget_avatar_berstatus,
    bungkus_panel_koma, label_ringkas_proxy, waktu_relatif_terakhir, GayaLencana, GayaOctagon,
    KonteksApp, OpsiPanelKoma,
};

pub struct HalamanMonitor {
    pub widget: gtk::Box,
    konteks: Rc<KonteksApp>,
    data_7_hari: Rc<RefCell<Vec<AktivitasHarian>>>,
    nilai_fraksi_dot: Rc<RefCell<[f64; 3]>>,
    label_angka_ping: gtk::Label,
    label_satuan_ping: gtk::Label,
    label_jam_cek: gtk::Label,
    label_matriks_1: gtk::Label,
    label_matriks_2: gtk::Label,
    label_matriks_3: gtk::Label,
    kanvas_dot_1: gtk::DrawingArea,
    kanvas_dot_2: gtk::DrawingArea,
    kanvas_dot_3: gtk::DrawingArea,
    label_total_sesi_7h: gtk::Label,
    kanvas_grafik: gtk::DrawingArea,
    switch_latar: gtk::Switch,
    kotak_kuota: gtk::Box,
    kotak_log: gtk::Box,
    data_tren_14h: Rc<RefCell<Vec<SnapshotKuotaHarian>>>,
    kanvas_tren_14h: gtk::DrawingArea,
    kotak_audit: gtk::Box,
}

impl HalamanMonitor {
    pub fn baru(konteks: &Rc<KonteksApp>) -> Rc<Self> {
        let widget = gtk::Box::new(gtk::Orientation::Vertical, 0);

        let scroll = gtk::ScrolledWindow::builder()
            .hscrollbar_policy(gtk::PolicyType::Never)
            .vexpand(true)
            .build();

        let pembungkus = gtk::Box::new(gtk::Orientation::Vertical, 16);
        pembungkus.set_halign(gtk::Align::Fill);
        pembungkus.set_hexpand(true);
        pembungkus.set_size_request(320, -1);
        pembungkus.set_margin_top(18);
        pembungkus.set_margin_bottom(132);
        pembungkus.set_margin_start(24);
        pembungkus.set_margin_end(24);

        // Header persis LayarMonitor.kt
        let header = gtk::Box::new(gtk::Orientation::Horizontal, 12);
        let kol_h = gtk::Box::new(gtk::Orientation::Vertical, 4);
        kol_h.set_hexpand(true);
        let badge = buat_lencana_miring(konteks, "監視 TELEMETRI", GayaLencana::Merah);
        badge.set_halign(gtk::Align::Start);
        kol_h.append(&badge);
        kol_h.append(&buat_label("Monitor", &["judul-halaman"]));

        let tombol_kanan = gtk::Box::new(gtk::Orientation::Horizontal, 10);
        tombol_kanan.set_valign(gtk::Align::Center);
        let btn_sinkron = gtk::Button::with_label("Sinkron Tanpa Buka");
        btn_sinkron.add_css_class("btn-sekunder");
        let btn_refresh = buat_tombol_segidelapan(
            konteks,
            "↻",
            GayaOctagon::Standar,
            44,
            true,
            "Segarkan telemetri",
        );
        let btn_tambah = buat_tombol_segidelapan(
            konteks,
            "+",
            GayaOctagon::AksenBiru,
            44,
            true,
            "Tambah akun baru",
        );
        tombol_kanan.append(&btn_sinkron);
        tombol_kanan.append(&btn_refresh);
        tombol_kanan.append(&btn_tambah);

        header.append(&kol_h);
        header.append(&tombol_kanan);
        pembungkus.append(&header);

        // 1. Kartu Performa & Koneksi dengan 3 Dot Matrix Meters (`KartuPerformaKoneksi`)
        let isi_perf = gtk::Box::new(gtk::Orientation::Vertical, 10);
        isi_perf.set_margin_top(16);
        isi_perf.set_margin_bottom(16);
        isi_perf.set_margin_start(18);
        isi_perf.set_margin_end(18);

        let row_top = gtk::Box::new(gtk::Orientation::Horizontal, 8);
        let lbl_pk = buat_label("Performa & Koneksi", &["teks-sekunder"]);
        lbl_pk.set_hexpand(true);
        let label_jam_cek = buat_label("--:--:--", &["teks-sekunder"]);
        row_top.append(&lbl_pk);
        row_top.append(&label_jam_cek);
        isi_perf.append(&row_top);

        let row_angka = gtk::Box::new(gtk::Orientation::Horizontal, 8);
        let label_angka_ping = gtk::Label::new(Some("..."));
        let prov_big = gtk::CssProvider::new();
        prov_big.load_from_string("label { font-size: 38px; font-weight: 900; }");
        #[allow(deprecated)]
        label_angka_ping
            .style_context()
            .add_provider(&prov_big, gtk::STYLE_PROVIDER_PRIORITY_USER);
        let label_satuan_ping = buat_label("ms muse.ai", &["teks-sekunder"]);
        label_satuan_ping.set_valign(gtk::Align::End);
        label_satuan_ping.set_margin_bottom(6);
        row_angka.append(&label_angka_ping);
        row_angka.append(&label_satuan_ping);
        isi_perf.append(&row_angka);

        let row_matriks = gtk::Box::new(gtk::Orientation::Horizontal, 16);
        row_matriks.set_homogeneous(true);
        let (col_1, kanvas_dot_1, label_matriks_1) = buat_kolom_matriks_dot();
        let (col_2, kanvas_dot_2, label_matriks_2) = buat_kolom_matriks_dot();
        let (col_3, kanvas_dot_3, label_matriks_3) = buat_kolom_matriks_dot();
        row_matriks.append(&col_1);
        row_matriks.append(&col_2);
        row_matriks.append(&col_3);
        isi_perf.append(&row_matriks);
        pembungkus.append(&bungkus_panel_koma(konteks, &isi_perf, OpsiPanelKoma::default()));

        // 2. Kartu Aktivitas 7 Hari (`KartuAktivitas7Hari`)
        let isi_grafik = gtk::Box::new(gtk::Orientation::Vertical, 10);
        isi_grafik.set_margin_top(16);
        isi_grafik.set_margin_bottom(16);
        isi_grafik.set_margin_start(18);
        isi_grafik.set_margin_end(18);

        let row_g_hdr = gtk::Box::new(gtk::Orientation::Horizontal, 8);
        let kol_gh = gtk::Box::new(gtk::Orientation::Vertical, 2);
        kol_gh.set_hexpand(true);
        kol_gh.append(&buat_label("Ringkasan Mingguan", &["teks-sekunder"]));
        kol_gh.append(&buat_label("Aktivitas 7 Hari", &["subjudul-bagian"]));
        let label_total_sesi_7h = buat_label("0 sesi", &["manga-tag-gelap"]);
        label_total_sesi_7h.set_valign(gtk::Align::Center);
        row_g_hdr.append(&kol_gh);
        row_g_hdr.append(&label_total_sesi_7h);
        isi_grafik.append(&row_g_hdr);

        let kanvas_grafik = gtk::DrawingArea::builder()
            .content_height(165)
            .hexpand(true)
            .build();
        isi_grafik.append(&kanvas_grafik);
        pembungkus.append(&bungkus_panel_koma(konteks, &isi_grafik, OpsiPanelKoma::default()));

        // 3. Kartu Status & Kuota Akun
        let isi_kuota = gtk::Box::new(gtk::Orientation::Vertical, 10);
        isi_kuota.set_margin_top(16);
        isi_kuota.set_margin_bottom(16);
        isi_kuota.set_margin_start(18);
        isi_kuota.set_margin_end(18);
        isi_kuota.append(&buat_label("Status & Kuota Akun", &["subjudul-bagian"]));
        let kotak_kuota = gtk::Box::new(gtk::Orientation::Vertical, 10);
        isi_kuota.append(&kotak_kuota);
        pembungkus.append(&bungkus_panel_koma(konteks, &isi_kuota, OpsiPanelKoma::default()));

        // 4. Kartu Auto-Approve Latar + Log
        let isi_log = gtk::Box::new(gtk::Orientation::Vertical, 10);
        isi_log.set_margin_top(16);
        isi_log.set_margin_bottom(16);
        isi_log.set_margin_start(18);
        isi_log.set_margin_end(18);
        let baris_judul_log = gtk::Box::new(gtk::Orientation::Horizontal, 10);
        let lbl_j = buat_label("Auto-Approve Latar & Log", &["subjudul-bagian"]);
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
        isi_log.append(&baris_judul_log);
        let kotak_log = gtk::Box::new(gtk::Orientation::Vertical, 6);
        isi_log.append(&kotak_log);
        pembungkus.append(&bungkus_panel_koma(konteks, &isi_log, OpsiPanelKoma::default()));

        // 5. Analitik Tren Kuota 14 Hari + Ekspor CSV/JSON
        let isi_tren = gtk::Box::new(gtk::Orientation::Vertical, 10);
        isi_tren.set_margin_top(16);
        isi_tren.set_margin_bottom(16);
        isi_tren.set_margin_start(18);
        isi_tren.set_margin_end(18);
        let header_tren = gtk::Box::new(gtk::Orientation::Horizontal, 8);
        let lbl_tren = buat_label("Tren Kuota 14 Hari", &["subjudul-bagian"]);
        lbl_tren.set_hexpand(true);
        let btn_csv = gtk::Button::with_label("Ekspor CSV");
        btn_csv.add_css_class("btn-sekunder");
        let btn_json = gtk::Button::with_label("Ekspor JSON");
        btn_json.add_css_class("btn-sekunder");
        header_tren.append(&lbl_tren);
        header_tren.append(&btn_csv);
        header_tren.append(&btn_json);
        isi_tren.append(&header_tren);
        let kanvas_tren_14h = gtk::DrawingArea::new();
        kanvas_tren_14h.set_content_height(130);
        kanvas_tren_14h.set_hexpand(true);
        isi_tren.append(&kanvas_tren_14h);
        isi_tren.append(&buat_label(
            "Menampilkan rata-rata sisa kuota mingguan (%) dari snapshot harian lokal.",
            &["teks-sekunder"],
        ));
        pembungkus.append(&bungkus_panel_koma(konteks, &isi_tren, OpsiPanelKoma::default()));

        // 6. Audit Fitur Muse (Tasks, Connectors, Permissions & Interests)
        let isi_audit = gtk::Box::new(gtk::Orientation::Vertical, 8);
        isi_audit.set_margin_top(16);
        isi_audit.set_margin_bottom(16);
        isi_audit.set_margin_start(18);
        isi_audit.set_margin_end(18);
        isi_audit.append(&buat_label(
            "Audit Fitur & Privasi Muse",
            &["subjudul-bagian"],
        ));
        let kotak_audit = gtk::Box::new(gtk::Orientation::Vertical, 8);
        isi_audit.append(&kotak_audit);
        pembungkus.append(&bungkus_panel_koma(konteks, &isi_audit, OpsiPanelKoma::default()));

        scroll.set_child(Some(&pembungkus));
        widget.append(&scroll);

        let data_7_hari = Rc::new(RefCell::new(Vec::new()));
        let data_tren_14h = Rc::new(RefCell::new(Vec::new()));
        let nilai_fraksi_dot = Rc::new(RefCell::new([0.0_f64; 3]));

        let halaman = Rc::new(Self {
            widget,
            konteks: konteks.clone(),
            data_7_hari: data_7_hari.clone(),
            nilai_fraksi_dot: nilai_fraksi_dot.clone(),
            label_angka_ping,
            label_satuan_ping,
            label_jam_cek,
            label_matriks_1,
            label_matriks_2,
            label_matriks_3,
            kanvas_dot_1: kanvas_dot_1.clone(),
            kanvas_dot_2: kanvas_dot_2.clone(),
            kanvas_dot_3: kanvas_dot_3.clone(),
            label_total_sesi_7h,
            kanvas_grafik: kanvas_grafik.clone(),
            switch_latar,
            kotak_kuota,
            kotak_log,
            data_tren_14h: data_tren_14h.clone(),
            kanvas_tren_14h: kanvas_tren_14h.clone(),
            kotak_audit,
        });

        {
            let ctx = konteks.clone();
            let dt = data_tren_14h.clone();
            kanvas_tren_14h.set_draw_func(move |_a, cr, w, h| {
                let p = ctx.brankas.muat_pengaturan();
                let tok = token_canvas(apakah_tema_gelap(p.mode_tema));
                gambar_grafik_tren_14h(cr, w as f64, h as f64, &dt.borrow(), tok);
            });
        }
        {
            let ctx = konteks.clone();
            btn_csv.connect_clicked(move |_| {
                let path = ctx.brankas.dir_unduhan().join("tren_kuota_14_hari.csv");
                match ctx.brankas.ekspor_tren_csv(&path) {
                    Ok(n) => ctx.tampilkan_toast(&format!("{n} baris diekspor ke {}", path.display())),
                    Err(e) => ctx.tampilkan_toast(&e),
                }
            });
        }
        {
            let ctx = konteks.clone();
            btn_json.connect_clicked(move |_| {
                let path = ctx.brankas.dir_unduhan().join("tren_kuota_14_hari.json");
                match ctx.brankas.ekspor_tren_json(&path) {
                    Ok(n) => ctx.tampilkan_toast(&format!("{n} baris diekspor ke {}", path.display())),
                    Err(e) => ctx.tampilkan_toast(&e),
                }
            });
        }

        for (idx, area) in [(0, &kanvas_dot_1), (1, &kanvas_dot_2), (2, &kanvas_dot_3)] {
            let ctx = konteks.clone();
            let vf = nilai_fraksi_dot.clone();
            area.set_draw_func(move |_a, cr, _w, _h| {
                let p = ctx.brankas.muat_pengaturan();
                let tok = token_canvas(apakah_tema_gelap(p.mode_tema));
                let fr = vf.borrow()[idx];
                gambar_matriks_dot(cr, fr, tok);
            });
        }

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
            btn_tambah.connect_clicked(move |_| ctx.buka_dialog_akun(None));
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
        self.label_angka_ping.set_text("...");
        self.label_satuan_ping.set_text("mengukur...");
        let (tx, rx) = mpsc::channel();
        std::thread::spawn(move || {
            let _ = tx.send(jaringan::ukur_ping_muse_ms());
        });
        let l_num = self.label_angka_ping.clone();
        let l_sat = self.label_satuan_ping.clone();
        let l_jam = self.label_jam_cek.clone();
        glib::timeout_add_local(Duration::from_millis(60), move || match rx.try_recv() {
            Ok(opt) => {
                l_jam.set_text(&chrono::Local::now().format("%H:%M:%S").to_string());
                match opt {
                    Some(ms) => {
                        l_num.remove_css_class("teks-merah");
                        l_num.set_text(&ms.to_string());
                        l_sat.set_text("ms muse.ai");
                    }
                    None => {
                        l_num.add_css_class("teks-merah");
                        l_num.set_text("Offline");
                        l_sat.set_text("muse.ai");
                    }
                }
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
        let total_app_mb = sys.rss_aplikasi_mb + total_webkit_mb;

        {
            let mut vf = self.nilai_fraksi_dot.borrow_mut();
            vf[0] = (sys.ram_sistem_persen as f64 / 100.0).clamp(0.05, 1.0);
            vf[1] = (total_app_mb as f64 / 1024.0).clamp(0.05, 1.0);
            vf[2] = (sys.rss_aplikasi_mb as f64 / 512.0).clamp(0.05, 1.0);
        }
        self.label_matriks_1.set_text(&format!("{}% RAM Linux", sys.ram_sistem_persen));
        self.label_matriks_2.set_text(&format!("{:.0} MB Total", total_app_mb));
        self.label_matriks_3.set_text(&format!("{:.0} MB Proses", sys.rss_aplikasi_mb));
        self.kanvas_dot_1.queue_draw();
        self.kanvas_dot_2.queue_draw();
        self.kanvas_dot_3.queue_draw();

        let riwayat_7 = self.konteks.brankas.ambil_riwayat_7_hari();
        let total_sesi_7: i32 = riwayat_7.iter().map(|d| d.jumlah_sesi).sum();
        self.label_total_sesi_7h.set_text(&format!("{total_sesi_7} sesi"));
        *self.data_7_hari.borrow_mut() = riwayat_7;
        self.kanvas_grafik.queue_draw();

        let peng = self.konteks.brankas.muat_pengaturan();
        if self.switch_latar.is_active() != peng.auto_approve_latar_aktif {
            self.switch_latar.set_active(peng.auto_approve_latar_aktif);
        }

        bersihkan_kotak(&self.kotak_kuota);
        let akun_list = self.konteks.brankas.muat_semua_akun();
        let peta_res = self.konteks.brankas.muat_semua_resource();

        if akun_list.is_empty() {
            self.kotak_kuota.append(&buat_label(
                "Belum ada akun terdaftar.",
                &["teks-sekunder"],
            ));
        } else {
            for akun in &akun_list {
                let res = peta_res.get(&akun.id);
                let aktif_ram = sesi_aktif.contains_key(&akun.id);
                let baris = gtk::Box::new(gtk::Orientation::Vertical, 6);
                baris.add_css_class("kartu-sekunder");

                let atas = gtk::Box::new(gtk::Orientation::Horizontal, 10);
                atas.append(&buat_widget_avatar_berstatus(&akun, res, 40, aktif_ram, false));

                let kol_nama = gtk::Box::new(gtk::Orientation::Vertical, 2);
                kol_nama.set_hexpand(true);
                kol_nama.append(&buat_label(&akun.alias, &["subjudul-bagian"]));
                let vm_teks = match res {
                    Some(r) if !r.tipe_vm.is_empty() => format!(
                        "{} • VM {} ({}) • {}",
                        if aktif_ram { "Aktif" } else { "Standby" },
                        r.tipe_vm,
                        r.status_vm,
                        label_ringkas_proxy(&akun.proxy)
                    ),
                    _ => format!(
                        "{} • {} • Sinkron: {}",
                        if aktif_ram { "Aktif" } else { "Standby" },
                        label_ringkas_proxy(&akun.proxy),
                        res.map(|r| waktu_relatif_terakhir(r.sinkron_pada_millis))
                            .unwrap_or_else(|| "Belum".to_string())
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
                            "Additional: sisa {} dari {} ({}%)",
                            k.sisa_teks, k.total_teks, k.persen_sisa
                        ),
                        None => "Additional: belum tersedia".to_string(),
                    };
                    let detail = format!(
                        "{} • {} {} | Sisa {}% | {info_eks}",
                        if r.label_plan.is_empty() {
                            "Weekly"
                        } else {
                            &r.label_plan
                        },
                        r.info_reset,
                        "",
                        r.persen_kuota_mingguan,
                    );
                    baris.append(&pb);
                    baris.append(&buat_label(&detail, &["teks-sekunder"]));
                }

                self.kotak_kuota.append(&baris);
            }
        }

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

        // Perbarui Tren 14 Hari
        let tren = self.konteks.brankas.muat_tren_kuota_14_hari();
        *self.data_tren_14h.borrow_mut() = tren;
        self.kanvas_tren_14h.queue_draw();

        // Perbarui Audit Fitur & Privasi Muse
        bersihkan_kotak(&self.kotak_audit);
        if akun_list.is_empty() {
            self.kotak_audit.append(&buat_label(
                "Tambahkan akun untuk melihat hasil audit.",
                &["teks-sekunder"],
            ));
        } else {
            for akun in &akun_list {
                let res = peta_res.get(&akun.id);
                let row = gtk::Box::new(gtk::Orientation::Vertical, 2);
                row.add_css_class("kartu-tracker-dalam");
                let vid_txt = match res {
                    Some(r) if r.limit_video_aktif => format!("LIMIT VIDEO ({})", r.info_limit_video),
                    _ => "Siap Video".to_string(),
                };
                let kon_txt = res
                    .filter(|r| !r.daftar_konektor_terdeteksi.is_empty())
                    .map(|r| r.daftar_konektor_terdeteksi.join(", "))
                    .unwrap_or_else(|| "Belum terdeteksi (buka halaman Connectors/Settings)".to_string());
                let task_txt = res.map(|r| r.jumlah_tugas_terjadwal).unwrap_or(0);
                let perm_txt = res
                    .map(|r| r.izin_terdeteksi.as_str())
                    .filter(|s| !s.is_empty())
                    .unwrap_or("-");
                let interests_txt = match res.and_then(|r| r.interests_iklan_aktif) {
                    Some(true) => "AKTIF (disarankan matikan di Settings -> Data controls)",
                    Some(false) => "Nonaktif (aman)",
                    None => "Belum terdeteksi",
                };
                row.append(&buat_label(
                    &format!("{} • {}", akun.alias, vid_txt),
                    &[if res.is_some_and(|r| r.limit_video_aktif) {
                        "teks-merah"
                    } else {
                        "teks-hijau"
                    }],
                ));
                row.append(&buat_label(
                    &format!("Tugas terjadwal: {task_txt} | Izin: {perm_txt} | Interests iklan: {interests_txt}"),
                    &["teks-sekunder"],
                ));
                row.append(&buat_label(
                    &format!("Konektor: {kon_txt}"),
                    &["teks-sekunder"],
                ));
                self.kotak_audit.append(&row);
            }
        }
    }
}

fn buat_kolom_matriks_dot() -> (gtk::Box, gtk::DrawingArea, gtk::Label) {
    let col = gtk::Box::new(gtk::Orientation::Vertical, 6);
    let area = gtk::DrawingArea::new();
    area.set_content_width(96);
    area.set_content_height(46);
    let lbl = buat_label("-", &["teks-sekunder"]);
    col.append(&area);
    col.append(&lbl);
    (col, area, lbl)
}

fn gambar_matriks_dot(cr: &gtk::cairo::Context, fraksi: f64, tok: TokenWarnaCanvas) {
    let total = 15;
    let aktif = (fraksi * total as f64).round() as i32;
    let step_x = 16.0;
    let step_y = 14.0;
    for r in 0..3 {
        for c in 0..5 {
            let idx = r * 5 + c;
            let cx = 8.0 + c as f64 * step_x;
            let cy = 8.0 + r as f64 * step_y;
            if idx < aktif {
                cr.set_source_rgb(tok.aksen_tint.0, tok.aksen_tint.1, tok.aksen_tint.2);
            } else {
                cr.set_source_rgb(tok.batas_halus.0, tok.batas_halus.1, tok.batas_halus.2);
            }
            cr.arc(cx, cy, 4.4, 0.0, TAU);
            let _ = cr.fill();
        }
    }
}

fn gambar_grafik_7_hari(
    cr: &gtk::cairo::Context,
    w: f64,
    h: f64,
    data: &[AktivitasHarian],
    tok: TokenWarnaCanvas,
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
    let pad_x = 14.0;
    let pad_top = 8.0;
    let pad_bot = 26.0;
    let area_w = (w - pad_x * 2.0).max(40.0);
    let area_h = (h - pad_top - pad_bot).max(20.0);
    let slot_w = area_w / data.len() as f64;
    let bar_w = (slot_w * 0.68).clamp(24.0, 62.0);

    cr.select_font_face("Sans", gtk::cairo::FontSlant::Normal, gtk::cairo::FontWeight::Bold);

    for (idx, item) in data.iter().enumerate() {
        let cx = pad_x + slot_w * (idx as f64 + 0.5);
        let x0 = cx - bar_w / 2.0;

        // Track background penuh bergaya pill Android Monitor
        cr.set_source_rgb(tok.kartu_sekunder.0, tok.kartu_sekunder.1, tok.kartu_sekunder.2);
        cr.rectangle(x0, pad_top, bar_w, area_h);
        let _ = cr.fill_preserve();
        cr.set_source_rgb(tok.tinta_panel.0, tok.tinta_panel.1, tok.tinta_panel.2);
        cr.set_line_width(1.2);
        let _ = cr.stroke();

        let rasio = (item.jumlah_sesi as f64 / maks).clamp(0.0, 1.0);
        let bh = if item.jumlah_sesi > 0 {
            (rasio * area_h).max(22.0)
        } else {
            0.0
        };
        if bh > 0.0 {
            let y0 = pad_top + area_h - bh;
            if idx + 1 == data.len() {
                cr.set_source_rgb(tok.aksen_tint.0, tok.aksen_tint.1, tok.aksen_tint.2);
            } else {
                cr.set_source_rgb(tok.tinta_panel.0, tok.tinta_panel.1, tok.tinta_panel.2);
            }
            cr.rectangle(x0, y0, bar_w, bh);
            let _ = cr.fill();
        }

        // Angka di dalam bagian bawah bar
        cr.set_font_size(11.0);
        if item.jumlah_sesi > 0 {
            cr.set_source_rgb(1.0, 1.0, 1.0);
        } else {
            cr.set_source_rgb(tok.teks_sekunder.0, tok.teks_sekunder.1, tok.teks_sekunder.2);
        }
        let val_str = item.jumlah_sesi.to_string();
        if let Ok(ext) = cr.text_extents(&val_str) {
            cr.move_to(cx - ext.width() / 2.0, pad_top + area_h - 8.0);
            let _ = cr.show_text(&val_str);
        }

        // Label hari di bawah
        if idx + 1 == data.len() {
            cr.set_source_rgb(tok.teks_utama.0, tok.teks_utama.1, tok.teks_utama.2);
        } else {
            cr.set_source_rgb(tok.teks_sekunder.0, tok.teks_sekunder.1, tok.teks_sekunder.2);
        }
        if let Ok(ext) = cr.text_extents(&item.label_hari) {
            cr.move_to(cx - ext.width() / 2.0, pad_top + area_h + 18.0);
            let _ = cr.show_text(&item.label_hari);
        }
    }
}

fn gambar_grafik_tren_14h(
    cr: &gtk::cairo::Context,
    w: f64,
    h: f64,
    data: &[SnapshotKuotaHarian],
    tok: TokenWarnaCanvas,
) {
    cr.set_source_rgb(tok.kartu_utama.0, tok.kartu_utama.1, tok.kartu_utama.2);
    let _ = cr.paint();

    if data.is_empty() {
        cr.set_source_rgb(tok.teks_sekunder.0, tok.teks_sekunder.1, tok.teks_sekunder.2);
        cr.select_font_face("Sans", gtk::cairo::FontSlant::Normal, gtk::cairo::FontWeight::Normal);
        cr.set_font_size(12.0);
        cr.move_to(14.0, h * 0.52);
        let _ = cr.show_text("Belum ada snapshot kuota harian. Sinkronkan akun untuk mulai merekam tren.");
        return;
    }

    let mut per_tgl: std::collections::BTreeMap<String, (i64, i64)> = std::collections::BTreeMap::new();
    for s in data {
        if s.persen_mingguan >= 0 {
            let e = per_tgl.entry(s.tanggal_iso.clone()).or_insert((0, 0));
            e.0 += s.persen_mingguan as i64;
            e.1 += 1;
        }
    }
    let titik: Vec<(String, f64)> = per_tgl
        .into_iter()
        .map(|(t, (sum, cnt))| (t, (sum as f64) / (cnt.max(1) as f64)))
        .collect();
    if titik.is_empty() {
        return;
    }

    let pad_x = 12.0;
    let pad_top = 12.0;
    let pad_bot = 24.0;
    let area_w = (w - pad_x * 2.0).max(40.0);
    let area_h = (h - pad_top - pad_bot).max(24.0);
    let slot_w = area_w / titik.len() as f64;
    let bar_w = (slot_w * 0.65).clamp(12.0, 44.0);

    cr.select_font_face("Sans", gtk::cairo::FontSlant::Normal, gtk::cairo::FontWeight::Bold);
    for (idx, (tgl, rata)) in titik.iter().enumerate() {
        let cx = pad_x + slot_w * (idx as f64 + 0.5);
        let x0 = cx - bar_w / 2.0;
        let bh = ((rata / 100.0).clamp(0.0, 1.0) * area_h).max(6.0);
        let y0 = pad_top + area_h - bh;

        cr.set_source_rgb(tok.kartu_sekunder.0, tok.kartu_sekunder.1, tok.kartu_sekunder.2);
        cr.rectangle(x0, pad_top, bar_w, area_h);
        let _ = cr.fill();

        cr.set_source_rgb(tok.aksen_tint.0, tok.aksen_tint.1, tok.aksen_tint.2);
        cr.rectangle(x0, y0, bar_w, bh);
        let _ = cr.fill();

        let pendek = if tgl.len() >= 10 { &tgl[5..10] } else { tgl.as_str() };
        cr.set_source_rgb(tok.teks_sekunder.0, tok.teks_sekunder.1, tok.teks_sekunder.2);
        cr.set_font_size(9.5);
        if let Ok(ext) = cr.text_extents(pendek) {
            cr.move_to(cx - ext.width() / 2.0, pad_top + area_h + 16.0);
            let _ = cr.show_text(pendek);
        }
    }
}
