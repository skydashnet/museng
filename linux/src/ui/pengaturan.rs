use std::cell::RefCell;
use std::path::PathBuf;
use std::rc::Rc;
use std::sync::mpsc;
use std::time::Duration;

use gtk::{gio, glib};
use gtk::prelude::*;

use crate::data::jaringan;
use crate::inti::fitur_muse::buat_kunci_relay_b64;
use crate::inti::kripto;
use crate::inti::model::{
    InfoPembaruan, ModeTema, NAMA_REPO_GITHUB, PEMILIK_REPO_GITHUB, VERSI_APLIKASI_LINUX,
};
use crate::tema::terapkan_css_tema;
use crate::ui::komponen::{
    bersihkan_kotak, buat_kontrol_segmen_manga, buat_label, buat_lencana_miring,
    buat_tombol_segidelapan, bungkus_panel_koma, GayaLencana, GayaOctagon, KonteksApp,
    OpsiPanelKoma,
};

pub struct HalamanPengaturan {
    pub widget: gtk::Box,
    konteks: Rc<KonteksApp>,
    wadah_segmen_tema: gtk::Box,
    entry_boss: gtk::Entry,
    lbl_status_pin: gtk::Label,
    btn_ubah_pin: gtk::Button,
    btn_hapus_pin: gtk::Button,
    lbl_pembaruan: gtk::Label,
    btn_buka_rilis: gtk::Button,
    info_pembaruan_terakhir: Rc<RefCell<Option<InfoPembaruan>>>,
    switch_handoff: gtk::Switch,
    entry_webdav_url: gtk::Entry,
    entry_webdav_file: gtk::Entry,
    entry_webdav_user: gtk::Entry,
    entry_webdav_pass: gtk::PasswordEntry,
    entry_glimmer_url: gtk::Entry,
    entry_glimmer_model: gtk::Entry,
    entry_glimmer_key: gtk::PasswordEntry,
    switch_glimmer_aktif: gtk::Switch,
    switch_glimmer_kantor: gtk::Switch,
    switch_relay: gtk::Switch,
    entry_relay_port: gtk::Entry,
    lbl_relay_url: gtk::Label,
}

impl HalamanPengaturan {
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

        let header = gtk::Box::new(gtk::Orientation::Horizontal, 12);
        let kol_h = gtk::Box::new(gtk::Orientation::Vertical, 4);
        kol_h.set_hexpand(true);
        let badge = buat_lencana_miring(konteks, "設定 KONFIGURASI", GayaLencana::Merah);
        badge.set_halign(gtk::Align::Start);
        kol_h.append(&badge);
        kol_h.append(&buat_label("Pengaturan", &["judul-halaman"]));

        let btn_tambah = buat_tombol_segidelapan(
            konteks,
            "+",
            GayaOctagon::AksenBiru,
            44,
            true,
            "Tambah akun baru",
        );
        btn_tambah.set_valign(gtk::Align::Center);
        header.append(&kol_h);
        header.append(&btn_tambah);
        pembungkus.append(&header);

        // 1. Kartu Tema & Tampilan Manga
        let isi_tema = gtk::Box::new(gtk::Orientation::Vertical, 10);
        isi_tema.set_margin_top(16);
        isi_tema.set_margin_bottom(16);
        isi_tema.set_margin_start(18);
        isi_tema.set_margin_end(18);
        isi_tema.append(&buat_label("Tema Tampilan (Manga & AMOLED)", &["subjudul-bagian"]));
        isi_tema.append(&buat_label(
            "Pilih mode Terang (Kertas Manga Krem), Gelap (AMOLED Hitam Pekat), atau ikuti sistem Linux.",
            &["teks-sekunder"],
        ));
        let wadah_segmen_tema = gtk::Box::new(gtk::Orientation::Vertical, 0);
        isi_tema.append(&wadah_segmen_tema);
        pembungkus.append(&bungkus_panel_koma(konteks, &isi_tema, OpsiPanelKoma::default()));

        // 2. Kartu Identitas Boss Kantor
        let isi_boss = gtk::Box::new(gtk::Orientation::Vertical, 10);
        isi_boss.set_margin_top(16);
        isi_boss.set_margin_bottom(16);
        isi_boss.set_margin_start(18);
        isi_boss.set_margin_end(18);
        isi_boss.append(&buat_label("Identitas Pemberi Misi Kantor", &["subjudul-bagian"]));
        isi_boss.append(&buat_label(
            "Nama sapaan Anda di transkrip rapat dan instruksi tim AI Kantor.",
            &["teks-sekunder"],
        ));
        let baris_boss = gtk::Box::new(gtk::Orientation::Horizontal, 8);
        let entry_boss = gtk::Entry::builder()
            .placeholder_text("Mis. Boss Skydash")
            .hexpand(true)
            .build();
        let btn_simpan_boss = gtk::Button::with_label("SIMPAN NAMA");
        btn_simpan_boss.add_css_class("btn-utama");
        baris_boss.append(&entry_boss);
        baris_boss.append(&btn_simpan_boss);
        isi_boss.append(&baris_boss);
        pembungkus.append(&bungkus_panel_koma(konteks, &isi_boss, OpsiPanelKoma::default()));

