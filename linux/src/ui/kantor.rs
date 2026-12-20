use std::cell::RefCell;
use std::collections::{HashMap, HashSet};
use std::f64::consts::TAU;
use std::rc::Rc;
use std::time::Duration;

use gtk::glib;
use gtk::prelude::*;

use crate::inti::model::{
    KategoriSkill, MisiKantor, ModeKantor, PeranKantor, SkillKantor, StatusMisiKantor,
    TipePesanKantor,
};
use crate::inti::simulasi_kantor::{
    self, AktivitasKarakter, StatusKarakterKantor, StatusKucingKantor,
};
use crate::tema::{apakah_tema_gelap, token_canvas, TokenWarnaCanvas};
use crate::ui::komponen::{
    bersihkan_kotak, buat_kontrol_segmen_manga, buat_label, buat_lencana_miring,
    buat_tombol_segidelapan, bungkus_panel_koma, GayaLencana, GayaOctagon, KonteksApp,
    OpsiPanelKoma,
};

pub struct HalamanKantor {
    pub widget: gtk::Box,
    konteks: Rc<KonteksApp>,
    mode_terpilih: Rc<RefCell<ModeKantor>>,
    ronde_terpilih: Rc<RefCell<i32>>,
    konkuren_terpilih: Rc<RefCell<usize>>,
    id_mandor: Rc<RefCell<String>>,
    peserta_terpilih: Rc<RefCell<HashSet<String>>>,
    peran_override: Rc<RefCell<HashMap<String, PeranKantor>>>,
    hanya_mandor_balasan: Rc<RefCell<bool>>,
    karakter_sim: Rc<RefCell<Vec<StatusKarakterKantor>>>,
    kucing_sim: Rc<RefCell<StatusKucingKantor>>,
    kanvas_kantor: gtk::DrawingArea,
    kotak_status_kanvas: gtk::Box,
    kotak_mandor_peserta: gtk::Box,
    buffer_brief: gtk::TextBuffer,
    btn_mulai: gtk::Button,
    btn_henti: gtk::Button,
    lbl_langkah: gtk::Label,
    kotak_transkrip: gtk::Box,
    entry_balasan: gtk::Entry,
    btn_kirim_balasan: gtk::Button,
    kotak_riwayat: gtk::Box,
    scroll_transkrip: gtk::ScrolledWindow,
    jumlah_pesan_terakhir: Rc<RefCell<usize>>,
}

