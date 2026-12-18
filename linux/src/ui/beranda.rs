use std::cell::RefCell;
use std::collections::HashMap;
use std::rc::Rc;
use std::sync::mpsc;
use std::time::Duration;

use gtk::glib;
use gtk::prelude::*;

use crate::data::jaringan;
use crate::inti::format_kuota::ringkasan_token_ekstra;
use crate::inti::model::{AkunMuse, InfoResourceMuse, JenisProxy, StatusSesiAktif};
use crate::ui::komponen::{
    bersihkan_kotak, buat_label, buat_widget_avatar, label_ringkas_proxy, waktu_relatif_terakhir,
    KonteksApp,
};

#[derive(Clone, Copy, PartialEq, Eq)]
enum FilterAkun {
    Semua,
    Aktif,
    Baru,
}

pub struct HalamanBeranda {
    pub widget: gtk::Box,
    konteks: Rc<KonteksApp>,
    filter_sekarang: Rc<RefCell<FilterAkun>>,
    indeks_fokus: Rc<RefCell<usize>>,
    kueri_cari: Rc<RefCell<String>>,
    label_ping: gtk::Label,
    kotak_filter: gtk::Box,
    kotak_fokus: gtk::Box,
    grid_kartu: gtk::Grid,
}

impl HalamanBeranda {
    pub fn baru(konteks: &Rc<KonteksApp>) -> Rc<Self> {
        let widget = gtk::Box::new(gtk::Orientation::Vertical, 14);
        widget.set_margin_top(18);
        widget.set_margin_bottom(18);
        widget.set_margin_start(18);
        widget.set_margin_end(18);

        // Header Atas
        let header = gtk::Box::new(gtk::Orientation::Horizontal, 12);
        let kol_judul = gtk::Box::new(gtk::Orientation::Vertical, 4);
        kol_judul.set_hexpand(true);
        let tag_header = buat_label("PANEL KONTROL // BERANDA", &["manga-tag-merah"]);
        tag_header.set_halign(gtk::Align::Start);
        let judul = buat_label("SkyMuse Management", &["judul-halaman"]);
        let subjudul = buat_label(
            "Brankas Multi-Akun Native Linux dengan Sesi WebKit Terisolasi",
            &["teks-sekunder"],
        );
        kol_judul.append(&tag_header);
        kol_judul.append(&judul);
        kol_judul.append(&subjudul);

        let label_ping = gtk::Label::new(Some("Ping muse.ai: ..."));
        label_ping.add_css_class("pill-online");
        label_ping.set_valign(gtk::Align::Center);

        let btn_segarkan_ping = gtk::Button::with_label("Uji Ping");
        btn_segarkan_ping.add_css_class("btn-sekunder");
        btn_segarkan_ping.set_valign(gtk::Align::Center);

        let btn_tambah = gtk::Button::with_label("+ Tambah Akun");
        btn_tambah.add_css_class("btn-utama");
        btn_tambah.set_valign(gtk::Align::Center);

        header.append(&kol_judul);
        header.append(&label_ping);
        header.append(&btn_segarkan_ping);
        header.append(&btn_tambah);
        widget.append(&header);

        // Baris Filter & Pencarian
        let baris_kontrol = gtk::Box::new(gtk::Orientation::Horizontal, 10);
        let kotak_filter = gtk::Box::new(gtk::Orientation::Horizontal, 8);
        kotak_filter.set_hexpand(true);
        let entry_cari = gtk::SearchEntry::builder()
            .placeholder_text("Cari alias / email / peran...")
            .width_chars(24)
            .build();
        baris_kontrol.append(&kotak_filter);
        baris_kontrol.append(&entry_cari);
        widget.append(&baris_kontrol);

        // Gulir isi utama
        let scroll = gtk::ScrolledWindow::builder()
            .hscrollbar_policy(gtk::PolicyType::Never)
            .vexpand(true)
            .build();
        let isi = gtk::Box::new(gtk::Orientation::Vertical, 16);
        isi.set_margin_bottom(24);

        let kotak_fokus = gtk::Box::new(gtk::Orientation::Vertical, 0);
        isi.append(&kotak_fokus);

        let label_bagian_grid = buat_label("DAFTAR KARTU AKUN (2 KOLOM)", &["subjudul-bagian"]);
        isi.append(&label_bagian_grid);

        let grid_kartu = gtk::Grid::builder()
            .column_spacing(14)
            .row_spacing(14)
            .column_homogeneous(true)
            .build();
        isi.append(&grid_kartu);

        scroll.set_child(Some(&isi));
        widget.append(&scroll);

        let halaman = Rc::new(Self {
            widget,
            konteks: konteks.clone(),
            filter_sekarang: Rc::new(RefCell::new(FilterAkun::Semua)),
            indeks_fokus: Rc::new(RefCell::new(0)),
            kueri_cari: Rc::new(RefCell::new(String::new())),
            label_ping,
            kotak_filter,
            kotak_fokus,
            grid_kartu,
        });

        {
            let ctx = konteks.clone();
            btn_tambah.connect_clicked(move |_| ctx.buka_dialog_akun(None));
        }

        {
            let hal = halaman.clone();
            btn_segarkan_ping.connect_clicked(move |_| hal.perbarui_ping());
        }

        {
            let hal = halaman.clone();
            entry_cari.connect_search_changed(move |ent| {
                *hal.kueri_cari.borrow_mut() = ent.text().to_string();
                hal.segarkan();
            });
        }

        halaman.perbarui_ping();
        halaman.segarkan();
        halaman
    }

