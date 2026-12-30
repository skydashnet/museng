use std::rc::Rc;

use gtk::prelude::*;

use crate::data::telemetri;
use crate::ui::komponen::{
    bersihkan_kotak, buat_label, buat_lencana_miring, buat_tombol_segidelapan,
    buat_widget_avatar_berstatus, bungkus_panel_koma, format_durasi_singkat,
    waktu_relatif_terakhir, GayaLencana, GayaOctagon, KonteksApp, OpsiPanelKoma,
};

pub struct HalamanSesiRam {
    pub widget: gtk::Box,
    konteks: Rc<KonteksApp>,
    lbl_tab_ram: gtk::Label,
    lbl_ringkasan: gtk::Label,
    kotak_aktif: gtk::Box,
    kotak_profil: gtk::Box,
}

impl HalamanSesiRam {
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

        // Header persis LayarSesiRam.kt
        let header = gtk::Box::new(gtk::Orientation::Horizontal, 12);
        let kol_h = gtk::Box::new(gtk::Orientation::Vertical, 4);
        kol_h.set_hexpand(true);
        let badge = buat_lencana_miring(konteks, "メモリ SESI & RAM", GayaLencana::Merah);
        badge.set_halign(gtk::Align::Start);
        kol_h.append(&badge);
        kol_h.append(&buat_label("Sesi & RAM", &["judul-halaman"]));

        let tombol_kanan = gtk::Box::new(gtk::Orientation::Horizontal, 10);
        tombol_kanan.set_valign(gtk::Align::Center);
        let btn_segarkan = buat_tombol_segidelapan(
            konteks,
            "↻",
            GayaOctagon::Standar,
            44,
            true,
            "Segarkan daftar sesi",
        );
        let btn_tambah = buat_tombol_segidelapan(
            konteks,
            "+",
            GayaOctagon::AksenBiru,
            44,
            true,
            "Tambah akun baru",
        );
        tombol_kanan.append(&btn_segarkan);
        tombol_kanan.append(&btn_tambah);

        header.append(&kol_h);
        header.append(&tombol_kanan);
        pembungkus.append(&header);

        // Kartu Ringkasan `X Tab di RAM` + tombol Bebaskan
        let isi_ringkas = gtk::Box::new(gtk::Orientation::Horizontal, 12);
        isi_ringkas.set_margin_top(16);
        isi_ringkas.set_margin_bottom(16);
        isi_ringkas.set_margin_start(18);
        isi_ringkas.set_margin_end(18);

        let kol_r = gtk::Box::new(gtk::Orientation::Vertical, 4);
        kol_r.set_hexpand(true);
        let lbl_tab_ram = buat_label("0 Tab di RAM", &["subjudul-bagian"]);
        let lbl_ringkasan = buat_label("-", &["teks-sekunder"]);
        kol_r.append(&lbl_tab_ram);
        kol_r.append(&lbl_ringkasan);

        let btn_bebaskan = gtk::Button::with_label("Bebaskan");
        btn_bebaskan.add_css_class("btn-bahaya");
        btn_bebaskan.set_valign(gtk::Align::Center);
        isi_ringkas.append(&kol_r);
        isi_ringkas.append(&btn_bebaskan);
        pembungkus.append(&bungkus_panel_koma(konteks, &isi_ringkas, OpsiPanelKoma::default()));

        // Kartu Tab Aktif
        let isi_aktif = gtk::Box::new(gtk::Orientation::Vertical, 10);
        isi_aktif.set_margin_top(16);
        isi_aktif.set_margin_bottom(16);
        isi_aktif.set_margin_start(18);
        isi_aktif.set_margin_end(18);
        isi_aktif.append(&buat_label("Tab Aktif", &["subjudul-bagian"]));
        let kotak_aktif = gtk::Box::new(gtk::Orientation::Vertical, 8);
        isi_aktif.append(&kotak_aktif);
        pembungkus.append(&bungkus_panel_koma(konteks, &isi_aktif, OpsiPanelKoma::default()));

        // Kartu Cookie Tersimpan
        let isi_profil = gtk::Box::new(gtk::Orientation::Vertical, 10);
        isi_profil.set_margin_top(16);
        isi_profil.set_margin_bottom(16);
        isi_profil.set_margin_start(18);
        isi_profil.set_margin_end(18);
        isi_profil.append(&buat_label("Cookie Tersimpan", &["subjudul-bagian"]));
        let kotak_profil = gtk::Box::new(gtk::Orientation::Vertical, 8);
        isi_profil.append(&kotak_profil);
        pembungkus.append(&bungkus_panel_koma(konteks, &isi_profil, OpsiPanelKoma::default()));

        scroll.set_child(Some(&pembungkus));
        widget.append(&scroll);

        let halaman = Rc::new(Self {
            widget,
            konteks: konteks.clone(),
            lbl_tab_ram,
            lbl_ringkasan,
            kotak_aktif,
            kotak_profil,
        });

        {
            let ctx = konteks.clone();
            btn_bebaskan.connect_clicked(move |_| {
                let jumlah = ctx.pengelola_sesi.tidurkan_semua();
                ctx.tampilkan_toast(&format!("{jumlah} sesi WebKit ditutup dan RAM dibebaskan"));
                ctx.segarkan_semua();
            });
        }
        {
            let ctx = konteks.clone();
            btn_segarkan.connect_clicked(move |_| ctx.segarkan_semua());
        }
        {
            let ctx = konteks.clone();
            btn_tambah.connect_clicked(move |_| ctx.buka_dialog_akun(None));
        }