impl HalamanKantor {
    pub fn baru(konteks: &Rc<KonteksApp>) -> Rc<Self> {
        let widget = gtk::Box::new(gtk::Orientation::Vertical, 12);
        widget.set_margin_top(18);
        widget.set_margin_bottom(108);
        widget.set_margin_start(20);
        widget.set_margin_end(20);

        // Header Gaya Manga (`HeaderKantorManga`)
        let header = gtk::Box::new(gtk::Orientation::Horizontal, 12);
        let kol_h = gtk::Box::new(gtk::Orientation::Vertical, 4);
        kol_h.set_hexpand(true);
        let tag = buat_lencana_miring(konteks, "オフィス KANTOR MUSE", GayaLencana::Merah);
        tag.set_halign(gtk::Align::Start);
        kol_h.append(&tag);
        kol_h.append(&buat_label("Kantor Tim", &["judul-halaman"]));

        let tombol_kanan = gtk::Box::new(gtk::Orientation::Horizontal, 10);
        tombol_kanan.set_valign(gtk::Align::Center);
        let btn_skills = gtk::Button::with_label("Skills Library");
        btn_skills.add_css_class("btn-sekunder");
        let btn_tambah = buat_tombol_segidelapan(
            konteks,
            "+",
            GayaOctagon::AksenBiru,
            44,
            true,
            "Tambah akun baru",
        );
        tombol_kanan.append(&btn_skills);
        tombol_kanan.append(&btn_tambah);
        header.append(&kol_h);
        header.append(&tombol_kanan);
        widget.append(&header);

        {
            let ctx = konteks.clone();
            btn_tambah.connect_clicked(move |_| ctx.buka_dialog_akun(None));
        }

        // Split utama: Kiri (Denah Kantor 3D + Pengaturan Misi), Kanan (Papan Misi + Rapat + Riwayat)
        let split = gtk::Box::new(gtk::Orientation::Horizontal, 14);
        split.set_vexpand(true);

        // Kolom Kiri (Gulir)
        let scroll_kiri = gtk::ScrolledWindow::builder()
            .hscrollbar_policy(gtk::PolicyType::Never)
            .vexpand(true)
            .width_request(500)
            .build();
        let kol_kiri = gtk::Box::new(gtk::Orientation::Vertical, 14);
        kol_kiri.set_margin_bottom(12);

        // Kartu Denah Kantor 3D Isometrik
        let kartu_denah = gtk::Box::new(gtk::Orientation::Vertical, 8);
        kartu_denah.set_margin_top(14);
        kartu_denah.set_margin_bottom(14);
        kartu_denah.set_margin_start(14);
        kartu_denah.set_margin_end(14);
        let baris_judul_denah = gtk::Box::new(gtk::Orientation::Horizontal, 8);
        let lbl_denah = buat_label("DENAH KANTOR 3D ISOMETRIK", &["subjudul-bagian"]);
        lbl_denah.set_hexpand(true);
        let lbl_kucing = buat_label("Mochi aktif", &["teks-sekunder"]);
        baris_judul_denah.append(&lbl_denah);
        baris_judul_denah.append(&lbl_kucing);
        kartu_denah.append(&baris_judul_denah);

        let kanvas_kantor = gtk::DrawingArea::builder()
            .content_height(300)
            .hexpand(true)
            .build();
        kartu_denah.append(&kanvas_kantor);

        let kotak_status_kanvas = gtk::Box::new(gtk::Orientation::Horizontal, 6);
        kartu_denah.append(&kotak_status_kanvas);
        kol_kiri.append(&bungkus_panel_koma(
            konteks,
            &kartu_denah,
            OpsiPanelKoma::default(),
        ));

        // Kartu Konfigurasi Misi Baru
        let kartu_misi = gtk::Box::new(gtk::Orientation::Vertical, 10);
        kartu_misi.set_margin_top(14);
        kartu_misi.set_margin_bottom(14);
        kartu_misi.set_margin_start(14);
        kartu_misi.set_margin_end(14);

        let mode_terpilih = Rc::new(RefCell::new(ModeKantor::DiskusiBergilir));
        let ronde_terpilih = Rc::new(RefCell::new(2));
        let konkuren_terpilih = Rc::new(RefCell::new(2));

        // KontrolSegmen Mode (`Rapat` / `Delegasi`)
        let wadah_segmen_mode = gtk::Box::new(gtk::Orientation::Vertical, 0);
        let bangun_seg_mode: Rc<RefCell<Option<Rc<dyn Fn()>>>> = Rc::new(RefCell::new(None));
        {
            let ctx_m = konteks.clone();
            let mt_m = mode_terpilih.clone();
            let wsm = wadah_segmen_mode.clone();
            let bsm_ref = bangun_seg_mode.clone();
            let fn_m: Rc<dyn Fn()> = Rc::new(move || {
                bersihkan_kotak(&wsm);
                let labels = vec!["Rapat".to_string(), "Delegasi".to_string()];
                let idx = match *mt_m.borrow() {
                    ModeKantor::DiskusiBergilir => 0,
                    ModeKantor::DelegasiParalel => 1,
                };
                let mt_c = mt_m.clone();
                let bsm_c = bsm_ref.clone();
                let seg = buat_kontrol_segmen_manga(
                    &ctx_m,
                    &labels,
                    idx,
                    Rc::new(move |i| {
                        *mt_c.borrow_mut() = if i == 0 {
                            ModeKantor::DiskusiBergilir
                        } else {
                            ModeKantor::DelegasiParalel
                        };
                        if let Some(f) = bsm_c.borrow().as_ref() {
                            f();
                        }
                    }),
                );
                wsm.append(&seg);
            });
            *bangun_seg_mode.borrow_mut() = Some(fn_m.clone());
            fn_m();
        }
        kartu_misi.append(&wadah_segmen_mode);

        // Baris 3 Template Brief Cepat persis LayarKantor.kt
        let buffer_brief = gtk::TextBuffer::new(None);
        let baris_tpl = gtk::Box::new(gtk::Orientation::Horizontal, 6);
        baris_tpl.set_homogeneous(true);
        for (lbl, teks) in [
            ("Rapat Konten", "Rancang ide konten pendek hari ini yang punya hook 3 detik pertama kuat, alur cerita padat, dan CTA jelas."),
            ("Audit Rencana", "Evaluasi rencana kerja yang ada, cari celah kegagalan paling berisiko, lalu susun langkah perbaikan konkret."),
            ("Riset & Hook", "Analisis topik utama secara mendalam, temukan sudut pandang unik, dan tuliskan 5 variasi judul/hook siap pakai."),
        ] {
            let b = gtk::Button::with_label(lbl);
            b.add_css_class("btn-sekunder");
            let buf_c = buffer_brief.clone();
            b.connect_clicked(move |_| buf_c.set_text(teks));
            baris_tpl.append(&b);
        }
        kartu_misi.append(&baris_tpl);

        // Pilihan Ronde & Konkuren
        let baris_opsi = gtk::Box::new(gtk::Orientation::Horizontal, 8);
        baris_opsi.set_homogeneous(true);

        let opsi_ronde = [
            (1, "1 Putaran"),
            (2, "2 Putaran"),
            (3, "3 Putaran"),
            (0, "Unlimited (∞)"),
        ];
        let str_ronde: Vec<&str> = opsi_ronde.iter().map(|(_, s)| *s).collect();
        let dd_ronde = gtk::DropDown::from_strings(&str_ronde);
        dd_ronde.set_selected(1);

        let dd_slot = gtk::DropDown::from_strings(&["1 Slot Konkuren", "2 Slot Paralel"]);
        dd_slot.set_selected(1);

        baris_opsi.append(&dd_ronde);
        baris_opsi.append(&dd_slot);
        kartu_misi.append(&baris_opsi);

        let kotak_mandor_peserta = gtk::Box::new(gtk::Orientation::Vertical, 8);
        kartu_misi.append(&kotak_mandor_peserta);

        kartu_misi.append(&buat_label("Instruksi / Topik Rapat untuk Tim", &["teks-sekunder"]));
        let tv_brief = gtk::TextView::with_buffer(&buffer_brief);
        tv_brief.set_wrap_mode(gtk::WrapMode::WordChar);
        let scroll_brief = gtk::ScrolledWindow::builder()
            .min_content_height(84)
            .max_content_height(120)
            .child(&tv_brief)
            .build();
        kartu_misi.append(&scroll_brief);

        let baris_tombol_misi = gtk::Box::new(gtk::Orientation::Horizontal, 8);
        let btn_mulai = gtk::Button::with_label("MULAI RAPAT / MISI");
        btn_mulai.add_css_class("btn-utama");
        btn_mulai.set_hexpand(true);
        let btn_henti = gtk::Button::with_label("Hentikan");
        btn_henti.add_css_class("btn-bahaya");
        baris_tombol_misi.append(&btn_mulai);
        baris_tombol_misi.append(&btn_henti);
        kartu_misi.append(&baris_tombol_misi);
        kol_kiri.append(&bungkus_panel_koma(
            konteks,
            &kartu_misi,
            OpsiPanelKoma::default(),
        ));

        // Riwayat Misi
        let kartu_riwayat = gtk::Box::new(gtk::Orientation::Vertical, 8);
        kartu_riwayat.set_margin_top(14);
        kartu_riwayat.set_margin_bottom(14);
        kartu_riwayat.set_margin_start(14);
        kartu_riwayat.set_margin_end(14);
        kartu_riwayat.append(&buat_label("RIWAYAT RAPAT & MISI", &["subjudul-bagian"]));
        let kotak_riwayat = gtk::Box::new(gtk::Orientation::Vertical, 6);
        kartu_riwayat.append(&kotak_riwayat);
        kol_kiri.append(&bungkus_panel_koma(
            konteks,
            &kartu_riwayat,
            OpsiPanelKoma::default(),
        ));

        scroll_kiri.set_child(Some(&kol_kiri));
        split.append(&scroll_kiri);

        // Kolom Kanan: Papan Misi & Obrolan Berkelanjutan
        let kol_kanan = gtk::Box::new(gtk::Orientation::Vertical, 10);
        kol_kanan.set_hexpand(true);
        kol_kanan.set_margin_top(14);
        kol_kanan.set_margin_bottom(14);
        kol_kanan.set_margin_start(14);
        kol_kanan.set_margin_end(14);

        let baris_papan = gtk::Box::new(gtk::Orientation::Horizontal, 8);
        let lbl_papan = buat_label("PAPAN DISKUSI & HASIL TIM", &["subjudul-bagian"]);
        lbl_papan.set_hexpand(true);
        let lbl_langkah = buat_label("Belum ada misi aktif", &["manga-tag-gelap"]);
        baris_papan.append(&lbl_papan);
        baris_papan.append(&lbl_langkah);
        kol_kanan.append(&baris_papan);

        let scroll_transkrip = gtk::ScrolledWindow::builder()
            .hscrollbar_policy(gtk::PolicyType::Never)
            .vexpand(true)
            .build();
        let kotak_transkrip = gtk::Box::new(gtk::Orientation::Vertical, 10);
        kotak_transkrip.set_margin_end(6);
        kotak_transkrip.set_margin_bottom(10);
        scroll_transkrip.set_child(Some(&kotak_transkrip));
        kol_kanan.append(&scroll_transkrip);

        // Bilah Balas / Sisip Chat Boss
        let baris_chat = gtk::Box::new(gtk::Orientation::Horizontal, 8);
        let btn_target_balasan = gtk::Button::with_label("Semua Tim");
        btn_target_balasan.add_css_class("btn-sekunder");
        let entry_balasan = gtk::Entry::builder()
            .placeholder_text("Ketik arahan lanjut ke rapat atau sisipan saat berjalan...")
            .hexpand(true)
            .build();
        let btn_kirim_balasan = gtk::Button::with_label("KIRIM");
        btn_kirim_balasan.add_css_class("btn-utama");
        baris_chat.append(&btn_target_balasan);
        baris_chat.append(&entry_balasan);
        baris_chat.append(&btn_kirim_balasan);
        kol_kanan.append(&baris_chat);

        let panel_kanan = bungkus_panel_koma(konteks, &kol_kanan, OpsiPanelKoma::default());
        panel_kanan.set_hexpand(true);
        panel_kanan.set_vexpand(true);
        split.append(&panel_kanan);
        widget.append(&split);

        let id_mandor = Rc::new(RefCell::new(String::new()));
        let peserta_terpilih = Rc::new(RefCell::new(HashSet::new()));
        let peran_override = Rc::new(RefCell::new(HashMap::new()));
        let hanya_mandor_balasan = Rc::new(RefCell::new(false));
        let karakter_sim = Rc::new(RefCell::new(Vec::new()));
        let kucing_sim = Rc::new(RefCell::new(simulasi_kantor::buat_kucing_awal()));
        let jumlah_pesan_terakhir = Rc::new(RefCell::new(0));

        let halaman = Rc::new(Self {
            widget,
            konteks: konteks.clone(),
            mode_terpilih: mode_terpilih.clone(),
            ronde_terpilih: ronde_terpilih.clone(),
            konkuren_terpilih: konkuren_terpilih.clone(),
            id_mandor: id_mandor.clone(),
            peserta_terpilih: peserta_terpilih.clone(),
            peran_override: peran_override.clone(),
            hanya_mandor_balasan: hanya_mandor_balasan.clone(),
            karakter_sim: karakter_sim.clone(),
            kucing_sim: kucing_sim.clone(),
            kanvas_kantor: kanvas_kantor.clone(),
            kotak_status_kanvas,
            kotak_mandor_peserta,
            buffer_brief,
            btn_mulai: btn_mulai.clone(),
            btn_henti: btn_henti.clone(),
            lbl_langkah,
            kotak_transkrip,
            entry_balasan: entry_balasan.clone(),
            btn_kirim_balasan: btn_kirim_balasan.clone(),
            kotak_riwayat,
            scroll_transkrip,
            jumlah_pesan_terakhir,
        });

        // Draw 3D Isometrik Kantor
        {
            let ctx = konteks.clone();
            let k_sim = karakter_sim.clone();
            let m_sim = kucing_sim.clone();
            kanvas_kantor.set_draw_func(move |_area, cr, w, h| {
                let p = ctx.brankas.muat_pengaturan();
                let gelap = apakah_tema_gelap(p.mode_tema);
                let tok = token_canvas(gelap);
                let kars = k_sim.borrow();
                let kucing = m_sim.borrow();
                gambar_denah_isometrik(cr, w as f64, h as f64, &kars, &kucing, tok);
            });
        }

        // Loop Simulasi 30fps
        {
            let hal = halaman.clone();
            glib::timeout_add_local(Duration::from_millis(33), move || {
                if hal.kanvas_kantor.is_mapped() {
                    let misi = hal.konteks.pengelola_kantor.misi_sekarang();
                    let sedang_berjalan =
                        misi.as_ref().is_some_and(|m| m.status == StatusMisiKantor::Berjalan);
                    let next_kars = simulasi_kantor::langkahkan_simulasi(
                        &hal.karakter_sim.borrow(),
                        0.033,
                        sedang_berjalan,
                        None,
                    );
                    *hal.karakter_sim.borrow_mut() = next_kars;
                    let next_kucing = simulasi_kantor::langkahkan_kucing(&hal.kucing_sim.borrow(), 0.033);
                    *hal.kucing_sim.borrow_mut() = next_kucing;
                    hal.kanvas_kantor.queue_draw();
                }
                glib::ControlFlow::Continue
            });
        }

        // Listener PengelolaKantor
        {
            let hal = halaman.clone();
            konteks.pengelola_kantor.tambah_pendengar(Rc::new(move || {
                hal.segarkan_papan_dan_simulasi();
            }));
        }

        // Event Dropdown Ronde/Slot
        {
            let rr = ronde_terpilih.clone();
            dd_ronde.connect_selected_notify(move |dd| {
                *rr.borrow_mut() = opsi_ronde
                    .get(dd.selected() as usize)
                    .map(|(v, _)| *v)
                    .unwrap_or(2);
            });
        }
        {
            let kr = konkuren_terpilih.clone();
            dd_slot.connect_selected_notify(move |dd| {
                *kr.borrow_mut() = if dd.selected() == 0 { 1 } else { 2 };
            });
        }

        // Tombol Skills Library
        {
            let hal = halaman.clone();
            btn_skills.connect_clicked(move |_| {
                tampilkan_dialog_skills(&hal.konteks);
            });
        }

        // Tombol Mulai & Hentikan Misi
        {
            let hal = halaman.clone();
            btn_mulai.connect_clicked(move |_| {
                let brief = hal
                    .buffer_brief
                    .text(
                        &hal.buffer_brief.start_iter(),
                        &hal.buffer_brief.end_iter(),
                        false,
                    )
                    .trim()
                    .to_string();
                let mandor = hal.id_mandor.borrow().clone();
                let peserta: Vec<String> = hal.peserta_terpilih.borrow().iter().cloned().collect();
                let override_map = hal.peran_override.borrow().clone();
                match hal.konteks.pengelola_kantor.mulai_misi(
                    &brief,
                    *hal.mode_terpilih.borrow(),
                    *hal.ronde_terpilih.borrow(),
                    *hal.konkuren_terpilih.borrow(),
                    &mandor,
                    &peserta,
                    &override_map,
                ) {
                    Ok(_) => {
                        hal.konteks.tampilkan_toast("Misi tim dimulai");
                        hal.segarkan();
                    }
                    Err(err) => {
                        hal.konteks.tampilkan_toast(&err);
                    }
                }
            });
        }
        {
            let hal = halaman.clone();
            btn_henti.connect_clicked(move |_| {
                hal.konteks.pengelola_kantor.hentikan_misi();
                hal.konteks.tampilkan_toast("Misi dihentikan");
                hal.segarkan();
            });
        }

        // Target balasan & Kirim balasan
        {
            let state = hanya_mandor_balasan.clone();
            btn_target_balasan.connect_clicked(move |btn| {
                let mut hm = state.borrow_mut();
                *hm = !*hm;
                btn.set_label(if *hm { "Mandor Saja" } else { "Semua Tim" });
            });
        }
        {
            let hal = halaman.clone();
            let aksi_kirim = Rc::new(move || {
                let teks = hal.entry_balasan.text().trim().to_string();
                if teks.is_empty() {
                    return;
                }
                let hm = *hal.hanya_mandor_balasan.borrow();
                let ov = hal.peran_override.borrow().clone();
                match hal
                    .konteks
                    .pengelola_kantor
                    .kirim_balasan_rapat(&teks, hm, &ov)
                {
                    Ok(disisipkan) => {
                        hal.entry_balasan.set_text("");
                        hal.konteks.tampilkan_toast(if disisipkan {
                            "Arahan Boss disisipkan ke rapat berjalan"
                        } else {
                            "Melanjutkan percakapan di rapat ini"
                        });
                    }
                    Err(err) => {
                        hal.konteks.tampilkan_toast(&err);
                    }
                }
            });
            let ak1 = aksi_kirim.clone();
            btn_kirim_balasan.connect_clicked(move |_| ak1());
            let ak2 = aksi_kirim.clone();
            entry_balasan.connect_activate(move |_| ak2());
        }

        halaman.segarkan();
        halaman
    }

