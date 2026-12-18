use std::cell::RefCell;
use std::path::Path;
use std::rc::Rc;
use std::sync::mpsc;
use std::time::{Duration, SystemTime, UNIX_EPOCH};

use gtk::glib;
use gtk::prelude::*;

use crate::data::brankas::PenyimpanBrankas;
use crate::data::jaringan;
use crate::inti::model::{
    AkunMuse, InfoResourceMuse, JenisProxy, KonfigurasiProxy, ModeAutoApprove, ModePeramban,
    PeranKantor, URL_BAWAAN_MUSE, WarnaPenandaAkun,
};
use crate::inti::pengurai;
use crate::sesi::pengelola_kantor::PengelolaKantor;
use crate::sesi::pengelola_sesi::PengelolaSesi;

pub struct KonteksApp {
    pub brankas: PenyimpanBrankas,
    pub pengelola_sesi: Rc<PengelolaSesi>,
    pub pengelola_kantor: Rc<PengelolaKantor>,
    pub provider_css: gtk::CssProvider,
    pub window: gtk::ApplicationWindow,
    pub on_segarkan_semua: Rc<RefCell<Option<Rc<dyn Fn()>>>>,
    pub on_toast: Rc<RefCell<Option<Rc<dyn Fn(&str)>>>>,
    pub on_buka_dialog_akun: Rc<RefCell<Option<Rc<dyn Fn(Option<AkunMuse>)>>>>,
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
}

pub fn bersihkan_kotak(kotak: &gtk::Box) {
    while let Some(anak) = kotak.first_child() {
        kotak.remove(&anak);
    }
}

pub fn bersihkan_flowbox(flow: &gtk::FlowBox) {
    while let Some(anak) = flow.first_child() {
        flow.remove(&anak);
    }
}

pub fn bersihkan_listbox(list: &gtk::ListBox) {
    while let Some(anak) = list.first_child() {
        list.remove(&anak);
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
        alias
            .chars()
            .take(2)
            .collect::<String>()
            .to_uppercase()
            .if_empty_then("MS")
    }
}

trait StrFallback {
    fn if_empty_then(self, fallback: &str) -> String;
}

impl StrFallback for String {
    fn if_empty_then(self, fallback: &str) -> String {
        if self.trim().is_empty() {
            fallback.to_string()
        } else {
            self
        }
    }
}

