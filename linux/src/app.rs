use std::cell::RefCell;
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
use crate::tema::terapkan_css_tema;
use crate::ui::beranda::HalamanBeranda;
use crate::ui::kantor::HalamanKantor;
use crate::ui::komponen::{buat_label, tampilkan_dialog_akun, KonteksApp};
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

    fn label(&self) -> &'static str {
        match self {
            Self::Beranda => "Beranda",
            Self::Monitor => "Monitor",
            Self::Kantor => "Kantor 3D",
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
        .default_width(1260)
        .default_height(820)
        .build();
    window.add_css_class("latar-utama");

    let konteks = Rc::new(KonteksApp {
        brankas: brankas.clone(),
        pengelola_sesi: pengelola_sesi.clone(),
        pengelola_kantor: pengelola_kantor.clone(),
        provider_css,
        window: window.clone(),
        on_segarkan_semua: Rc::new(RefCell::new(None)),
        on_toast: Rc::new(RefCell::new(None)),
        on_buka_dialog_akun: Rc::new(RefCell::new(None)),
    });

    // Dialog Akun Callback
    {
        let ctx_w = Rc::downgrade(&konteks);
        *konteks.on_buka_dialog_akun.borrow_mut() = Some(Rc::new(move |akun| {
            if let Some(c) = ctx_w.upgrade() {
                tampilkan_dialog_akun(&c, akun);
            }
        }));
    }

    // Toast Overlay
    let overlay_utama = gtk::Overlay::new();
    let stack_pin = gtk::Stack::new();
    stack_pin.set_transition_type(gtk::StackTransitionType::Crossfade);
    overlay_utama.set_child(Some(&stack_pin));

    let label_toast = gtk::Label::new(None);
    label_toast.add_css_class("toast-banner");
    label_toast.set_halign(gtk::Align::Center);
    label_toast.set_valign(gtk::Align::End);
    label_toast.set_margin_bottom(22);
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

    // Halaman Utama (Sidebar + Stack 5 Tab)
    let wadah_utama = gtk::Box::new(gtk::Orientation::Horizontal, 0);

    let sidebar = gtk::Box::new(gtk::Orientation::Vertical, 8);
    sidebar.add_css_class("nav-sidebar");
    sidebar.set_width_request(210);

    let tag_brand = buat_label("SKYMUSE // DESKTOP", &["manga-tag-merah"]);
    tag_brand.set_halign(gtk::Align::Start);
    let judul_brand = buat_label("SkyMuse", &["judul-halaman"]);
    let sub_brand = buat_label(
        &format!("Linux Native v{VERSI_APLIKASI_LINUX}"),
        &["teks-sekunder"],
    );
    sidebar.append(&tag_brand);
    sidebar.append(&judul_brand);
    sidebar.append(&sub_brand);

    let pemisah = gtk::Separator::new(gtk::Orientation::Horizontal);
    pemisah.set_margin_top(6);
    pemisah.set_margin_bottom(6);
    sidebar.append(&pemisah);

    let stack_konten = gtk::Stack::new();
    stack_konten.set_hexpand(true);
    stack_konten.set_vexpand(true);
    stack_konten.set_transition_type(gtk::StackTransitionType::Crossfade);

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

    let tab_aktif = Rc::new(RefCell::new(TabNavigasi::Beranda));
    let tombol_nav: Rc<RefCell<Vec<(TabNavigasi, gtk::Button)>>> = Rc::new(RefCell::new(Vec::new()));

    for tab in [
        TabNavigasi::Beranda,
        TabNavigasi::Monitor,
        TabNavigasi::Kantor,
        TabNavigasi::SesiRam,
        TabNavigasi::Pengaturan,
    ] {
        let btn = gtk::Button::with_label(tab.label());
        if let Some(child) = btn.child().and_then(|c| c.downcast::<gtk::Label>().ok()) {
            child.set_halign(gtk::Align::Start);
        }
        btn.add_css_class(if tab == TabNavigasi::Beranda {
            "nav-item-aktif"
        } else {
            "nav-item"
        });
        sidebar.append(&btn);
        tombol_nav.borrow_mut().push((tab, btn));
    }

    let spacer_nav = gtk::Box::new(gtk::Orientation::Vertical, 0);
    spacer_nav.set_vexpand(true);
    sidebar.append(&spacer_nav);

    let lbl_ringkas_sidebar = buat_label("0 Akun | 0 Sesi", &["teks-sekunder"]);
    sidebar.append(&lbl_ringkas_sidebar);

    for (tab_target, btn) in tombol_nav.borrow().iter() {
        let t_target = *tab_target;
        let t_aktif = tab_aktif.clone();
        let all_btn = tombol_nav.clone();
        let stk = stack_konten.clone();
        let ctx_c = konteks.clone();
        btn.connect_clicked(move |_| {
            *t_aktif.borrow_mut() = t_target;
            stk.set_visible_child_name(t_target.id_stack());
            for (tab_item, b) in all_btn.borrow().iter() {
                b.remove_css_class("nav-item");
                b.remove_css_class("nav-item-aktif");
                b.remove_css_class("nav-item-kantor-aktif");
                if *tab_item == t_target {
                    b.add_css_class(if t_target == TabNavigasi::Kantor {
                        "nav-item-kantor-aktif"
                    } else {
                        "nav-item-aktif"
                    });
                } else {
                    b.add_css_class("nav-item");
                }
            }
            ctx_c.segarkan_semua();
        });
    }

    wadah_utama.append(&sidebar);
    wadah_utama.append(&stack_konten);

    // Pasang Segarkan Semua Callback
    {
        let b = hal_beranda.clone();
        let m = hal_monitor.clone();
        let k = hal_kantor.clone();
        let s = hal_sesi.clone();
        let p = hal_pengaturan.clone();
        let br = brankas.clone();
        let ps = pengelola_sesi.clone();
        let lbl_sb = lbl_ringkas_sidebar.clone();
        *konteks.on_segarkan_semua.borrow_mut() = Some(Rc::new(move || {
            b.segarkan();
            m.segarkan();
            k.segarkan();
            s.segarkan();
            p.segarkan();
            let jml_akun = br.muat_semua_akun().len();
            let jml_sesi = ps.status_semua_sesi().len();
            lbl_sb.set_text(&format!("{jml_akun} Akun | {jml_sesi} Sesi"));
        }));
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
        let ps = pengelola_sesi.clone();
        let br = brankas.clone();
        let lbl_sb = lbl_ringkas_sidebar.clone();
        glib::timeout_add_local(Duration::from_secs(15), move || {
            m.segarkan();
            s.segarkan();
            let jml_akun = br.muat_semua_akun().len();
            let jml_sesi = ps.status_semua_sesi().len();
            lbl_sb.set_text(&format!("{jml_akun} Akun | {jml_sesi} Sesi"));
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
    stack_pin.add_named(&wadah_utama, Some("utama"));
    if pengaturan_awal.pin_aktif() {
        let gerbang = bangun_gerbang_pin(&konteks, &stack_pin);
        stack_pin.add_named(&gerbang, Some("pin"));
        stack_pin.set_visible_child_name("pin");
    } else {
        stack_pin.set_visible_child_name("utama");
    }

    // Pastikan sesi ditidurkan bersih saat window ditutup
    {
        let ps = pengelola_sesi.clone();
        window.connect_close_request(move |_| {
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

    let kartu = gtk::Box::new(gtk::Orientation::Vertical, 12);
    kartu.add_css_class("kartu-manga");
    kartu.set_width_request(360);

    let tag = buat_label("BRANKAS TERKUNCI", &["manga-tag-merah"]);
    tag.set_halign(gtk::Align::Start);
    kartu.append(&tag);
    kartu.append(&buat_label("Masukkan PIN SkyMuse", &["subjudul-bagian"]));
    kartu.append(&buat_label(
        "Brankas akun dilindungi PIN. Masukkan PIN untuk membuka sesi Linux.",
        &["teks-sekunder"],
    ));

    let e_pin = gtk::PasswordEntry::builder()
        .placeholder_text("PIN Brankas")
        .show_peek_icon(true)
        .build();
    let lbl_err = buat_label("", &["teks-merah"]);
    lbl_err.set_visible(false);
    let btn_buka = gtk::Button::with_label("Buka Brankas");
    btn_buka.add_css_class("btn-utama");

    kartu.append(&e_pin);
    kartu.append(&lbl_err);
    kartu.append(&btn_buka);
    luar.append(&kartu);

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