    pub fn segarkan(self: &Rc<Self>) {
        self.bangun_mandor_dan_peserta();
        self.segarkan_papan_dan_simulasi();
    }

    fn bangun_mandor_dan_peserta(self: &Rc<Self>) {
        let daftar_akun = self.konteks.brankas.muat_semua_akun();
        bersihkan_kotak(&self.kotak_mandor_peserta);

        if daftar_akun.is_empty() {
            self.kotak_mandor_peserta.append(&buat_label(
                "Tambahkan minimal 1 akun Muse terlebih dahulu.",
                &["teks-sekunder"],
            ));
            return;
        }

        // Pastikan mandor default valid
        {
            let mut m = self.id_mandor.borrow_mut();
            if m.is_empty() || !daftar_akun.iter().any(|a| a.id == *m) {
                let default_m = daftar_akun
                    .iter()
                    .find(|a| a.peran_kantor == PeranKantor::Mandor)
                    .unwrap_or(&daftar_akun[0]);
                *m = default_m.id.clone();
            }
        }
        // Default peserta: semua jika kosong
        {
            let mut ps = self.peserta_terpilih.borrow_mut();
            if ps.is_empty() {
                for a in &daftar_akun {
                    ps.insert(a.id.clone());
                }
            }
        }

        // Pilih Mandor
        self.kotak_mandor_peserta
            .append(&buat_label("Mandor / Koordinator", &["teks-sekunder"]));
        let mut str_mandor = vec!["Belum ada"];
        let refs_mandor: Vec<&str> = if daftar_akun.is_empty() {
            str_mandor.clear();
            Vec::new()
        } else {
            daftar_akun.iter().map(|a| a.alias.as_str()).collect()
        };
        let dd_mandor = gtk::DropDown::from_strings(&refs_mandor);
        let cur_m = self.id_mandor.borrow().clone();
        if let Some(pos) = daftar_akun.iter().position(|a| a.id == cur_m) {
            dd_mandor.set_selected(pos as u32);
        }
        {
            let ov_ref = self.peran_override.clone();
            let id_m = self.id_mandor.clone();
            let ps_ref = self.peserta_terpilih.clone();
            let hal = self.clone();
            let ids_semua: Vec<String> = daftar_akun.iter().map(|a| a.id.clone()).collect();
            dd_mandor.connect_selected_notify(move |dd| {
                if let Some(id) = ids_semua.get(dd.selected() as usize) {
                    *id_m.borrow_mut() = id.clone();
                    ps_ref.borrow_mut().insert(id.clone());
                    let _ = &ov_ref;
                    hal.segarkan_papan_dan_simulasi();
                }
            });
        }
        self.kotak_mandor_peserta.append(&dd_mandor);

        // Daftar Peserta + Peran Override
        self.kotak_mandor_peserta
            .append(&buat_label("Peserta Tim & Peran Rapat", &["teks-sekunder"]));
        for akun in &daftar_akun {
            let row = gtk::Box::new(gtk::Orientation::Horizontal, 8);
            let cb = gtk::CheckButton::with_label(&akun.alias);
            cb.set_hexpand(true);
            cb.set_active(self.peserta_terpilih.borrow().contains(&akun.id));
            {
                let ps_ref = self.peserta_terpilih.clone();
                let id_a = akun.id.clone();
                cb.connect_toggled(move |c| {
                    let mut ps = ps_ref.borrow_mut();
                    if c.is_active() {
                        ps.insert(id_a.clone());
                    } else {
                        ps.remove(&id_a);
                    }
                });
            }

            let semua_peran = PeranKantor::semua();
            let label_peran: Vec<&str> = semua_peran.iter().map(|p| p.label()).collect();
            let dd_p = gtk::DropDown::from_strings(&label_peran);
            let p_aktif = self
                .peran_override
                .borrow()
                .get(&akun.id)
                .copied()
                .unwrap_or(akun.peran_kantor);
            let idx_p = semua_peran.iter().position(|p| *p == p_aktif).unwrap_or(4);
            dd_p.set_selected(idx_p as u32);
            {
                let ov_ref = self.peran_override.clone();
                let id_a = akun.id.clone();
                dd_p.connect_selected_notify(move |dd| {
                    if let Some(p) = semua_peran.get(dd.selected() as usize).copied() {
                        ov_ref.borrow_mut().insert(id_a.clone(), p);
                    }
                });
            }

            row.append(&cb);
            row.append(&dd_p);
            self.kotak_mandor_peserta.append(&row);
        }
    }