pub fn buat_widget_avatar(
    akun: &AkunMuse,
    resource: Option<&InfoResourceMuse>,
    ukuran: i32,
) -> gtk::Box {
    let bingkai = gtk::Box::new(gtk::Orientation::Vertical, 0);
    bingkai.set_size_request(ukuran, ukuran);
    bingkai.set_halign(gtk::Align::Center);
    bingkai.set_valign(gtk::Align::Center);
    bingkai.set_overflow(gtk::Overflow::Hidden);

    let path_lokal = resource
        .map(|r| r.path_avatar_lokal.as_str())
        .unwrap_or("")
        .trim();

    if !path_lokal.is_empty() && Path::new(path_lokal).exists() {
        let gambar = gtk::Picture::for_filename(path_lokal);
        gambar.set_size_request(ukuran, ukuran);
        gambar.set_content_fit(gtk::ContentFit::Cover);
        gambar.set_can_shrink(true);
        bingkai.append(&gambar);

        let prov = gtk::CssProvider::new();
        prov.load_from_string(&format!(
            "* {{ border-radius: 999px; border: 2px solid {}; }}",
            akun.warna_penanda.hex()
        ));
        #[allow(deprecated)]
        bingkai
            .style_context()
            .add_provider(&prov, gtk::STYLE_PROVIDER_PRIORITY_USER);
        return bingkai;
    }

    let inisial = inisial_akun(&akun.alias);
    let (r, g, b) = akun.warna_penanda.rgb();
    let area = gtk::DrawingArea::new();
    area.set_content_width(ukuran);
    area.set_content_height(ukuran);
    area.set_draw_func(move |_area, cr, w, h| {
        let cx = w as f64 / 2.0;
        let cy = h as f64 / 2.0;
        let rad = (w.min(h) as f64 / 2.0) - 2.0;

        cr.arc(cx, cy, rad, 0.0, std::f64::consts::TAU);
        cr.set_source_rgb(r, g, b);
        let _ = cr.fill_preserve();
        cr.set_line_width(2.0);
        cr.set_source_rgb(0.08, 0.08, 0.09);
        let _ = cr.stroke();

        cr.set_source_rgb(1.0, 1.0, 1.0);
        cr.select_font_face("Sans", gtk::cairo::FontSlant::Normal, gtk::cairo::FontWeight::Bold);
        cr.set_font_size((ukuran as f64 * 0.36).max(11.0));
        if let Ok(ext) = cr.text_extents(&inisial) {
            let tx = cx - (ext.width() / 2.0 + ext.x_bearing());
            let ty = cy - (ext.height() / 2.0 + ext.y_bearing());
            cr.move_to(tx, ty);
            let _ = cr.show_text(&inisial);
        }
    });
    bingkai.append(&area);
    bingkai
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

    let akar = gtk::Box::new(gtk::Orientation::Vertical, 12);
    akar.set_margin_top(16);
    akar.set_margin_bottom(16);
    akar.set_margin_start(16);
    akar.set_margin_end(16);

    let tag = buat_label(
        if adalah_edit {
            "PROFIL AKUN // EDIT"
        } else {
            "PROFIL AKUN // BARU"
        },
        &["manga-tag-merah"],
    );
    tag.set_halign(gtk::Align::Start);
    akar.append(&tag);

    // Bagian Identitas
    let kartu_id = gtk::Box::new(gtk::Orientation::Vertical, 8);
    kartu_id.add_css_class("kartu-manga");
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

    // Warna Penanda
    kartu_id.append(&buat_label("Warna Kartu Penanda", &["teks-sekunder"]));
    let warna_terpilih = Rc::new(RefCell::new(draf.warna_penanda));
    let baris_warna = gtk::Box::new(gtk::Orientation::Horizontal, 6);
    baris_warna.set_homogeneous(false);
    let tombol_warna: Rc<RefCell<Vec<(WarnaPenandaAkun, gtk::Button)>>> =
        Rc::new(RefCell::new(Vec::new()));

    for warna in WarnaPenandaAkun::semua() {
        let btn = gtk::Button::with_label(warna.label());
        let prov = gtk::CssProvider::new();
        let sedang_ini = *warna == draf.warna_penanda;
        let gaya_border = if sedang_ini {
            "2.5px solid #DC2626"
        } else {
            "1.5px solid #141416"
        };
        prov.load_from_string(&format!(
            "button {{ background-color: {}; background-image: none; color: #FFFFFF; border: {gaya_border}; border-radius: 6px; padding: 4px 8px; font-size: 11px; font-weight: 800; }}",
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
                    "2.5px solid #DC2626"
                } else {
                    "1.5px solid #141416"
                };
                prov.load_from_string(&format!(
                    "button {{ background-color: {}; background-image: none; color: #FFFFFF; border: {brd}; border-radius: 6px; padding: 4px 8px; font-size: 11px; font-weight: 800; }}",
                    cand.hex()
                ));
                #[allow(deprecated)]
                b.style_context()
                    .add_provider(&prov, gtk::STYLE_PROVIDER_PRIORITY_USER);
            }
        });
    }
    kartu_id.append(&baris_warna);
    akar.append(&kartu_id);

    // Bagian Perilaku & Kantor
    let kartu_peran = gtk::Box::new(gtk::Orientation::Vertical, 8);
    kartu_peran.add_css_class("kartu-manga");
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
    akar.append(&kartu_peran);

    // Bagian Proxy Terisolasi
    let kartu_proxy = gtk::Box::new(gtk::Orientation::Vertical, 8);
    kartu_proxy.add_css_class("kartu-manga");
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
    akar.append(&kartu_proxy);

    // Bagian Import Cookie
    let kartu_cookie = gtk::Box::new(gtk::Orientation::Vertical, 8);
    kartu_cookie.add_css_class("kartu-manga");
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
    akar.append(&kartu_cookie);

    // Tombol Aksi Modal
    let baris_tombol = gtk::Box::new(gtk::Orientation::Horizontal, 10);
    baris_tombol.set_halign(gtk::Align::End);
    let btn_batal = gtk::Button::with_label("Batal");
    btn_batal.add_css_class("btn-sekunder");
    let btn_simpan = gtk::Button::with_label(if adalah_edit {
        "Simpan Perubahan"
    } else {
        "Simpan Akun"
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