        // 3. Kartu Kunci PIN Brankas
        let isi_pin = gtk::Box::new(gtk::Orientation::Vertical, 10);
        isi_pin.set_margin_top(16);
        isi_pin.set_margin_bottom(16);
        isi_pin.set_margin_start(18);
        isi_pin.set_margin_end(18);
        isi_pin.append(&buat_label("Kunci Keamanan PIN Brankas", &["subjudul-bagian"]));
        let lbl_status_pin = buat_label("Status PIN: -", &["teks-sekunder"]);
        isi_pin.append(&lbl_status_pin);
        let baris_pin = gtk::Box::new(gtk::Orientation::Horizontal, 8);
        let btn_ubah_pin = gtk::Button::with_label("PASANG / UBAH PIN");
        btn_ubah_pin.add_css_class("btn-utama");
        let btn_hapus_pin = gtk::Button::with_label("Nonaktifkan PIN");
        btn_hapus_pin.add_css_class("btn-bahaya");
        baris_pin.append(&btn_ubah_pin);
        baris_pin.append(&btn_hapus_pin);
        isi_pin.append(&baris_pin);
        pembungkus.append(&bungkus_panel_koma(konteks, &isi_pin, OpsiPanelKoma::default()));

        // 4. Kartu Ekspor & Impor .musebak
        let isi_bak = gtk::Box::new(gtk::Orientation::Vertical, 10);
        isi_bak.set_margin_top(16);
        isi_bak.set_margin_bottom(16);
        isi_bak.set_margin_start(18);
        isi_bak.set_margin_end(18);
        isi_bak.append(&buat_label("Cadangan Terenkripsi (.musebak)", &["subjudul-bagian"]));
        isi_bak.append(&buat_label(
            "Format AES-256-GCM (MUSEVAULT_BAK_V1) yang kompatibel penuh lintas Android dan Desktop Linux.",
            &["teks-sekunder"],
        ));
        let baris_bak = gtk::Box::new(gtk::Orientation::Horizontal, 8);
        let btn_ekspor = gtk::Button::with_label("EKSPOR .MUSEBAK");
        btn_ekspor.add_css_class("btn-utama");
        let btn_impor_gabung = gtk::Button::with_label("Impor & Gabung");
        btn_impor_gabung.add_css_class("btn-sekunder");
        let btn_impor_timpa = gtk::Button::with_label("Impor & Timpa Semua");
        btn_impor_timpa.add_css_class("btn-bahaya");
        baris_bak.append(&btn_ekspor);
        baris_bak.append(&btn_impor_gabung);
        baris_bak.append(&btn_impor_timpa);
        isi_bak.append(&baris_bak);
        pembungkus.append(&bungkus_panel_koma(konteks, &isi_bak, OpsiPanelKoma::default()));

        // 4b. Auto-Handoff Kuota Kantor
        let isi_handoff = gtk::Box::new(gtk::Orientation::Horizontal, 12);
        isi_handoff.set_margin_top(14);
        isi_handoff.set_margin_bottom(14);
        isi_handoff.set_margin_start(18);
        isi_handoff.set_margin_end(18);
        let kol_ho = gtk::Box::new(gtk::Orientation::Vertical, 2);
        kol_ho.set_hexpand(true);
        kol_ho.append(&buat_label("Estafet Kuota Otomatis (Kantor)", &["subjudul-bagian"]));
        kol_ho.append(&buat_label(
            "Otomatis alihkan giliran Kantor ke akun cadangan berikutnya saat kuota habis atau kena limit video.",
            &["teks-sekunder"],
        ));
        let switch_handoff = gtk::Switch::new();
        switch_handoff.set_valign(gtk::Align::Center);
        isi_handoff.append(&kol_ho);
        isi_handoff.append(&switch_handoff);
        pembungkus.append(&bungkus_panel_koma(konteks, &isi_handoff, OpsiPanelKoma::default()));

        // 4c. Sinkronisasi WebDAV Terenkripsi (.musebak)
        let isi_wd = gtk::Box::new(gtk::Orientation::Vertical, 8);
        isi_wd.set_margin_top(16);
        isi_wd.set_margin_bottom(16);
        isi_wd.set_margin_start(18);
        isi_wd.set_margin_end(18);
        isi_wd.append(&buat_label("Sinkronisasi WebDAV (.musebak)", &["subjudul-bagian"]));
        isi_wd.append(&buat_label(
            "Unggah atau gabung cadangan terenkripsi lintas perangkat via server WebDAV pribadi.",
            &["teks-sekunder"],
        ));
        let entry_webdav_url = gtk::Entry::builder()
            .placeholder_text("https://cloud.example.com/remote.php/dav/files/user/skymuse")
            .build();
        let entry_webdav_file = gtk::Entry::builder()
            .placeholder_text("skymuse_backup.musebak")
            .build();
        let baris_wd_auth = gtk::Box::new(gtk::Orientation::Horizontal, 8);
        let entry_webdav_user = gtk::Entry::builder()
            .placeholder_text("Username (opsional)")
            .hexpand(true)
            .build();
        let entry_webdav_pass = gtk::PasswordEntry::builder()
            .placeholder_text("Password / Token WebDAV")
            .show_peek_icon(true)
            .hexpand(true)
            .build();
        baris_wd_auth.append(&entry_webdav_user);
        baris_wd_auth.append(&entry_webdav_pass);
        let entry_wd_musebak_pass = gtk::PasswordEntry::builder()
            .placeholder_text("Kata sandi enkripsi .musebak (min. 4 karakter)")
            .show_peek_icon(true)
            .build();
        let baris_wd_btn = gtk::Box::new(gtk::Orientation::Horizontal, 8);
        let btn_wd_simpan = gtk::Button::with_label("Simpan");
        btn_wd_simpan.add_css_class("btn-sekunder");
        let btn_wd_unggah = gtk::Button::with_label("UNGGAH");
        btn_wd_unggah.add_css_class("btn-utama");
        let btn_wd_unduh = gtk::Button::with_label("Unduh & Gabung");
        btn_wd_unduh.add_css_class("btn-sekunder");
        baris_wd_btn.append(&btn_wd_simpan);
        baris_wd_btn.append(&btn_wd_unggah);
        baris_wd_btn.append(&btn_wd_unduh);
        isi_wd.append(&entry_webdav_url);
        isi_wd.append(&entry_webdav_file);
        isi_wd.append(&baris_wd_auth);
        isi_wd.append(&entry_wd_musebak_pass);
        isi_wd.append(&baris_wd_btn);
        pembungkus.append(&bungkus_panel_koma(konteks, &isi_wd, OpsiPanelKoma::default()));