    pub fn segarkan_papan_dan_simulasi(self: &Rc<Self>) {
        let semua_akun = self.konteks.brankas.muat_semua_akun();
        let misi = self.konteks.pengelola_kantor.misi_sekarang();

        // Sinkronisasi daftar karakter simulasi
        let mut rng_peserta = self.peserta_terpilih.borrow().clone();
        if rng_peserta.is_empty() {
            for a in &semua_akun {
                rng_peserta.insert(a.id.clone());
            }
        }
        let kars_baru = simulasi_kantor::sinkronkan_daftar_karakter(
            &self.karakter_sim.borrow(),
            &semua_akun,
            misi.as_ref(),
            None,
            &rng_peserta,
        );
        *self.karakter_sim.borrow_mut() = kars_baru.clone();

        // Strip badge singkat di bawah kanvas
        bersihkan_kotak(&self.kotak_status_kanvas);
        for k in kars_baru.iter().take(6) {
            let teks = format!("{}: {}", k.alias, k.aktivitas_sekarang.label_singkat());
            let pill = gtk::Label::new(Some(&teks));
            pill.add_css_class(if k.sorot_aktif {
                "manga-tag-merah"
            } else {
                "manga-tag-gelap"
            });
            self.kotak_status_kanvas.append(&pill);
        }

        let sedang_berjalan = misi
            .as_ref()
            .is_some_and(|m| m.status == StatusMisiKantor::Berjalan);
        self.btn_mulai.set_sensitive(!sedang_berjalan);
        self.btn_henti.set_sensitive(sedang_berjalan);

        // Transkrip Pesan
        bersihkan_kotak(&self.kotak_transkrip);
        if let Some(ref m) = misi {
            let status_teks = if m.langkah_sekarang.is_empty() {
                m.status.label().to_string()
            } else {
                m.langkah_sekarang.clone()
            };
            self.lbl_langkah.set_text(&status_teks);
            self.entry_balasan.set_sensitive(true);
            self.btn_kirim_balasan.set_sensitive(true);

            let peng = self.konteks.brankas.muat_pengaturan();
            let nama_boss = if peng.nama_pemberi_misi.trim().is_empty() {
                "Boss"
            } else {
                peng.nama_pemberi_misi.trim()
            };

            let mut ronde_sebelumnya = -1;
            for p in &m.daftar_pesan {
                if p.ronde > 0 && p.ronde != ronde_sebelumnya {
                    ronde_sebelumnya = p.ronde;
                    let pembatas = gtk::Label::new(Some(&format!("PUTARAN {}", p.ronde)));
                    pembatas.add_css_class("pembatas-ronde");
                    pembatas.set_halign(gtk::Align::Center);
                    self.kotak_transkrip.append(&pembatas);
                }

                let is_boss = p.tipe == TipePesanKantor::BriefBoss;
                let kartu = gtk::Box::new(gtk::Orientation::Vertical, 4);
                kartu.add_css_class(if is_boss { "bubble-boss" } else { "bubble-tim" });

                let tajuk = if is_boss {
                    format!("{nama_boss} ({})", p.tipe.label())
                } else {
                    format!(
                        "{} [{} {} - {}]",
                        p.pengirim_alias,
                        p.peran.label_kanji(),
                        p.peran.label(),
                        p.tipe.label()
                    )
                };
                let lbl_t = gtk::Label::new(Some(&tajuk));
                lbl_t.set_halign(gtk::Align::Start);
                lbl_t.add_css_class(if is_boss { "manga-tag-merah" } else { "manga-tag-gelap" });
                kartu.append(&lbl_t);

                let lbl_isi = gtk::Label::new(Some(&p.isi));
                lbl_isi.set_halign(gtk::Align::Start);
                lbl_isi.set_wrap(true);
                lbl_isi.set_selectable(true);
                kartu.append(&lbl_isi);

                self.kotak_transkrip.append(&kartu);
            }

            let jumlah_sekarang = m.daftar_pesan.len();
            if jumlah_sekarang != *self.jumlah_pesan_terakhir.borrow() {
                *self.jumlah_pesan_terakhir.borrow_mut() = jumlah_sekarang;
                let scr = self.scroll_transkrip.clone();
                glib::idle_add_local_once(move || {
                    let vadj = scr.vadjustment();
                    vadj.set_value(vadj.upper());
                });
            }
        } else {
            self.lbl_langkah.set_text("Siap memulai rapat baru");
            self.entry_balasan.set_sensitive(false);
            self.btn_kirim_balasan.set_sensitive(false);
            self.kotak_transkrip.append(&buat_label(
                "Pilih Mandor, peserta tim, dan tulis brief untuk memulai diskusi atau delegasi paralel antar akun Muse.",
                &["teks-sekunder"],
            ));
        }

        // Riwayat Misi
        bersihkan_kotak(&self.kotak_riwayat);
        let riwayat = self.konteks.pengelola_kantor.daftar_riwayat();
        if riwayat.is_empty() {
            self.kotak_riwayat.append(&buat_label(
                "Belum ada riwayat rapat.",
                &["teks-sekunder"],
            ));
        } else {
            for item in riwayat.iter().take(12) {
                let row = gtk::Box::new(gtk::Orientation::Horizontal, 6);
                let btn_buka = gtk::Button::with_label(&format!(
                    "{} ({})",
                    item.judul,
                    item.status.label()
                ));
                btn_buka.set_hexpand(true);
                btn_buka.add_css_class(
                    if misi.as_ref().is_some_and(|m| m.id == item.id) {
                        "btn-tinta"
                    } else {
                        "btn-sekunder"
                    },
                );
                {
                    let hal = self.clone();
                    let klon: MisiKantor = item.clone();
                    btn_buka.connect_clicked(move |_| {
                        hal.konteks.pengelola_kantor.pilih_misi_riwayat(klon.clone());
                    });
                }

                let btn_del = gtk::Button::with_label("Hapus");
                btn_del.add_css_class("btn-bahaya");
                {
                    let hal = self.clone();
                    let id_m = item.id.clone();
                    btn_del.connect_clicked(move |_| {
                        hal.konteks.pengelola_kantor.hapus_misi(&id_m);
                        hal.segarkan_papan_dan_simulasi();
                    });
                }

                row.append(&btn_buka);
                row.append(&btn_del);
                self.kotak_riwayat.append(&row);
            }
        }
    }
}

