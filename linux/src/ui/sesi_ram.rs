use std::rc::Rc;

use gtk::prelude::*;

use crate::data::telemetri;
use crate::ui::komponen::{
    bersihkan_kotak, buat_label, buat_widget_avatar, format_durasi_singkat, waktu_relatif_terakhir,
    KonteksApp,
};

pub struct HalamanSesiRam {
    pub widget: gtk::Box,
    konteks: Rc<KonteksApp>,
    lbl_ringkasan: gtk::Label,
    kotak_aktif: gtk::Box,
    kotak_profil: gtk::Box,
}

impl HalamanSesiRam {
    pub fn baru(konteks: &Rc<KonteksApp>) -> Rc<Self> {
        let widget = gtk::Box::new(gtk::Orientation::Vertical, 14);
        widget.set_margin_top(18);
        widget.set_margin_bottom(18);
        widget.set_margin_start(18);
        widget.set_margin_end(18);

        let header = gtk::Box::new(gtk::Orientation::Horizontal, 10);
        let kol_h = gtk::Box::new(gtk::Orientation::Vertical, 4);
        kol_h.set_hexpand(true);
        let tag = buat_label("MANAJER PROSES // SESI & RAM", &["manga-tag-merah"]);
        tag.set_halign(gtk::Align::Start);
        kol_h.append(&tag);
        kol_h.append(&buat_label("Sesi Aktif & Memori", &["judul-halaman"]));

        let btn_bebaskan = gtk::Button::with_label("Tidurkan Semua Sesi");
        btn_bebaskan.add_css_class("btn-utama");
        btn_bebaskan.set_valign(gtk::Align::Center);
        let btn_segarkan = gtk::Button::with_label("Segarkan");
        btn_segarkan.add_css_class("btn-sekunder");
        btn_segarkan.set_valign(gtk::Align::Center);

        header.append(&kol_h);
        header.append(&btn_bebaskan);
        header.append(&btn_segarkan);
        widget.append(&header);

        let scroll = gtk::ScrolledWindow::builder()
            .hscrollbar_policy(gtk::PolicyType::Never)
            .vexpand(true)
            .build();
        let isi = gtk::Box::new(gtk::Orientation::Vertical, 14);
        isi.set_margin_bottom(24);

        let kartu_ringkas = gtk::Box::new(gtk::Orientation::Vertical, 4);
        kartu_ringkas.add_css_class("kartu-manga");
        kartu_ringkas.append(&buat_label("RINGKASAN PROSES WEBKIT LINUX", &["subjudul-bagian"]));
        let lbl_ringkasan = buat_label("-", &["teks-sekunder"]);
        kartu_ringkas.append(&lbl_ringkasan);
        isi.append(&kartu_ringkas);

        let kartu_aktif = gtk::Box::new(gtk::Orientation::Vertical, 8);
        kartu_aktif.add_css_class("kartu-manga");
        kartu_aktif.append(&buat_label("TAB & PROSES BERJALAN DI RAM", &["subjudul-bagian"]));
        let kotak_aktif = gtk::Box::new(gtk::Orientation::Vertical, 8);
        kartu_aktif.append(&kotak_aktif);
        isi.append(&kartu_aktif);

        let kartu_profil = gtk::Box::new(gtk::Orientation::Vertical, 8);
        kartu_profil.add_css_class("kartu-manga");
        kartu_profil.append(&buat_label("PENYIMPANAN COOKIE PROFIL TERISOLASI", &["subjudul-bagian"]));
        let kotak_profil = gtk::Box::new(gtk::Orientation::Vertical, 8);
        kartu_profil.append(&kotak_profil);
        isi.append(&kartu_profil);

        scroll.set_child(Some(&isi));
        widget.append(&scroll);

        let halaman = Rc::new(Self {
            widget,
            konteks: konteks.clone(),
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

        halaman.segarkan();
        halaman
    }

    pub fn segarkan(self: &Rc<Self>) {
        let semua_akun = self.konteks.brankas.muat_semua_akun();
        let peta_res = self.konteks.brankas.muat_semua_resource();
        let sesi_map = self.konteks.pengelola_sesi.status_semua_sesi();
        let sys = telemetri::ukur_telemetri_sistem();
        let total_rss: f32 = sesi_map.values().map(|s| s.ram_rss_mb).sum();

        self.lbl_ringkasan.set_text(&format!(
            "{} sesi WebKit aktif | WebKit RSS: {:.1} MB | Proses Utama: {:.1} MB | RAM Sistem: {:.1}/{:.1} GB ({}%)",
            sesi_map.len(),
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
                "Tidak ada proses WebKit aktif saat ini (0 MB beban sesi).",
                &["teks-sekunder"],
            ));
        } else {
            for akun in akun_aktif {
                let st = &sesi_map[&akun.id];
                let row = gtk::Box::new(gtk::Orientation::Horizontal, 10);
                row.add_css_class("kartu-sekunder");
                row.append(&buat_widget_avatar(akun, peta_res.get(&akun.id), 36));

                let info = gtk::Box::new(gtk::Orientation::Vertical, 2);
                info.set_hexpand(true);
                info.append(&buat_label(&akun.alias, &["subjudul-bagian"]));
                let teks_stat = format!(
                    "Durasi: {} | RSS: {:.1} MB | Status: {} | URL: {}",
                    format_durasi_singkat(st.dibuka_pada_millis),
                    st.ram_rss_mb,
                    if st.jendela_terbuka {
                        "Jendela Terbuka"
                    } else {
                        "Hangat di Latar"
                    },
                    if st.url_terkini.is_empty() {
                        &akun.url_awal
                    } else {
                        &st.url_terkini
                    }
                );
                info.append(&buat_label(&teks_stat, &["teks-sekunder"]));

                let btn_buka = gtk::Button::with_label("Fokus");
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

                let btn_tutup = gtk::Button::with_label("Tidurkan");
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
                row.append(&buat_widget_avatar(akun, peta_res.get(&akun.id), 36));

                let info = gtk::Box::new(gtk::Orientation::Vertical, 2);
                info.set_hexpand(true);
                info.append(&buat_label(&akun.alias, &["subjudul-bagian"]));
                info.append(&buat_label(
                    &format!(
                        "{}x dibuka - Terakhir {}",
                        akun.jumlah_dibuka,
                        waktu_relatif_terakhir(akun.terakhir_dibuka_millis)
                    ),
                    &["teks-sekunder"],
                ));

                let btn_reset = gtk::Button::with_label("Reset Cookie");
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