        // 4d. Endpoint Lokal Muse Glimmer 1.5 (muse-inference OpenAI-compatible)
        let isi_gl = gtk::Box::new(gtk::Orientation::Vertical, 8);
        isi_gl.set_margin_top(16);
        isi_gl.set_margin_bottom(16);
        isi_gl.set_margin_start(18);
        isi_gl.set_margin_end(18);
        isi_gl.append(&buat_label("Endpoint Lokal Muse Glimmer 1.5", &["subjudul-bagian"]));
        isi_gl.append(&buat_label(
            "Hubungkan muse-inference / vLLM / llama.cpp OpenAI-compatible sebagai fallback lokal Kantor.",
            &["teks-sekunder"],
        ));
        let baris_gl_sw = gtk::Box::new(gtk::Orientation::Horizontal, 10);
        let switch_glimmer_aktif = gtk::Switch::new();
        let switch_glimmer_kantor = gtk::Switch::new();
        baris_gl_sw.append(&buat_label("Aktif", &["teks-utama"]));
        baris_gl_sw.append(&switch_glimmer_aktif);
        baris_gl_sw.append(&buat_label("Pakai fallback di Kantor", &["teks-utama"]));
        baris_gl_sw.append(&switch_glimmer_kantor);
        let entry_glimmer_url = gtk::Entry::builder()
            .placeholder_text("http://127.0.0.1:8080/v1")
            .build();
        let entry_glimmer_model = gtk::Entry::builder()
            .placeholder_text("Muse-Glimmer-1.5-30B")
            .build();
        let entry_glimmer_key = gtk::PasswordEntry::builder()
            .placeholder_text("API Key lokal (opsional)")
            .show_peek_icon(true)
            .build();
        let baris_gl_btn = gtk::Box::new(gtk::Orientation::Horizontal, 8);
        let btn_gl_simpan = gtk::Button::with_label("Simpan");
        btn_gl_simpan.add_css_class("btn-utama");
        let btn_gl_tes = gtk::Button::with_label("Tes Koneksi");
        btn_gl_tes.add_css_class("btn-sekunder");
        baris_gl_btn.append(&btn_gl_simpan);
        baris_gl_btn.append(&btn_gl_tes);
        isi_gl.append(&baris_gl_sw);
        isi_gl.append(&entry_glimmer_url);
        isi_gl.append(&entry_glimmer_model);
        isi_gl.append(&entry_glimmer_key);
        isi_gl.append(&baris_gl_btn);
        pembungkus.append(&bungkus_panel_koma(konteks, &isi_gl, OpsiPanelKoma::default()));

        // 4e. Mobile Relay PWA E2EE (LAN / Tailscale)
        let isi_rm = gtk::Box::new(gtk::Orientation::Vertical, 8);
        isi_rm.set_margin_top(16);
        isi_rm.set_margin_bottom(16);
        isi_rm.set_margin_start(18);
        isi_rm.set_margin_end(18);
        isi_rm.append(&buat_label("Mobile Relay PWA (E2EE AES-256)", &["subjudul-bagian"]));
        isi_rm.append(&buat_label(
            "Pantau kuota dan ganti akun dari browser HP lewat LAN atau Tailscale terenkripsi.",
            &["teks-sekunder"],
        ));
        let baris_rm = gtk::Box::new(gtk::Orientation::Horizontal, 10);
        let switch_relay = gtk::Switch::new();
        let entry_relay_port = gtk::Entry::builder()
            .placeholder_text("8787")
            .width_chars(7)
            .build();
        let btn_rm_terapkan = gtk::Button::with_label("TERAPKAN");
        btn_rm_terapkan.add_css_class("btn-utama");
        let btn_rm_kunci = gtk::Button::with_label("Putar Kunci");
        btn_rm_kunci.add_css_class("btn-sekunder");
        baris_rm.append(&buat_label("Aktif", &["teks-utama"]));
        baris_rm.append(&switch_relay);
        baris_rm.append(&buat_label("Port:", &["teks-sekunder"]));
        baris_rm.append(&entry_relay_port);
        baris_rm.append(&btn_rm_terapkan);
        baris_rm.append(&btn_rm_kunci);
        let lbl_relay_url = buat_label("Relay nonaktif.", &["teks-sekunder"]);
        lbl_relay_url.set_selectable(true);
        lbl_relay_url.set_wrap(true);
        isi_rm.append(&baris_rm);
        isi_rm.append(&lbl_relay_url);
        pembungkus.append(&bungkus_panel_koma(konteks, &isi_rm, OpsiPanelKoma::default()));