    pub fn perbarui_ping(&self) {
        self.label_ping.set_text("Ping muse.ai: ...");
        let (tx, rx) = mpsc::channel();
        std::thread::spawn(move || {
            let ms = jaringan::ukur_ping_muse_ms();
            let _ = tx.send(ms);
        });
        let lbl = self.label_ping.clone();
        glib::timeout_add_local(Duration::from_millis(60), move || match rx.try_recv() {
            Ok(Some(ms)) => {
                lbl.remove_css_class("teks-merah");
                lbl.add_css_class("teks-hijau");
                lbl.set_text(&format!("Online - {ms} ms"));
                glib::ControlFlow::Break
            }
            Ok(None) => {
                lbl.remove_css_class("teks-hijau");
                lbl.add_css_class("teks-merah");
                lbl.set_text("Offline - Timeout");
                glib::ControlFlow::Break
            }
            Err(mpsc::TryRecvError::Empty) => glib::ControlFlow::Continue,
            Err(mpsc::TryRecvError::Disconnected) => glib::ControlFlow::Break,
        });
    }

    pub fn segarkan(self: &Rc<Self>) {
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

        self.bangun_filter_bar(total_semua, total_aktif, total_baru);

        let filter = *self.filter_sekarang.borrow();
        let kueri = self.kueri_cari.borrow().trim().to_lowercase();

        let terfilter: Vec<AkunMuse> = semua_akun
            .iter()
            .filter(|a| match filter {
                FilterAkun::Semua => true,
                FilterAkun::Aktif => sesi_aktif.contains_key(&a.id),
                FilterAkun::Baru => a.terakhir_dibuka_millis == 0,
            })
            .filter(|a| {
                if kueri.is_empty() {
                    true
                } else {
                    a.alias.to_lowercase().contains(&kueri)
                        || a.email.to_lowercase().contains(&kueri)
                        || a.peran_kantor.label().to_lowercase().contains(&kueri)
                }
            })
            .cloned()
            .collect();

        self.bangun_focus_deck(&terfilter, &semua_res, &sesi_aktif);
        self.bangun_grid_kartu(&semua_akun, &terfilter, &semua_res, &sesi_aktif);
    }

    fn bangun_filter_bar(self: &Rc<Self>, total: usize, aktif: usize, baru: usize) {
        bersihkan_kotak(&self.kotak_filter);
        let pilihan = [
            (FilterAkun::Semua, format!("Semua ({total})")),
            (FilterAkun::Aktif, format!("Aktif ({aktif})")),
            (FilterAkun::Baru, format!("Baru ({baru})")),
        ];
        let sedang = *self.filter_sekarang.borrow();
        for (mode, teks) in pilihan {
            let btn = gtk::Button::with_label(&teks);
            btn.add_css_class(if mode == sedang {
                "btn-tinta"
            } else {
                "btn-sekunder"
            });
            let hal = self.clone();
            btn.connect_clicked(move |_| {
                *hal.filter_sekarang.borrow_mut() = mode;
                *hal.indeks_fokus.borrow_mut() = 0;
                hal.segarkan();
            });
            self.kotak_filter.append(&btn);
        }
    }