// =========================================================================
// RENDERER 3D ISOMETRIK KANTOR + KUCING MOCHI (CAIRO)
// =========================================================================

fn iso(nx: f64, ny: f64, nz: f64, origin_x: f64, origin_y: f64, skala_x: f64, skala_y: f64) -> (f64, f64) {
    let sx = origin_x + (nx - ny) * skala_x;
    let sy = origin_y + (nx + ny) * skala_y - nz * skala_y * 1.9;
    (sx, sy)
}

fn gambar_kotak_iso(
    cr: &gtk::cairo::Context,
    x0: f64,
    y0: f64,
    dx: f64,
    dy: f64,
    h: f64,
    warna_atas: (f64, f64, f64),
    warna_kiri: (f64, f64, f64),
    warna_kanan: (f64, f64, f64),
    ox: f64,
    oy: f64,
    sx: f64,
    sy: f64,
) {
    let p001 = iso(x0, y0, h, ox, oy, sx, sy);
    let p101 = iso(x0 + dx, y0, h, ox, oy, sx, sy);
    let p111 = iso(x0 + dx, y0 + dy, h, ox, oy, sx, sy);
    let p011 = iso(x0, y0 + dy, h, ox, oy, sx, sy);
    let p110 = iso(x0 + dx, y0 + dy, 0.0, ox, oy, sx, sy);
    let p010 = iso(x0, y0 + dy, 0.0, ox, oy, sx, sy);
    let p100 = iso(x0 + dx, y0, 0.0, ox, oy, sx, sy);

    // Sisi kiri (y = y0 + dy)
    cr.set_source_rgb(warna_kiri.0, warna_kiri.1, warna_kiri.2);
    cr.move_to(p011.0, p011.1);
    cr.line_to(p111.0, p111.1);
    cr.line_to(p110.0, p110.1);
    cr.line_to(p010.0, p010.1);
    cr.close_path();
    let _ = cr.fill_preserve();
    cr.set_source_rgb(0.10, 0.10, 0.12);
    cr.set_line_width(1.0);
    let _ = cr.stroke();

    // Sisi kanan (x = x0 + dx)
    cr.set_source_rgb(warna_kanan.0, warna_kanan.1, warna_kanan.2);
    cr.move_to(p101.0, p101.1);
    cr.line_to(p111.0, p111.1);
    cr.line_to(p110.0, p110.1);
    cr.line_to(p100.0, p100.1);
    cr.close_path();
    let _ = cr.fill_preserve();
    cr.set_source_rgb(0.10, 0.10, 0.12);
    let _ = cr.stroke();

    // Atap kotak
    cr.set_source_rgb(warna_atas.0, warna_atas.1, warna_atas.2);
    cr.move_to(p001.0, p001.1);
    cr.line_to(p101.0, p101.1);
    cr.line_to(p111.0, p111.1);
    cr.line_to(p011.0, p011.1);
    cr.close_path();
    let _ = cr.fill_preserve();
    cr.set_source_rgb(0.10, 0.10, 0.12);
    let _ = cr.stroke();
}

fn warna_peran(peran: PeranKantor) -> (f64, f64, f64) {
    match peran {
        PeranKantor::Mandor => (0.10, 0.42, 0.88),
        PeranKantor::Riset => (0.09, 0.62, 0.36),
        PeranKantor::Eksekutor => (0.88, 0.48, 0.08),
        PeranKantor::Reviewer => (0.86, 0.16, 0.18),
        PeranKantor::Umum => (0.34, 0.40, 0.48),
    }
}