        // 5. Kartu Pembaruan GitHub Releases
        let isi_upd = gtk::Box::new(gtk::Orientation::Vertical, 10);
        isi_upd.set_margin_top(16);
        isi_upd.set_margin_bottom(16);
        isi_upd.set_margin_start(18);
        isi_upd.set_margin_end(18);
        isi_upd.append(&buat_label("Pembaruan & Versi Aplikasi", &["subjudul-bagian"]));
        isi_upd.append(&buat_label(
            &format!(
                "SkyMuse Management Desktop Linux v{VERSI_APLIKASI_LINUX} • github.com/{PEMILIK_REPO_GITHUB}/{NAMA_REPO_GITHUB}"
            ),
            &["teks-sekunder"],
        ));
        let lbl_pembaruan = buat_label("Belum memeriksa pembaruan.", &["teks-utama"]);
        isi_upd.append(&lbl_pembaruan);
        let baris_upd = gtk::Box::new(gtk::Orientation::Horizontal, 8);
        let btn_cek_upd = gtk::Button::with_label("CEK PEMBARUAN RILIS");
        btn_cek_upd.add_css_class("btn-utama");
        let btn_buka_rilis = gtk::Button::with_label("Buka Halaman Rilis");
        btn_buka_rilis.add_css_class("btn-sekunder");
        btn_buka_rilis.set_visible(false);
        baris_upd.append(&btn_cek_upd);
        baris_upd.append(&btn_buka_rilis);
        isi_upd.append(&baris_upd);
        pembungkus.append(&bungkus_panel_koma(konteks, &isi_upd, OpsiPanelKoma::default()));

        scroll.set_child(Some(&pembungkus));
        widget.append(&scroll);

        let info_pembaruan_terakhir = Rc::new(RefCell::new(None));
        let halaman = Rc::new(Self {
            widget,
            konteks: konteks.clone(),
            wadah_segmen_tema,
            entry_boss: entry_boss.clone(),
            lbl_status_pin,
            btn_ubah_pin: btn_ubah_pin.clone(),
            btn_hapus_pin: btn_hapus_pin.clone(),
            lbl_pembaruan: lbl_pembaruan.clone(),
            btn_buka_rilis: btn_buka_rilis.clone(),
            info_pembaruan_terakhir: info_pembaruan_terakhir.clone(),
            switch_handoff: switch_handoff.clone(),
            entry_webdav_url: entry_webdav_url.clone(),
            entry_webdav_file: entry_webdav_file.clone(),
            entry_webdav_user: entry_webdav_user.clone(),
            entry_webdav_pass: entry_webdav_pass.clone(),
            entry_glimmer_url: entry_glimmer_url.clone(),
            entry_glimmer_model: entry_glimmer_model.clone(),
            entry_glimmer_key: entry_glimmer_key.clone(),
            switch_glimmer_aktif: switch_glimmer_aktif.clone(),
            switch_glimmer_kantor: switch_glimmer_kantor.clone(),
            switch_relay: switch_relay.clone(),
            entry_relay_port: entry_relay_port.clone(),
            lbl_relay_url: lbl_relay_url.clone(),
        });