        halaman.segarkan();
        halaman
    }

    pub fn segarkan(self: &Rc<Self>) {
        let semua_akun = self.konteks.brankas.muat_semua_akun();
        let peta_res = self.konteks.brankas.muat_semua_resource();
        let sesi_map = self.konteks.pengelola_sesi.status_semua_sesi();
        let sys = telemetri::ukur_telemetri_sistem();
        let total_rss_raw: f32 = sesi_map.values().map(|s| s.ram_rss_mb.max(0.0)).sum();
        let total_rss = if total_rss_raw < 0.05 { 0.0 } else { total_rss_raw };

        self.lbl_tab_ram
            .set_text(&format!("{} Tab di RAM", sesi_map.len()));
        self.lbl_ringkasan.set_text(&format!(
            "WebKit {:.1} MB • Proses {:.1} MB • RAM {:.1}/{:.1} GB ({}%)",
            total_rss,
            sys.rss_aplikasi_mb,
            sys.ram_terpakai_gb,
            sys.ram_total_gb,
            sys.ram_sistem_persen
        ));

        bersihkan_kotak(&self.kotak_aktif);
        let akun_aktif: Vec<_> = semua_akun
            .iter()
            .filter(|a| sesi_map.contains_key(&a.id))
            .collect();
        if akun_aktif.is_empty() {
            self.kotak_aktif.append(&buat_label(
                "Tidak ada proses WebKit aktif saat ini.",
                &["teks-sekunder"],
            ));
        } else {
            for akun in akun_aktif {
                let st = &sesi_map[&akun.id];
                let row = gtk::Box::new(gtk::Orientation::Horizontal, 10);
                row.add_css_class("kartu-sekunder");
                row.append(&buat_widget_avatar_berstatus(
                    akun,
                    peta_res.get(&akun.id),
                    38,
                    true,
                    false,
                ));

                let info = gtk::Box::new(gtk::Orientation::Vertical, 2);
                info.set_hexpand(true);
                info.append(&buat_label(&akun.alias, &["subjudul-bagian"]));
                info.append(&buat_label(
                    &format!(
                        "Durasi: {} • RSS {:.1} MB • {}",
                        format_durasi_singkat(st.dibuka_pada_millis),
                        st.ram_rss_mb,
                        if st.jendela_terbuka {
                            "Terbuka"
                        } else {
                            "Hangat di RAM"
                        }
                    ),
                    &["teks-sekunder"],
                ));

                let btn_buka = gtk::Button::with_label("Buka");
                btn_buka.add_css_class("btn-utama");
                btn_buka.set_valign(gtk::Align::Center);
                {
                    let ctx = self.konteks.clone();
                    let id = akun.id.clone();
                    btn_buka.connect_clicked(move |_| {
                        let _ = ctx.pengelola_sesi.buka_jendela_akun(&id);
                        ctx.segarkan_semua();
                    });
                }

                let btn_tutup = gtk::Button::with_label("Tutup");
                btn_tutup.add_css_class("btn-bahaya");
                btn_tutup.set_valign(gtk::Align::Center);
                {
                    let ctx = self.konteks.clone();
                    let id = akun.id.clone();
                    btn_tutup.connect_clicked(move |_| {
                        ctx.pengelola_sesi.tidurkan_sesi(&id);
                        ctx.tampilkan_toast("Sesi ditidurkan");
                        ctx.segarkan_semua();
                    });
                }

                row.append(&info);
                row.append(&btn_buka);
                row.append(&btn_tutup);
                self.kotak_aktif.append(&row);
            }
        }

        bersihkan_kotak(&self.kotak_profil);
        if semua_akun.is_empty() {
            self.kotak_profil.append(&buat_label(
                "Belum ada profil akun tersimpan.",
                &["teks-sekunder"],
            ));
        } else {
            for akun in &semua_akun {
                let row = gtk::Box::new(gtk::Orientation::Horizontal, 10);
                row.add_css_class("kartu-sekunder");
                row.append(&buat_widget_avatar_berstatus(
                    akun,
                    peta_res.get(&akun.id),
                    38,
                    sesi_map.contains_key(&akun.id),
                    false,
                ));

                let info = gtk::Box::new(gtk::Orientation::Vertical, 2);
                info.set_hexpand(true);
                info.append(&buat_label(&akun.alias, &["subjudul-bagian"]));
                info.append(&buat_label(
                    &format!(
                        "{}x dibuka • Dibuka {}",
                        akun.jumlah_dibuka,
                        waktu_relatif_terakhir(akun.terakhir_dibuka_millis)
                    ),
                    &["teks-sekunder"],
                ));

                let btn_reset = gtk::Button::with_label("Reset");
                btn_reset.add_css_class("btn-sekunder");
                btn_reset.set_valign(gtk::Align::Center);
                {
                    let ctx = self.konteks.clone();
                    let id = akun.id.clone();
                    let alias = akun.alias.clone();
                    btn_reset.connect_clicked(move |_| {
                        match ctx.pengelola_sesi.reset_cookie_akun(&id) {
                            Ok(()) => ctx.tampilkan_toast(&format!("Cookie '{alias}' direset")),
                            Err(err) => ctx.tampilkan_toast(&format!("Gagal reset: {err}")),
                        }
                        ctx.segarkan_semua();
                    });
                }

                row.append(&info);
                row.append(&btn_reset);
                self.kotak_profil.append(&row);
            }
        }
    }
}
