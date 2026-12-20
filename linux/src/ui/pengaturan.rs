use std::cell::RefCell;
use std::path::PathBuf;
use std::rc::Rc;
use std::sync::mpsc;
use std::time::Duration;

use gtk::{gio, glib};
use gtk::prelude::*;

use crate::data::jaringan;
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
}

impl HalamanPengaturan {
    pub fn baru(konteks: &Rc<KonteksApp>) -> Rc<Self> {
        let widget = gtk::Box::new(gtk::Orientation::Vertical, 0);

        let scroll = gtk::ScrolledWindow::builder()
            .hscrollbar_policy(gtk::PolicyType::Never)
            .vexpand(true)
            .build();

        let pembungkus = gtk::Box::new(gtk::Orientation::Vertical, 16);
        pembungkus.set_halign(gtk::Align::Center);
        pembungkus.set_size_request(860, -1);
        pembungkus.set_margin_top(18);
        pembungkus.set_margin_bottom(108);
        pembungkus.set_margin_start(20);
        pembungkus.set_margin_end(20);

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
        });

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