        {
            let ctx = konteks.clone();
            switch_handoff.connect_state_set(move |_, aktif| {
                let mut p = ctx.brankas.muat_pengaturan();
                if p.auto_handoff_kuota != aktif {
                    p.auto_handoff_kuota = aktif;
                    let _ = ctx.brankas.simpan_pengaturan(p);
                }
                glib::Propagation::Proceed
            });
        }
        {
            let hal = halaman.clone();
            btn_wd_simpan.connect_clicked(move |_| {
                let mut p = hal.konteks.brankas.muat_pengaturan();
                p.webdav.url_endpoint = hal.entry_webdav_url.text().trim().to_string();
                p.webdav.nama_file = hal.entry_webdav_file.text().trim().to_string();
                p.webdav.nama_pengguna = hal.entry_webdav_user.text().trim().to_string();
                p.webdav.kata_sandi = hal.entry_webdav_pass.text().to_string();
                p.webdav.aktif = !p.webdav.url_endpoint.is_empty();
                let _ = hal.konteks.brankas.simpan_pengaturan(p);
                hal.konteks.tampilkan_toast("Pengaturan WebDAV disimpan.");
            });
        }
        {
            let hal = halaman.clone();
            let e_sandi = entry_wd_musebak_pass.clone();
            btn_wd_unggah.connect_clicked(move |_| {
                let sandi = e_sandi.text().to_string();
                let mut p = hal.konteks.brankas.muat_pengaturan();
                p.webdav.url_endpoint = hal.entry_webdav_url.text().trim().to_string();
                p.webdav.nama_file = hal.entry_webdav_file.text().trim().to_string();
                p.webdav.nama_pengguna = hal.entry_webdav_user.text().trim().to_string();
                p.webdav.kata_sandi = hal.entry_webdav_pass.text().to_string();
                let _ = hal.konteks.brankas.simpan_pengaturan(p.clone());
                let (bytes, jml) = match hal.konteks.brankas.ekspor_cadangan_bytes(&sandi) {
                    Ok(v) => v,
                    Err(e) => {
                        hal.konteks.tampilkan_toast(&e);
                        return;
                    }
                };
                let (tx, rx) = mpsc::channel();
                std::thread::spawn(move || {
                    let _ = tx.send(jaringan::webdav_unggah_cadangan(&p.webdav, &bytes));
                });
                let ctx = hal.konteks.clone();
                glib::timeout_add_local(Duration::from_millis(80), move || match rx.try_recv() {
                    Ok(Ok(msg)) => {
                        ctx.tampilkan_toast(&format!("{jml} akun: {msg}"));
                        glib::ControlFlow::Break
                    }
                    Ok(Err(e)) => {
                        ctx.tampilkan_toast(&e);
                        glib::ControlFlow::Break
                    }
                    Err(mpsc::TryRecvError::Empty) => glib::ControlFlow::Continue,
                    Err(mpsc::TryRecvError::Disconnected) => glib::ControlFlow::Break,
                });
            });
        }
        {
            let hal = halaman.clone();
            let e_sandi = entry_wd_musebak_pass.clone();
            btn_wd_unduh.connect_clicked(move |_| {
                let sandi = e_sandi.text().to_string();
                let mut p = hal.konteks.brankas.muat_pengaturan();
                p.webdav.url_endpoint = hal.entry_webdav_url.text().trim().to_string();
                p.webdav.nama_file = hal.entry_webdav_file.text().trim().to_string();
                p.webdav.nama_pengguna = hal.entry_webdav_user.text().trim().to_string();
                p.webdav.kata_sandi = hal.entry_webdav_pass.text().to_string();
                let _ = hal.konteks.brankas.simpan_pengaturan(p.clone());
                let (tx, rx) = mpsc::channel();
                std::thread::spawn(move || {
                    let _ = tx.send(jaringan::webdav_unduh_cadangan(&p.webdav));
                });
                let ctx = hal.konteks.clone();
                glib::timeout_add_local(Duration::from_millis(80), move || match rx.try_recv() {
                    Ok(Ok(bytes)) => {
                        match ctx.brankas.impor_cadangan_bytes(&bytes, &sandi, true) {
                            Ok(jml) => {
                                ctx.tampilkan_toast(&format!("{jml} akun digabung dari WebDAV"));
                                ctx.segarkan_semua();
                            }
                            Err(e) => ctx.tampilkan_toast(&e),
                        }
                        glib::ControlFlow::Break
                    }
                    Ok(Err(e)) => {
                        ctx.tampilkan_toast(&e);
                        glib::ControlFlow::Break
                    }
                    Err(mpsc::TryRecvError::Empty) => glib::ControlFlow::Continue,
                    Err(mpsc::TryRecvError::Disconnected) => glib::ControlFlow::Break,
                });
            });
        }
        {
            let hal = halaman.clone();
            btn_gl_simpan.connect_clicked(move |_| {
                let mut p = hal.konteks.brankas.muat_pengaturan();
                p.glimmer_lokal.aktif = hal.switch_glimmer_aktif.is_active();
                p.glimmer_lokal.gunakan_di_kantor = hal.switch_glimmer_kantor.is_active();
                p.glimmer_lokal.url_base = hal.entry_glimmer_url.text().trim().to_string();
                p.glimmer_lokal.nama_model = hal.entry_glimmer_model.text().trim().to_string();
                p.glimmer_lokal.api_key = hal.entry_glimmer_key.text().to_string();
                let _ = hal.konteks.brankas.simpan_pengaturan(p);
                hal.konteks.tampilkan_toast("Endpoint Muse Glimmer lokal disimpan.");
            });
        }
        {
            let hal = halaman.clone();
            btn_gl_tes.connect_clicked(move |_| {
                let mut cfg = hal.konteks.brankas.muat_pengaturan().glimmer_lokal;
                cfg.url_base = hal.entry_glimmer_url.text().trim().to_string();
                cfg.nama_model = hal.entry_glimmer_model.text().trim().to_string();
                cfg.api_key = hal.entry_glimmer_key.text().to_string();
                let (tx, rx) = mpsc::channel();
                std::thread::spawn(move || {
                    let _ = tx.send(jaringan::uji_endpoint_glimmer(&cfg));
                });
                let ctx = hal.konteks.clone();
                glib::timeout_add_local(Duration::from_millis(80), move || match rx.try_recv() {
                    Ok(Ok((_, msg))) => {
                        ctx.tampilkan_toast(&msg);
                        glib::ControlFlow::Break
                    }
                    Ok(Err(e)) => {
                        ctx.tampilkan_toast(&e);
                        glib::ControlFlow::Break
                    }
                    Err(mpsc::TryRecvError::Empty) => glib::ControlFlow::Continue,
                    Err(mpsc::TryRecvError::Disconnected) => glib::ControlFlow::Break,
                });
            });
        }
        {
            let hal = halaman.clone();
            btn_rm_terapkan.connect_clicked(move |_| {
                let mut p = hal.konteks.brankas.muat_pengaturan();
                p.relay_mobile.aktif = hal.switch_relay.is_active();
                p.relay_mobile.port = hal.entry_relay_port.text().trim().parse::<u16>().unwrap_or(8787);
                if p.relay_mobile.token_kunci_b64.trim().is_empty() {
                    p.relay_mobile.token_kunci_b64 = buat_kunci_relay_b64();
                }
                let _ = hal.konteks.brankas.simpan_pengaturan(p);
                match hal.konteks.terapkan_status_relay_mobile() {
                    Ok(Some(url)) => {
                        hal.lbl_relay_url.set_text(&format!("Pairing URL: {url}"));
                        hal.konteks.tampilkan_toast("Mobile Relay PWA E2EE aktif.");
                    }
                    Ok(None) => {
                        hal.lbl_relay_url.set_text("Relay nonaktif.");
                        hal.konteks.tampilkan_toast("Mobile Relay dimatikan.");
                    }
                    Err(e) => hal.konteks.tampilkan_toast(&format!("Relay gagal: {e}")),
                }
            });
        }
        {
            let hal = halaman.clone();
            btn_rm_kunci.connect_clicked(move |_| {
                let mut p = hal.konteks.brankas.muat_pengaturan();
                p.relay_mobile.token_kunci_b64 = buat_kunci_relay_b64();
                let _ = hal.konteks.brankas.simpan_pengaturan(p);
                match hal.konteks.terapkan_status_relay_mobile() {
                    Ok(Some(url)) => hal.lbl_relay_url.set_text(&format!("Pairing URL baru: {url}")),
                    Ok(None) => hal.lbl_relay_url.set_text("Kunci baru dibuat. Aktifkan Relay untuk mulai."),
                    Err(e) => hal.konteks.tampilkan_toast(&e),
                }
                hal.konteks.tampilkan_toast("Kunci E2EE relay diputar.");
            });
        }