    fn bangun_focus_deck(
        self: &Rc<Self>,
        daftar: &[AkunMuse],
        peta_res: &HashMap<String, InfoResourceMuse>,
        peta_sesi: &HashMap<String, StatusSesiAktif>,
    ) {
        bersihkan_kotak(&self.kotak_fokus);
        if daftar.is_empty() {
            let kosong = gtk::Box::new(gtk::Orientation::Vertical, 10);
            kosong.add_css_class("kartu-manga");
            kosong.append(&buat_label("Belum ada akun di brankas", &["subjudul-bagian"]));
            kosong.append(&buat_label(
                "Tambahkan akun Muse pertama atau impor file .musebak di tab Pengaturan untuk mulai.",
                &["teks-sekunder"],
            ));
            let btn = gtk::Button::with_label("+ Tambah Akun Sekarang");
            btn.add_css_class("btn-utama");
            btn.set_halign(gtk::Align::Start);
            let ctx = self.konteks.clone();
            btn.connect_clicked(move |_| ctx.buka_dialog_akun(None));
            kosong.append(&btn);
            self.kotak_fokus.append(&kosong);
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

        let kartu = gtk::Box::new(gtk::Orientation::Vertical, 12);
        kartu.add_css_class("kartu-fokus");

        // Baris atas Focus Card: Avatar + Info + SFX Kanji
        let baris_atas = gtk::Box::new(gtk::Orientation::Horizontal, 14);
        let avatar = buat_widget_avatar(akun, res, 58);

        let kol_info = gtk::Box::new(gtk::Orientation::Vertical, 3);
        kol_info.set_hexpand(true);

        let baris_chip = gtk::Box::new(gtk::Orientation::Horizontal, 6);
        let chip_fokus = gtk::Label::new(Some(&format!(
            "FOKUS {}/{} - {}",
            idx + 1,
            daftar.len(),
            akun.peran_kantor.label_kanji()
        )));
        chip_fokus.add_css_class("manga-tag-merah");
        baris_chip.append(&chip_fokus);
        if let Some(s) = sesi {
            let chip_sesi = gtk::Label::new(Some(if s.jendela_terbuka {
                "TERBUKA"
            } else {
                "HANGAT DI RAM"
            }));
            chip_sesi.add_css_class("manga-tag-gelap");
            baris_chip.append(&chip_sesi);
        }
        kol_info.append(&baris_chip);

        let lbl_nama = gtk::Label::new(Some(&akun.alias));
        lbl_nama.set_halign(gtk::Align::Start);
        let prov_putih = gtk::CssProvider::new();
        prov_putih.load_from_string("label { color: #FFFFFF; font-size: 20px; font-weight: 900; }");
        #[allow(deprecated)]
        lbl_nama
            .style_context()
            .add_provider(&prov_putih, gtk::STYLE_PROVIDER_PRIORITY_USER);
        kol_info.append(&lbl_nama);

        let detail_sub = format!(
            "{} | {} | {}",
            if akun.email.is_empty() {
                "Email belum diisi"
            } else {
                &akun.email
            },
            label_ringkas_proxy(&akun.proxy),
            akun.peran_kantor.label()
        );
        let lbl_sub = gtk::Label::new(Some(&detail_sub));
        lbl_sub.set_halign(gtk::Align::Start);
        let prov_sub = gtk::CssProvider::new();
        prov_sub.load_from_string("label { color: rgba(255,255,255,0.78); font-size: 12px; }");
        #[allow(deprecated)]
        lbl_sub
            .style_context()
            .add_provider(&prov_sub, gtk::STYLE_PROVIDER_PRIORITY_USER);
        kol_info.append(&lbl_sub);

        let lbl_sfx = gtk::Label::new(Some("ドン!!"));
        lbl_sfx.add_css_class("sfx-kanji");
        lbl_sfx.set_valign(gtk::Align::Start);

        baris_atas.append(&avatar);
        baris_atas.append(&kol_info);
        baris_atas.append(&lbl_sfx);
        kartu.append(&baris_atas);

        // Progress Kuota Mingguan & Ekstra
        let ringkasan_ekstra = res.and_then(|r| {
            ringkasan_token_ekstra(
                &r.total_token_ekstra,
                &r.sisa_token_ekstra,
                &r.info_ekstra,
                r.persen_kuota_ekstra,
            )
        });
        let teks_kuota = match res {
            Some(r) => {
                let info_vm = if !r.tipe_vm.is_empty() {
                    format!("VM {} ({})", r.tipe_vm, r.status_vm)
                } else {
                    "VM belum tersinkron".to_string()
                };
                let info_eks = match &ringkasan_ekstra {
                    Some(k) => format!(
                        "Ekstra: sisa {} / {} ({}% tersisa)",
                        k.sisa_teks, k.total_teks, k.persen_sisa
                    ),
                    None => "Ekstra: -".to_string(),
                };
                format!(
                    "{info_vm} | Sisa mingguan {}% {} | {info_eks}",
                    r.persen_kuota_mingguan, r.info_reset
                )
            }
            None => "Belum ada data kuota. Buka sesi atau klik Sinkron di tab Monitor.".to_string(),
        };
        let lbl_kuota = gtk::Label::new(Some(&teks_kuota));
        lbl_kuota.set_halign(gtk::Align::Start);
        lbl_kuota.set_wrap(true);
        #[allow(deprecated)]
        lbl_kuota
            .style_context()
            .add_provider(&prov_sub, gtk::STYLE_PROVIDER_PRIORITY_USER);
        kartu.append(&lbl_kuota);

        if let Some(r) = res {
            let pb = gtk::ProgressBar::new();
            pb.set_fraction((r.persen_kuota_mingguan.clamp(0, 100) as f64) / 100.0);
            pb.add_css_class("bar-hijau");
            kartu.append(&pb);
        }

        // Kontrol Navigasi & Buka
        let baris_bawah = gtk::Box::new(gtk::Orientation::Horizontal, 8);
        let btn_prev = gtk::Button::with_label("< Sebelumnya");
        btn_prev.add_css_class("btn-sekunder");
        let btn_next = gtk::Button::with_label("Berikutnya >");
        btn_next.add_css_class("btn-sekunder");
        let spacer = gtk::Box::new(gtk::Orientation::Horizontal, 0);
        spacer.set_hexpand(true);
        let btn_edit = gtk::Button::with_label("Edit Profil");
        btn_edit.add_css_class("btn-sekunder");
        let btn_buka = gtk::Button::with_label("Buka Muse");
        btn_buka.add_css_class("btn-utama");

        baris_bawah.append(&btn_prev);
        baris_bawah.append(&btn_next);
        baris_bawah.append(&spacer);
        baris_bawah.append(&btn_edit);
        baris_bawah.append(&btn_buka);
        kartu.append(&baris_bawah);

        {
            let hal = self.clone();
            let total = daftar.len();
            btn_prev.connect_clicked(move |_| {
                if total > 0 {
                    let mut idx_ref = hal.indeks_fokus.borrow_mut();
                    *idx_ref = if *idx_ref == 0 { total - 1 } else { *idx_ref - 1 };
                }
                hal.segarkan();
            });
        }
        {
            let hal = self.clone();
            let total = daftar.len();
            btn_next.connect_clicked(move |_| {
                if total > 0 {
                    let mut idx_ref = hal.indeks_fokus.borrow_mut();
                    *idx_ref = (*idx_ref + 1) % total;
                }
                hal.segarkan();
            });
        }
        {
            let ctx = self.konteks.clone();
            let akun_klon = akun.clone();
            btn_edit.connect_clicked(move |_| ctx.buka_dialog_akun(Some(akun_klon.clone())));
        }
        {
            let ctx = self.konteks.clone();
            let id_akun = akun.id.clone();
            btn_buka.connect_clicked(move |_| {
                if let Err(err) = ctx.pengelola_sesi.buka_jendela_akun(&id_akun) {
                    ctx.tampilkan_toast(&format!("Gagal membuka sesi: {err}"));
                }
                ctx.segarkan_semua();
            });
        }

        self.kotak_fokus.append(&kartu);
    }

    fn bangun_grid_kartu(
        self: &Rc<Self>,
        semua_akun: &[AkunMuse],
        daftar: &[AkunMuse],
        peta_res: &HashMap<String, InfoResourceMuse>,
        peta_sesi: &HashMap<String, StatusSesiAktif>,
    ) {
        while let Some(anak) = self.grid_kartu.first_child() {
            self.grid_kartu.remove(&anak);
        }

        if daftar.is_empty() {
            return;
        }

        for (i, akun) in daftar.iter().enumerate() {
            let res = peta_res.get(&akun.id);
            let sesi = peta_sesi.get(&akun.id);

            let kartu = gtk::Box::new(gtk::Orientation::Vertical, 10);
            kartu.add_css_class(if sesi.is_some() {
                "kartu-manga-aktif"
            } else {
                "kartu-manga"
            });

            // Baris Judul Kartu
            let atas = gtk::Box::new(gtk::Orientation::Horizontal, 10);
            let avatar = buat_widget_avatar(akun, res, 46);
            let kol_nama = gtk::Box::new(gtk::Orientation::Vertical, 2);
            kol_nama.set_hexpand(true);

            let baris_nama = gtk::Box::new(gtk::Orientation::Horizontal, 6);
            let lbl_alias = buat_label(&akun.alias, &["subjudul-bagian"]);
            lbl_alias.set_hexpand(true);
            let badge_kanji = gtk::Label::new(Some(akun.peran_kantor.label_kanji()));
            badge_kanji.add_css_class("manga-tag-gelap");
            baris_nama.append(&lbl_alias);
            baris_nama.append(&badge_kanji);

            let teks_email = if akun.email.trim().is_empty() {
                format!("Terakhir: {}", waktu_relatif_terakhir(akun.terakhir_dibuka_millis))
            } else {
                akun.email.clone()
            };
            let lbl_email = buat_label(&teks_email, &["teks-sekunder"]);
            kol_nama.append(&baris_nama);
            kol_nama.append(&lbl_email);

            let status_badge = if let Some(s) = sesi {
                let l = gtk::Label::new(Some(if s.jendela_terbuka {
                    "TERBUKA"
                } else {
                    "AKTIF"
                }));
                l.add_css_class("manga-tag-merah");
                l
            } else {
                let l = gtk::Label::new(Some("STANDBY"));
                l.add_css_class("manga-tag-gelap");
                l
            };
            status_badge.set_valign(gtk::Align::Start);

            atas.append(&avatar);
            atas.append(&kol_nama);
            atas.append(&status_badge);
            kartu.append(&atas);

            // Quota Strip
            if let Some(r) = res {
                let pb = gtk::ProgressBar::new();
                pb.set_fraction((r.persen_kuota_mingguan.clamp(0, 100) as f64) / 100.0);
                pb.add_css_class(if r.persen_kuota_mingguan <= 20 {
                    "bar-merah"
                } else {
                    "bar-hijau"
                });

                let teks_eks = match ringkasan_token_ekstra(
                    &r.total_token_ekstra,
                    &r.sisa_token_ekstra,
                    &r.info_ekstra,
                    r.persen_kuota_ekstra,
                ) {
                    Some(k) => format!("Ekstra sisa {} / {}", k.sisa_teks, k.total_teks),
                    None => "Ekstra: -".to_string(),
                };
                let baris_q = gtk::Box::new(gtk::Orientation::Horizontal, 6);
                let l_w = buat_label(&format!("Mingguan {}%", r.persen_kuota_mingguan), &["teks-hijau"]);
                l_w.set_hexpand(true);
                let l_e = buat_label(&teks_eks, &["teks-sekunder"]);
                baris_q.append(&l_w);
                baris_q.append(&l_e);
                kartu.append(&pb);
                kartu.append(&baris_q);
            } else {
                kartu.append(&buat_label(
                    "Kuota belum tersinkron - buka akun sekali untuk membaca token",
                    &["teks-sekunder"],
                ));
            }

            // Metadata tags (Proxy, Approve, Buka ke-N)
            let meta_teks = format!(
                "{} | Approve: {} | {}x dibuka",
                if akun.proxy.jenis == JenisProxy::TanpaProxy {
                    "Direct".to_string()
                } else {
                    label_ringkas_proxy(&akun.proxy)
                },
                akun.mode_auto_approve.label(),
                akun.jumlah_dibuka
            );
            kartu.append(&buat_label(&meta_teks, &["teks-sekunder"]));

            // Tombol Aksi & Urutan
            let baris_aksi = gtk::Box::new(gtk::Orientation::Horizontal, 6);
            let btn_buka = gtk::Button::with_label("Buka");
            btn_buka.add_css_class("btn-utama");
            let btn_edit = gtk::Button::with_label("Edit");
            btn_edit.add_css_class("btn-sekunder");
            let btn_hapus = gtk::Button::with_label("Hapus");
            btn_hapus.add_css_class("btn-bahaya");

            let spacer = gtk::Box::new(gtk::Orientation::Horizontal, 0);
            spacer.set_hexpand(true);

            let btn_naik = gtk::Button::with_label("Naik");
            btn_naik.add_css_class("btn-sekunder");
            let btn_turun = gtk::Button::with_label("Turun");
            btn_turun.add_css_class("btn-sekunder");

            let posisi_asli = semua_akun.iter().position(|a| a.id == akun.id);
            btn_naik.set_sensitive(posisi_asli.is_some_and(|p| p > 0));
            btn_turun.set_sensitive(posisi_asli.is_some_and(|p| p + 1 < semua_akun.len()));

            baris_aksi.append(&btn_buka);
            baris_aksi.append(&btn_edit);
            baris_aksi.append(&btn_hapus);
            baris_aksi.append(&spacer);
            baris_aksi.append(&btn_naik);
            baris_aksi.append(&btn_turun);
            kartu.append(&baris_aksi);

            {
                let ctx = self.konteks.clone();
                let id_akun = akun.id.clone();
                btn_buka.connect_clicked(move |_| {
                    if let Err(err) = ctx.pengelola_sesi.buka_jendela_akun(&id_akun) {
                        ctx.tampilkan_toast(&format!("Gagal membuka: {err}"));
                    }
                    ctx.segarkan_semua();
                });
            }
            {
                let ctx = self.konteks.clone();
                let klon = akun.clone();
                btn_edit.connect_clicked(move |_| ctx.buka_dialog_akun(Some(klon.clone())));
            }
            {
                let ctx = self.konteks.clone();
                let id_akun = akun.id.clone();
                let alias = akun.alias.clone();
                btn_hapus.connect_clicked(move |_| {
                    konfirmasi_hapus_akun(&ctx, &id_akun, &alias);
                });
            }
            {
                let ctx = self.konteks.clone();
                let id_akun = akun.id.clone();
                btn_naik.connect_clicked(move |_| {
                    geser_urutan_akun(&ctx, &id_akun, -1);
                });
            }
            {
                let ctx = self.konteks.clone();
                let id_akun = akun.id.clone();
                btn_turun.connect_clicked(move |_| {
                    geser_urutan_akun(&ctx, &id_akun, 1);
                });
            }

            let col = (i % 2) as i32;
            let row = (i / 2) as i32;
            self.grid_kartu.attach(&kartu, col, row, 1, 1);
        }
    }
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

    kotak.append(&buat_label("Hapus Akun?", &["subjudul-bagian"]));
    kotak.append(&buat_label(
        &format!("Akun '{alias}' dan cookie profil lokalnya akan dihapus permanen."),
        &["teks-sekunder"],
    ));

    let baris = gtk::Box::new(gtk::Orientation::Horizontal, 8);
    baris.set_halign(gtk::Align::End);
    let btn_batal = gtk::Button::with_label("Batal");
    btn_batal.add_css_class("btn-sekunder");
    let btn_ya = gtk::Button::with_label("Ya, Hapus");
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