fn gambar_denah_isometrik(
    cr: &gtk::cairo::Context,
    w: f64,
    h: f64,
    karakter: &[StatusKarakterKantor],
    kucing: &StatusKucingKantor,
    tok: TokenWarnaCanvas,
) {
    cr.set_source_rgb(tok.latar_utama.0, tok.latar_utama.1, tok.latar_utama.2);
    let _ = cr.paint();

    let skala_x = (w * 0.43).max(140.0);
    let skala_y = (h * 0.36).max(80.0);
    let ox = w * 0.50;
    let oy = h * 0.14;

    // Lantai utama kantor (0..1 x 0..1)
    let f00 = iso(0.0, 0.0, 0.0, ox, oy, skala_x, skala_y);
    let f10 = iso(1.0, 0.0, 0.0, ox, oy, skala_x, skala_y);
    let f11 = iso(1.0, 1.0, 0.0, ox, oy, skala_x, skala_y);
    let f01 = iso(0.0, 1.0, 0.0, ox, oy, skala_x, skala_y);

    if tok.gelap {
        cr.set_source_rgb(0.11, 0.12, 0.14);
    } else {
        cr.set_source_rgb(0.92, 0.89, 0.84);
    }
    cr.move_to(f00.0, f00.1);
    cr.line_to(f10.0, f10.1);
    cr.line_to(f11.0, f11.1);
    cr.line_to(f01.0, f01.1);
    cr.close_path();
    let _ = cr.fill_preserve();
    cr.set_source_rgb(tok.tinta_panel.0, tok.tinta_panel.1, tok.tinta_panel.2);
    cr.set_line_width(2.0);
    let _ = cr.stroke();

    // Pola lantai zona: Ruang Kerja (kiri atas), Pantry (kanan atas), Meeting (kiri bawah), Lounge (kanan bawah)
    let zona_data = [
        (0.03, 0.04, 0.44, 0.44, (0.20, 0.35, 0.55)),
        (0.54, 0.04, 0.42, 0.40, (0.55, 0.38, 0.22)),
        (0.04, 0.53, 0.46, 0.42, (0.18, 0.48, 0.34)),
        (0.55, 0.52, 0.41, 0.43, (0.58, 0.24, 0.20)),
    ];
    for (zx, zy, zw, zh, col) in zona_data {
        let p0 = iso(zx, zy, 0.002, ox, oy, skala_x, skala_y);
        let p1 = iso(zx + zw, zy, 0.002, ox, oy, skala_x, skala_y);
        let p2 = iso(zx + zw, zy + zh, 0.002, ox, oy, skala_x, skala_y);
        let p3 = iso(zx, zy + zh, 0.002, ox, oy, skala_x, skala_y);
        cr.set_source_rgba(col.0, col.1, col.2, if tok.gelap { 0.22 } else { 0.14 });
        cr.move_to(p0.0, p0.1);
        cr.line_to(p1.0, p1.1);
        cr.line_to(p2.0, p2.1);
        cr.line_to(p3.0, p3.1);
        cr.close_path();
        let _ = cr.fill();
    }

    // Dinding belakang kaca + frame
    let w_top_l = iso(0.0, 0.0, 0.16, ox, oy, skala_x, skala_y);
    let w_top_r = iso(1.0, 0.0, 0.16, ox, oy, skala_x, skala_y);
    let w_top_f = iso(0.0, 1.0, 0.16, ox, oy, skala_x, skala_y);
    cr.set_source_rgba(0.45, 0.65, 0.85, 0.15);
    cr.move_to(f00.0, f00.1);
    cr.line_to(f10.0, f10.1);
    cr.line_to(w_top_r.0, w_top_r.1);
    cr.line_to(w_top_l.0, w_top_l.1);
    cr.close_path();
    let _ = cr.fill_preserve();
    cr.set_source_rgb(tok.tinta_panel.0, tok.tinta_panel.1, tok.tinta_panel.2);
    cr.set_line_width(1.6);
    let _ = cr.stroke();

    cr.set_source_rgba(0.45, 0.65, 0.85, 0.12);
    cr.move_to(f00.0, f00.1);
    cr.line_to(f01.0, f01.1);
    cr.line_to(w_top_f.0, w_top_f.1);
    cr.line_to(w_top_l.0, w_top_l.1);
    cr.close_path();
    let _ = cr.fill_preserve();
    cr.set_source_rgb(tok.tinta_panel.0, tok.tinta_panel.1, tok.tinta_panel.2);
    let _ = cr.stroke();

    // Meja kerja + Monitor PC (2 baris)
    let meja_coords = [(0.11, 0.12), (0.31, 0.12), (0.11, 0.32), (0.31, 0.32)];
    for (mx, my) in meja_coords {
        gambar_kotak_iso(
            cr, mx, my, 0.14, 0.08, 0.055,
            (0.84, 0.72, 0.56), (0.68, 0.56, 0.42), (0.58, 0.46, 0.34),
            ox, oy, skala_x, skala_y,
        );
        // Monitor PC menyala biru
        gambar_kotak_iso(
            cr, mx + 0.04, my + 0.02, 0.055, 0.015, 0.045,
            (0.18, 0.22, 0.28), (0.20, 0.68, 0.95), (0.12, 0.15, 0.20),
            ox, oy, skala_x, skala_y,
        );
    }

    // Pantry Counter + Mesin Kopi + Dispenser Galon
    gambar_kotak_iso(
        cr, 0.60, 0.08, 0.28, 0.09, 0.06,
        (0.92, 0.92, 0.94), (0.76, 0.76, 0.80), (0.62, 0.62, 0.66),
        ox, oy, skala_x, skala_y,
    );
    // Mesin Kopi
    gambar_kotak_iso(
        cr, 0.65, 0.10, 0.05, 0.05, 0.11,
        (0.25, 0.25, 0.28), (0.75, 0.16, 0.16), (0.18, 0.18, 0.20),
        ox, oy, skala_x, skala_y,
    );
    // Dispenser Galon Air Biru
    gambar_kotak_iso(
        cr, 0.81, 0.10, 0.05, 0.05, 0.10,
        (0.32, 0.72, 0.96), (0.88, 0.90, 0.94), (0.75, 0.78, 0.82),
        ox, oy, skala_x, skala_y,
    );

    // Meja Meeting Oktagonal-Balok di area kiri bawah
    gambar_kotak_iso(
        cr, 0.17, 0.64, 0.23, 0.18, 0.055,
        (0.76, 0.62, 0.46), (0.58, 0.46, 0.34), (0.48, 0.38, 0.28),
        ox, oy, skala_x, skala_y,
    );

    // Sofa Lounge + Tanaman Pot di kanan bawah
    gambar_kotak_iso(
        cr, 0.68, 0.79, 0.22, 0.10, 0.045,
        (0.84, 0.24, 0.24), (0.70, 0.18, 0.18), (0.58, 0.14, 0.14),
        ox, oy, skala_x, skala_y,
    );
    gambar_kotak_iso(
        cr, 0.60, 0.84, 0.04, 0.04, 0.05,
        (0.18, 0.65, 0.32), (0.68, 0.42, 0.26), (0.54, 0.32, 0.18),
        ox, oy, skala_x, skala_y,
    );

    // Urutkan entitas (karakter + kucing) berdasarkan depth (x + y)
    enum Entitas<'a> {
        Orang(&'a StatusKarakterKantor),
        Kucing(&'a StatusKucingKantor),
    }
    let mut entitas: Vec<(f64, Entitas)> = karakter
        .iter()
        .map(|k| ((k.x + k.y) as f64, Entitas::Orang(k)))
        .collect();
    entitas.push(((kucing.x + kucing.y) as f64, Entitas::Kucing(kucing)));
    entitas.sort_by(|a, b| a.0.total_cmp(&b.0));

    for (_, item) in entitas {
        match item {
            Entitas::Kucing(c) => {
                let (cx, cy) = iso(c.x as f64, c.y as f64, 0.0, ox, oy, skala_x, skala_y);
                cr.set_source_rgba(0.0, 0.0, 0.0, 0.22);
                cr.arc(cx, cy + 2.0, 7.0, 0.0, TAU);
                let _ = cr.fill();

                // Badan Mochi oranye-krem
                cr.set_source_rgb(0.95, 0.62, 0.24);
                let r_body = if c.tidur { 7.0 } else { 6.0 };
                cr.arc(cx, cy - 4.0, r_body, 0.0, TAU);
                let _ = cr.fill_preserve();
                cr.set_source_rgb(0.10, 0.10, 0.12);
                cr.set_line_width(1.2);
                let _ = cr.stroke();

                // Kepala + telinga
                let hx = cx + if c.hadap_kanan { 5.0 } else { -5.0 };
                let hy = cy - 9.0;
                cr.set_source_rgb(0.98, 0.72, 0.36);
                cr.arc(hx, hy, 4.5, 0.0, TAU);
                let _ = cr.fill_preserve();
                cr.set_source_rgb(0.10, 0.10, 0.12);
                let _ = cr.stroke();

                // Label Mochi
                cr.select_font_face("Sans", gtk::cairo::FontSlant::Normal, gtk::cairo::FontWeight::Bold);
                cr.set_font_size(9.0);
                cr.set_source_rgb(tok.teks_sekunder.0, tok.teks_sekunder.1, tok.teks_sekunder.2);
                cr.move_to(cx - 14.0, cy + 12.0);
                let _ = cr.show_text(if c.tidur { "Mochi Zzz" } else { "Mochi" });
            }
            Entitas::Orang(k) => {
                let (px, py) = iso(k.x as f64, k.y as f64, 0.0, ox, oy, skala_x, skala_y);
                let ayunan = if k.sedang_berjalan {
                    (k.fase_langkah as f64).sin() * 3.0
                } else {
                    0.0
                };
                let bob = if k.sedang_berjalan {
                    ((k.fase_langkah as f64) * 2.0).sin().abs() * 2.2
                } else if k.aktivitas_sekarang == AktivitasKarakter::MengetikPc {
                    (k.fase_langkah as f64 * 0.5).sin().abs() * 1.0
                } else {
                    0.0
                };

                // Bayangan & cincin sorot
                if k.sorot_aktif {
                    cr.set_source_rgba(tok.aksen_utama.0, tok.aksen_utama.1, tok.aksen_utama.2, 0.35);
                    cr.arc(px, py + 2.0, 14.0, 0.0, TAU);
                    let _ = cr.fill();
                } else {
                    cr.set_source_rgba(0.0, 0.0, 0.0, 0.25);
                    cr.arc(px, py + 2.0, 9.0, 0.0, TAU);
                    let _ = cr.fill();
                }

                // Kaki
                cr.set_source_rgb(0.15, 0.16, 0.20);
                cr.set_line_width(3.0);
                cr.move_to(px - 3.0, py - 9.0 - bob);
                cr.line_to(px - 3.5 + ayunan, py);
                cr.move_to(px + 3.0, py - 9.0 - bob);
                cr.line_to(px + 3.5 - ayunan, py);
                let _ = cr.stroke();

                // Baju sesuai peran
                let (br, bg, bb) = warna_peran(k.peran);
                cr.set_source_rgb(br, bg, bb);
                cr.rectangle(px - 6.5, py - 21.0 - bob, 13.0, 13.0);
                let _ = cr.fill_preserve();
                cr.set_source_rgb(0.08, 0.08, 0.10);
                cr.set_line_width(1.3);
                let _ = cr.stroke();

                // Kepala
                cr.set_source_rgb(0.98, 0.85, 0.74);
                cr.arc(px, py - 27.0 - bob, 6.2, 0.0, TAU);
                let _ = cr.fill_preserve();
                cr.set_source_rgb(0.08, 0.08, 0.10);
                let _ = cr.stroke();

                // Rambut anime gelap
                cr.set_source_rgb(0.10, 0.10, 0.12);
                cr.arc(px, py - 29.0 - bob, 6.3, std::f64::consts::PI, TAU);
                let _ = cr.fill();

                // Gelembung aksi / SFX jika aktif
                if k.sorot_aktif || k.aktivitas_sekarang == AktivitasKarakter::Berbicara {
                    let sfx = k.aktivitas_sekarang.sfx_manga();
                    cr.set_source_rgb(1.0, 1.0, 1.0);
                    cr.rectangle(px - 22.0, py - 50.0 - bob, 44.0, 14.0);
                    let _ = cr.fill_preserve();
                    cr.set_source_rgb(tok.aksen_utama.0, tok.aksen_utama.1, tok.aksen_utama.2);
                    cr.set_line_width(1.3);
                    let _ = cr.stroke();
                    cr.select_font_face("Sans", gtk::cairo::FontSlant::Normal, gtk::cairo::FontWeight::Bold);
                    cr.set_font_size(9.0);
                    cr.move_to(px - 17.0, py - 39.5 - bob);
                    let _ = cr.show_text(sfx);
                }

                // Nama Karakter di bawah kaki
                cr.select_font_face("Sans", gtk::cairo::FontSlant::Normal, gtk::cairo::FontWeight::Bold);
                cr.set_font_size(9.5);
                if let Ok(ext) = cr.text_extents(&k.alias) {
                    let bx = px - ext.width() / 2.0 - 4.0;
                    cr.set_source_rgba(0.06, 0.06, 0.08, 0.80);
                    cr.rectangle(bx, py + 4.0, ext.width() + 8.0, 13.0);
                    let _ = cr.fill();
                    cr.set_source_rgb(1.0, 1.0, 1.0);
                    cr.move_to(px - ext.width() / 2.0, py + 13.5);
                    let _ = cr.show_text(&k.alias);
                }
            }
        }
    }
}

// =========================================================================
// DIALOG SKILLS LIBRARY
// =========================================================================

fn tampilkan_dialog_skills(konteks: &Rc<KonteksApp>) {
    let dialog = gtk::Window::builder()
        .title("Skills Library Kantor Muse")
        .transient_for(&konteks.window)
        .modal(true)
        .default_width(680)
        .default_height(640)
        .build();
    dialog.add_css_class("latar-utama");

    let akar = gtk::Box::new(gtk::Orientation::Vertical, 12);
    akar.set_margin_top(16);
    akar.set_margin_bottom(16);
    akar.set_margin_start(16);
    akar.set_margin_end(16);

    let hdr = gtk::Box::new(gtk::Orientation::Horizontal, 8);
    let lbl = buat_label("Skills Library (Aturan Wajib Agen)", &["subjudul-bagian"]);
    lbl.set_hexpand(true);
    let btn_tambah = gtk::Button::with_label("+ Skill Baru");
    btn_tambah.add_css_class("btn-utama");
    let btn_reset = gtk::Button::with_label("Pulihkan Bawaan");
    btn_reset.add_css_class("btn-sekunder");
    hdr.append(&lbl);
    hdr.append(&btn_tambah);
    hdr.append(&btn_reset);
    akar.append(&hdr);

    let scroll = gtk::ScrolledWindow::builder()
        .hscrollbar_policy(gtk::PolicyType::Never)
        .vexpand(true)
        .build();
    let daftar_kotak = gtk::Box::new(gtk::Orientation::Vertical, 8);
    scroll.set_child(Some(&daftar_kotak));
    akar.append(&scroll);

    let btn_tutup = gtk::Button::with_label("Tutup");
    btn_tutup.add_css_class("btn-sekunder");
    btn_tutup.set_halign(gtk::Align::End);
    akar.append(&btn_tutup);
    dialog.set_child(Some(&akar));

    let segarkan_skills: Rc<RefCell<Option<Rc<dyn Fn()>>>> = Rc::new(RefCell::new(None));
    {
        let ctx = konteks.clone();
        let dk = daftar_kotak.clone();
        let dlg = dialog.clone();
        let s_ref = segarkan_skills.clone();
        let fn_render: Rc<dyn Fn()> = Rc::new(move || {
            bersihkan_kotak(&dk);
            let skills = ctx.brankas.muat_daftar_skill();
            for sk in skills {
                let card = gtk::Box::new(gtk::Orientation::Vertical, 6);
                card.add_css_class(if sk.aktif { "kartu-manga-aktif" } else { "kartu-manga" });

                let top = gtk::Box::new(gtk::Orientation::Horizontal, 8);
                let title = buat_label(&sk.nama, &["subjudul-bagian"]);
                title.set_hexpand(true);
                let badge = gtk::Label::new(Some(sk.kategori.label()));
                badge.add_css_class("manga-tag-gelap");
                let sw = gtk::Switch::new();
                sw.set_active(sk.aktif);
                {
                    let c = ctx.clone();
                    let id_sk = sk.id.clone();
                    sw.connect_state_set(move |_, aktif| {
                        let mut all = c.brankas.muat_daftar_skill();
                        if let Some(found) = all.iter_mut().find(|s| s.id == id_sk) {
                            found.aktif = aktif;
                            let _ = c.brankas.simpan_daftar_skill(&all);
                        }
                        glib::Propagation::Proceed
                    });
                }

                top.append(&title);
                top.append(&badge);
                top.append(&sw);
                card.append(&top);

                card.append(&buat_label(&sk.ringkasan, &["teks-sekunder"]));
                card.append(&buat_label(&sk.instruksi, &["teks-utama"]));

                let foot = gtk::Box::new(gtk::Orientation::Horizontal, 6);
                foot.set_halign(gtk::Align::End);
                let btn_edit = gtk::Button::with_label("Edit");
                btn_edit.add_css_class("btn-sekunder");
                {
                    let c = ctx.clone();
                    let d_p = dlg.clone();
                    let sk_k = sk.clone();
                    let sr = s_ref.clone();
                    btn_edit.connect_clicked(move |_| {
                        tampilkan_form_skill(&c, &d_p, Some(sk_k.clone()), sr.clone());
                    });
                }
                foot.append(&btn_edit);

                if !sk.bawaan {
                    let btn_del = gtk::Button::with_label("Hapus");
                    btn_del.add_css_class("btn-bahaya");
                    let c = ctx.clone();
                    let id_sk = sk.id.clone();
                    let sr = s_ref.clone();
                    btn_del.connect_clicked(move |_| {
                        let mut all = c.brankas.muat_daftar_skill();
                        all.retain(|s| s.id != id_sk);
                        let _ = c.brankas.simpan_daftar_skill(&all);
                        if let Some(f) = sr.borrow().as_ref() {
                            f();
                        }
                    });
                    foot.append(&btn_del);
                }
                card.append(&foot);
                dk.append(&card);
            }
        });
        *segarkan_skills.borrow_mut() = Some(fn_render.clone());
        fn_render();
    }

    {
        let ctx = konteks.clone();
        let dlg = dialog.clone();
        let sr = segarkan_skills.clone();
        btn_tambah.connect_clicked(move |_| {
            tampilkan_form_skill(&ctx, &dlg, None, sr.clone());
        });
    }
    {
        let ctx = konteks.clone();
        let sr = segarkan_skills.clone();
        btn_reset.connect_clicked(move |_| {
            let _ = ctx.brankas.pulihkan_skill_bawaan();
            ctx.tampilkan_toast("Skill bawaan dipulihkan");
            if let Some(f) = sr.borrow().as_ref() {
                f();
            }
        });
    }
    {
        let d = dialog.clone();
        btn_tutup.connect_clicked(move |_| d.close());
    }
    dialog.present();
}

fn tampilkan_form_skill(
    konteks: &Rc<KonteksApp>,
    parent: &gtk::Window,
    lama: Option<SkillKantor>,
    on_done: Rc<RefCell<Option<Rc<dyn Fn()>>>>,
) {
    let adalah_edit = lama.is_some();
    let draf = lama.unwrap_or_else(|| SkillKantor {
        id: uuid::Uuid::new_v4().to_string(),
        aktif: true,
        ..SkillKantor::default()
    });

    let dlg = gtk::Window::builder()
        .title(if adalah_edit { "Ubah Skill" } else { "Tambah Skill Baru" })
        .transient_for(parent)
        .modal(true)
        .default_width(480)
        .build();
    dlg.add_css_class("latar-utama");

    let box_v = gtk::Box::new(gtk::Orientation::Vertical, 10);
    box_v.set_margin_top(16);
    box_v.set_margin_bottom(16);
    box_v.set_margin_start(16);
    box_v.set_margin_end(16);

    let e_nama = gtk::Entry::builder().placeholder_text("Nama Skill").text(&draf.nama).build();
    let e_ringkas = gtk::Entry::builder().placeholder_text("Ringkasan singkat").text(&draf.ringkasan).build();
    let kats = KategoriSkill::semua();
    let kat_strs: Vec<&str> = kats.iter().map(|k| k.label()).collect();
    let dd_kat = gtk::DropDown::from_strings(&kat_strs);
    if let Some(p) = kats.iter().position(|k| *k == draf.kategori) {
        dd_kat.set_selected(p as u32);
    }

    let buf_inst = gtk::TextBuffer::new(None);
    buf_inst.set_text(&draf.instruksi);
    let tv_inst = gtk::TextView::with_buffer(&buf_inst);
    tv_inst.set_wrap_mode(gtk::WrapMode::WordChar);
    let scr = gtk::ScrolledWindow::builder().min_content_height(110).child(&tv_inst).build();

    box_v.append(&buat_label("Nama Skill", &["teks-sekunder"]));
    box_v.append(&e_nama);
    box_v.append(&buat_label("Kategori", &["teks-sekunder"]));
    box_v.append(&dd_kat);
    box_v.append(&buat_label("Ringkasan", &["teks-sekunder"]));
    box_v.append(&e_ringkas);
    box_v.append(&buat_label("Instruksi Wajib", &["teks-sekunder"]));
    box_v.append(&scr);

    let foot = gtk::Box::new(gtk::Orientation::Horizontal, 8);
    foot.set_halign(gtk::Align::End);
    let btn_batal = gtk::Button::with_label("Batal");
    btn_batal.add_css_class("btn-sekunder");
    let btn_simpan = gtk::Button::with_label("Simpan Skill");
    btn_simpan.add_css_class("btn-utama");
    foot.append(&btn_batal);
    foot.append(&btn_simpan);
    box_v.append(&foot);
    dlg.set_child(Some(&box_v));

    {
        let d = dlg.clone();
        btn_batal.connect_clicked(move |_| d.close());
    }
    {
        let ctx = konteks.clone();
        let d = dlg.clone();
        let od = on_done.clone();
        btn_simpan.connect_clicked(move |_| {
            let nama = e_nama.text().trim().to_string();
            let inst = buf_inst.text(&buf_inst.start_iter(), &buf_inst.end_iter(), false).trim().to_string();
            if nama.is_empty() || inst.is_empty() {
                return;
            }
            let mut semua = ctx.brankas.muat_daftar_skill();
            let baru = SkillKantor {
                id: draf.id.clone(),
                nama,
                kategori: kats.get(dd_kat.selected() as usize).copied().unwrap_or(KategoriSkill::Eksekusi),
                ringkasan: e_ringkas.text().trim().to_string(),
                instruksi: inst,
                target_peran: draf.target_peran,
                aktif: draf.aktif,
                bawaan: draf.bawaan,
            };
            if let Some(pos) = semua.iter().position(|s| s.id == baru.id) {
                semua[pos] = baru;
            } else {
                semua.push(baru);
            }
            let _ = ctx.brankas.simpan_daftar_skill(&semua);
            if let Some(f) = od.borrow().as_ref() {
                f();
            }
            d.close();
        });
    }
    dlg.present();
}