        {
            let ctx = konteks.clone();
            btn_tambah.connect_clicked(move |_| ctx.buka_dialog_akun(None));
        }

        {
            let ctx = konteks.clone();
            let ent = entry_boss.clone();
            btn_simpan_boss.connect_clicked(move |_| {
                let nama = ent.text().trim().to_string();
                if nama.is_empty() {
                    ctx.tampilkan_toast("Nama Boss tidak boleh kosong");
                    return;
                }
                let mut p = ctx.brankas.muat_pengaturan();
                p.nama_pemberi_misi = nama.clone();
                if let Err(err) = ctx.brankas.simpan_pengaturan(p) {
                    ctx.tampilkan_toast(&format!("Gagal menyimpan: {err}"));
                } else {
                    ctx.tampilkan_toast(&format!("Nama Pemberi Misi diubah menjadi '{nama}'"));
                    ctx.segarkan_semua();
                }
            });
        }

        {
            let hal = halaman.clone();
            btn_ubah_pin.connect_clicked(move |_| tampilkan_dialog_atur_pin(&hal.konteks, false));
        }
        {
            let hal = halaman.clone();
            btn_hapus_pin.connect_clicked(move |_| tampilkan_dialog_atur_pin(&hal.konteks, true));
        }
        {
            let ctx = konteks.clone();
            btn_ekspor.connect_clicked(move |_| pilih_file_ekspor_musebak(&ctx));
        }
        {
            let ctx = konteks.clone();
            btn_impor_gabung.connect_clicked(move |_| pilih_file_impor_musebak(&ctx, false));
        }
        {
            let ctx = konteks.clone();
            btn_impor_timpa.connect_clicked(move |_| pilih_file_impor_musebak(&ctx, true));
        }

        {
            let hal = halaman.clone();
            btn_cek_upd.connect_clicked(move |btn| {
                btn.set_sensitive(false);
                hal.lbl_pembaruan.set_text("Memeriksa rilis terbaru di GitHub...");
                let (tx, rx) = mpsc::channel();
                std::thread::spawn(move || {
                    let _ = tx.send(jaringan::periksa_pembaruan_github());
                });
                let btn_c = btn.clone();
                let hal_c = hal.clone();
                glib::timeout_add_local(Duration::from_millis(60), move || match rx.try_recv() {
                    Ok(Ok(info)) => {
                        btn_c.set_sensitive(true);
                        if info.ada_pembaruan {
                            hal_c.lbl_pembaruan.set_text(&format!(
                                "Tersedia versi {} ({})!\n{}",
                                info.versi_terbaru, info.nama_rilis, info.catatan_rilis
                            ));
                            hal_c.btn_buka_rilis.set_visible(true);
                        } else {
                            hal_c.lbl_pembaruan.set_text(&format!(
                                "Sudah menggunakan versi terbaru (rilis terbaru: {}).",
                                info.versi_terbaru
                            ));
                            hal_c.btn_buka_rilis.set_visible(!info.url_halaman.is_empty());
                        }
                        *hal_c.info_pembaruan_terakhir.borrow_mut() = Some(info);
                        glib::ControlFlow::Break
                    }
                    Ok(Err(err)) => {
                        btn_c.set_sensitive(true);
                        hal_c.lbl_pembaruan.set_text(&format!("Gagal mengecek rilis: {err}"));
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
        {
            let info_ref = info_pembaruan_terakhir.clone();
            btn_buka_rilis.connect_clicked(move |_| {
                if let Some(ref info) = *info_ref.borrow() {
                    let target = if !info.url_unduhan.is_empty() {
                        &info.url_unduhan
                    } else {
                        &info.url_halaman
                    };
                    if !target.is_empty() {
                        let _ = gio::AppInfo::launch_default_for_uri(
                            target,
                            Option::<&gio::AppLaunchContext>::None,
                        );
                    }
                }
            });
        }

        halaman.segarkan();
        halaman
    }

    pub fn segarkan(self: &Rc<Self>) {
        let peng = self.konteks.brankas.muat_pengaturan();

        bersihkan_kotak(&self.wadah_segmen_tema);
        let opsi_tema = [ModeTema::Sistem, ModeTema::Terang, ModeTema::Gelap];
        let label_tema: Vec<String> = opsi_tema.iter().map(|m| m.label().to_string()).collect();
        let idx_tema = opsi_tema
            .iter()
            .position(|m| *m == peng.mode_tema)
            .unwrap_or(0);
        let ctx_t = self.konteks.clone();
        let seg_tema = buat_kontrol_segmen_manga(
            &self.konteks,
            &label_tema,
            idx_tema,
            Rc::new(move |idx| {
                let mode = opsi_tema.get(idx).copied().unwrap_or(ModeTema::Sistem);
                let mut p = ctx_t.brankas.muat_pengaturan();
                p.mode_tema = mode;
                let _ = ctx_t.brankas.simpan_pengaturan(p);
                terapkan_css_tema(&ctx_t.provider_css, mode);
                ctx_t.tampilkan_toast(&format!("Tema diubah ke {}", mode.label()));
                ctx_t.segarkan_semua();
            }),
        );
        self.wadah_segmen_tema.append(&seg_tema);

        if self.entry_boss.text() != peng.nama_pemberi_misi {
            self.entry_boss.set_text(&peng.nama_pemberi_misi);
        }

        let aktif = peng.pin_aktif();
        self.lbl_status_pin.set_text(if aktif {
            "Status PIN: AKTIF (brankas dikunci saat aplikasi dibuka)"
        } else {
            "Status PIN: Nonaktif"
        });
        self.btn_ubah_pin.set_label(if aktif {
            "UBAH PIN"
        } else {
            "PASANG PIN"
        });
        self.btn_hapus_pin.set_sensitive(aktif);

        self.switch_handoff.set_active(peng.auto_handoff_kuota);
        if self.entry_webdav_url.text().is_empty() && !peng.webdav.url_endpoint.is_empty() {
            self.entry_webdav_url.set_text(&peng.webdav.url_endpoint);
        }
        if self.entry_webdav_file.text().is_empty() && !peng.webdav.nama_file.is_empty() {
            self.entry_webdav_file.set_text(&peng.webdav.nama_file);
        }
        if self.entry_webdav_user.text().is_empty() && !peng.webdav.nama_pengguna.is_empty() {
            self.entry_webdav_user.set_text(&peng.webdav.nama_pengguna);
        }
        if self.entry_webdav_pass.text().is_empty() && !peng.webdav.kata_sandi.is_empty() {
            self.entry_webdav_pass.set_text(&peng.webdav.kata_sandi);
        }
        self.switch_glimmer_aktif.set_active(peng.glimmer_lokal.aktif);
        self.switch_glimmer_kantor.set_active(peng.glimmer_lokal.gunakan_di_kantor);
        if self.entry_glimmer_url.text().is_empty() {
            self.entry_glimmer_url.set_text(&peng.glimmer_lokal.url_base);
        }
        if self.entry_glimmer_model.text().is_empty() {
            self.entry_glimmer_model.set_text(&peng.glimmer_lokal.nama_model);
        }
        if self.entry_glimmer_key.text().is_empty() && !peng.glimmer_lokal.api_key.is_empty() {
            self.entry_glimmer_key.set_text(&peng.glimmer_lokal.api_key);
        }
        self.switch_relay.set_active(peng.relay_mobile.aktif);
        if self.entry_relay_port.text().is_empty() {
            self.entry_relay_port.set_text(&peng.relay_mobile.port.to_string());
        }
        if let Some(srv) = self.konteks.relay_mobile.borrow().as_ref() {
            self.lbl_relay_url.set_text(&format!("Pairing URL (port {}): {}", srv.port(), srv.url_pairing()));
        } else {
            self.lbl_relay_url.set_text("Relay nonaktif.");
        }
    }
}

fn tampilkan_dialog_atur_pin(konteks: &Rc<KonteksApp>, mode_hapus: bool) {
    let peng = konteks.brankas.muat_pengaturan();
    let pin_sudah_aktif = peng.pin_aktif();

    let dlg = gtk::Window::builder()
        .title(if mode_hapus {
            "Nonaktifkan Kunci PIN"
        } else if pin_sudah_aktif {
            "Ubah Kunci PIN"
        } else {
            "Pasang Kunci PIN Brankas"
        })
        .transient_for(&konteks.window)
        .modal(true)
        .default_width(380)
        .build();
    dlg.add_css_class("latar-utama");

    let kotak = gtk::Box::new(gtk::Orientation::Vertical, 10);
    kotak.set_margin_top(16);
    kotak.set_margin_bottom(16);
    kotak.set_margin_start(16);
    kotak.set_margin_end(16);

    let e_lama = gtk::PasswordEntry::builder()
        .placeholder_text("PIN Saat Ini")
        .show_peek_icon(true)
        .build();
    if pin_sudah_aktif {
        kotak.append(&buat_label("PIN Saat Ini", &["teks-sekunder"]));
        kotak.append(&e_lama);
    }

    let e_baru = gtk::PasswordEntry::builder()
        .placeholder_text("PIN Baru (min. 4 karakter)")
        .show_peek_icon(true)
        .build();
    let e_ulang = gtk::PasswordEntry::builder()
        .placeholder_text("Ulangi PIN Baru")
        .show_peek_icon(true)
        .build();
    if !mode_hapus {
        kotak.append(&buat_label("PIN Baru", &["teks-sekunder"]));
        kotak.append(&e_baru);
        kotak.append(&buat_label("Konfirmasi PIN Baru", &["teks-sekunder"]));
        kotak.append(&e_ulang);
    }

    let lbl_err = buat_label("", &["teks-merah"]);
    lbl_err.set_visible(false);
    kotak.append(&lbl_err);

    let baris = gtk::Box::new(gtk::Orientation::Horizontal, 8);
    baris.set_halign(gtk::Align::End);
    let btn_batal = gtk::Button::with_label("Batal");
    btn_batal.add_css_class("btn-sekunder");
    let btn_ok = gtk::Button::with_label("SIMPAN");
    btn_ok.add_css_class("btn-utama");
    baris.append(&btn_batal);
    baris.append(&btn_ok);
    kotak.append(&baris);
    dlg.set_child(Some(&kotak));

    {
        let d = dlg.clone();
        btn_batal.connect_clicked(move |_| d.close());
    }
    {
        let ctx = konteks.clone();
        let d = dlg.clone();
        btn_ok.connect_clicked(move |_| {
            let mut cur = ctx.brankas.muat_pengaturan();
            if cur.pin_aktif() {
                let hash_lama = cur.pin_hash.as_deref().unwrap_or("");
                let salt_lama = cur.pin_salt.as_deref().unwrap_or("");
                if kripto::hitung_hash_pin(e_lama.text().trim(), salt_lama) != hash_lama {
                    lbl_err.set_text("PIN saat ini salah.");
                    lbl_err.set_visible(true);
                    return;
                }
            }

            if mode_hapus {
                cur.pin_hash = None;
                cur.pin_salt = None;
                let _ = ctx.brankas.simpan_pengaturan(cur);
                ctx.tampilkan_toast("Kunci PIN dinonaktifkan");
                ctx.segarkan_semua();
                d.close();
                return;
            }

            let baru = e_baru.text().trim().to_string();
            let ulang = e_ulang.text().trim().to_string();
            if baru.len() < 4 {
                lbl_err.set_text("PIN minimal 4 karakter.");
                lbl_err.set_visible(true);
                return;
            }
            if baru != ulang {
                lbl_err.set_text("Konfirmasi PIN tidak cocok.");
                lbl_err.set_visible(true);
                return;
            }
            let salt = kripto::buat_salt_pin();
            let hash = kripto::hitung_hash_pin(&baru, &salt);
            cur.pin_salt = Some(salt);
            cur.pin_hash = Some(hash);
            let _ = ctx.brankas.simpan_pengaturan(cur);
            ctx.tampilkan_toast("Kunci PIN berhasil diperbarui");
            ctx.segarkan_semua();
            d.close();
        });
    }
    dlg.present();
}

fn pilih_file_ekspor_musebak(konteks: &Rc<KonteksApp>) {
    let dlg = gtk::FileDialog::builder()
        .title("Ekspor Cadangan Terenkripsi (.musebak)")
        .initial_name("skymuse-backup.musebak")
        .build();
    let ctx = konteks.clone();
    dlg.save(
        Some(&konteks.window),
        Option::<&gio::Cancellable>::None,
        move |res| {
            if let Ok(file) = res {
                if let Some(path) = file.path() {
                    tampilkan_dialog_sandi_musebak(&ctx, path, false, false);
                }
            }
        },
    );
}

fn pilih_file_impor_musebak(konteks: &Rc<KonteksApp>, timpa_semua: bool) {
    let dlg = gtk::FileDialog::builder()
        .title("Pilih File Cadangan .musebak")
        .build();
    let ctx = konteks.clone();
    dlg.open(
        Some(&konteks.window),
        Option::<&gio::Cancellable>::None,
        move |res| {
            if let Ok(file) = res {
                if let Some(path) = file.path() {
                    tampilkan_dialog_sandi_musebak(&ctx, path, true, timpa_semua);
                }
            }
        },
    );
}

fn tampilkan_dialog_sandi_musebak(
    konteks: &Rc<KonteksApp>,
    path: PathBuf,
    adalah_impor: bool,
    timpa_semua: bool,
) {
    let dlg = gtk::Window::builder()
        .title(if adalah_impor {
            "Masukkan Kata Sandi Cadangan"
        } else {
            "Lindungi Cadangan dengan Kata Sandi"
        })
        .transient_for(&konteks.window)
        .modal(true)
        .default_width(400)
        .build();
    dlg.add_css_class("latar-utama");

    let kotak = gtk::Box::new(gtk::Orientation::Vertical, 10);
    kotak.set_margin_top(16);
    kotak.set_margin_bottom(16);
    kotak.set_margin_start(16);
    kotak.set_margin_end(16);

    kotak.append(&buat_label(
        &format!("File: {}", path.display()),
        &["teks-sekunder"],
    ));
    let e_sandi = gtk::PasswordEntry::builder()
        .placeholder_text("Kata sandi enkripsi AES-256-GCM")
        .show_peek_icon(true)
        .build();
    kotak.append(&e_sandi);

    let lbl_err = buat_label("", &["teks-merah"]);
    lbl_err.set_visible(false);
    kotak.append(&lbl_err);

    let baris = gtk::Box::new(gtk::Orientation::Horizontal, 8);
    baris.set_halign(gtk::Align::End);
    let btn_batal = gtk::Button::with_label("Batal");
    btn_batal.add_css_class("btn-sekunder");
    let btn_ok = gtk::Button::with_label(if adalah_impor { "IMPOR" } else { "EKSPOR" });
    btn_ok.add_css_class("btn-utama");
    baris.append(&btn_batal);
    baris.append(&btn_ok);
    kotak.append(&baris);
    dlg.set_child(Some(&kotak));

    {
        let d = dlg.clone();
        btn_batal.connect_clicked(move |_| d.close());
    }
    {
        let ctx = konteks.clone();
        let d = dlg.clone();
        btn_ok.connect_clicked(move |_| {
            let sandi = e_sandi.text().to_string();
            if sandi.is_empty() {
                lbl_err.set_text("Kata sandi wajib diisi.");
                lbl_err.set_visible(true);
                return;
            }
            if adalah_impor {
                match ctx.brankas.impor_cadangan_terenkripsi(&path, &sandi, timpa_semua) {
                    Ok(jumlah) => {
                        ctx.tampilkan_toast(&format!("{jumlah} akun berhasil diimpor dari .musebak"));
                        ctx.segarkan_semua();
                        d.close();
                    }
                    Err(err) => {
                        lbl_err.set_text(&err);
                        lbl_err.set_visible(true);
                    }
                }
            } else {
                match ctx.brankas.ekspor_cadangan_terenkripsi(&path, &sandi) {
                    Ok(jumlah) => {
                        ctx.tampilkan_toast(&format!("{jumlah} akun diekspor ke .musebak"));
                        d.close();
                    }
                    Err(err) => {
                        lbl_err.set_text(&err);
                        lbl_err.set_visible(true);
                    }
                }
            }
        });
    }
    dlg.present();
}
