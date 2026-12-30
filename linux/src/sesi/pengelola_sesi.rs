use std::cell::RefCell;
use std::collections::HashMap;
use std::rc::Rc;

use serde::Deserialize;
use webkit6::gio;
use webkit6::glib;
use webkit6::prelude::*;
use webkit6::{
    CookieAcceptPolicy, CookiePersistentStorage, LoadEvent, NetworkProxyMode,
    NetworkProxySettings, NetworkSession, Settings as WebSettings, UserContentInjectedFrames,
    UserContentManager, UserScript, UserScriptInjectionTime, WebView,
};

use crate::data::brankas::PenyimpanBrankas;
use crate::data::telemetri::ukur_telemetri_sistem;
use crate::inti::model::{
    AkunMuse, CatatanAutoApprove, InfoResourceMuse, JenisProxy, ModeAutoApprove, ModePeramban,
    StatusSesiAktif,
};
use crate::inti::pengurai::{
    apakah_origin_muse_dipercaya, buat_suffix_direktori, urai_cookie_mentah,
};
use crate::inti::fitur_muse::{apakah_akun_siap_video, deteksi_limit_video};
use crate::sesi::skrip_muse::{
    buat_skrip_auto_approve, SKRIP_BRIDGE_LINUX, SKRIP_CEK_SESI_DOKUMEN, SKRIP_DRIVER_CHAT_MUSE,
    SKRIP_EKSTRAK_RESOURCE, SKRIP_GUARD_COMPOSER_DAN_SCROLL, SKRIP_LINGKUNGAN_PROXY,
};

const USER_AGENT_DESKTOP: &str =
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.2 Safari/605.1.15";
const USER_AGENT_MOBILE: &str =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36";

#[derive(Debug, Deserialize)]
#[serde(rename_all = "camelCase")]
struct MetaMuseJs {
    #[serde(default)]
    id_vm: String,
    #[serde(default)]
    tipe_vm: String,
    #[serde(default)]
    status_vm: String,
    #[serde(default)]
    label_plan: String,
    #[serde(default)]
    nilai_kuota_plan: String,
    #[serde(default = "negatif_satu")]
    persen_kuota_mingguan: i32,
    #[serde(default)]
    info_reset: String,
    #[serde(default)]
    label_ekstra: String,
    #[serde(default)]
    info_ekstra: String,
    #[serde(default = "negatif_satu")]
    persen_kuota_ekstra: i32,
    #[serde(default)]
    total_token_ekstra: String,
    #[serde(default)]
    sisa_token_ekstra: String,
    #[serde(default)]
    status_auth: String,
    #[serde(default)]
    avatar_url: String,
    #[serde(default)]
    limit_video_aktif: bool,
    #[serde(default)]
    info_limit_video: String,
    #[serde(default)]
    jumlah_tugas_terjadwal: i32,
    #[serde(default)]
    daftar_konektor_terdeteksi: Vec<String>,
    #[serde(default)]
    izin_terdeteksi: String,
    #[serde(default)]
    interests_iklan_aktif: Option<bool>,
    #[serde(default)]
    media_terakhir_url: String,
}

fn negatif_satu() -> i32 {
    -1
}

#[derive(Debug, Deserialize)]
#[serde(rename_all = "camelCase")]
struct PesanBridgeJs {
    #[serde(default)]
    jenis: String,
    #[serde(default)]
    meta_json: String,
    #[serde(default)]
    avatar_data_url: String,
    #[serde(default)]
    request_id: String,
    #[serde(default)]
    sukses: bool,
    #[serde(default)]
    teks: String,
    #[serde(default)]
    galat: String,
}

#[derive(Debug, Deserialize)]
#[serde(rename_all = "camelCase")]
struct EntriLogAaJs {
    #[serde(default)]
    at: i64,
    #[serde(default)]
    label: String,
}

pub type CallbackChatKantor = Box<dyn FnOnce(bool, String, String) + 'static>;
pub type CallbackPerubahanUi = Rc<dyn Fn()>;

pub struct SesiWebAktif {
    pub akun: AkunMuse,
    pub session: NetworkSession,
    pub ucm: UserContentManager,
    pub web_view: WebView,
    pub window: gtk::Window,
    pub label_status: gtk::Label,
    pub progress_bar: gtk::ProgressBar,
    pub dibuka_pada_millis: i64,
}

pub struct PengelolaSesi {
    brankas: PenyimpanBrankas,
    sesi_map: RefCell<HashMap<String, SesiWebAktif>>,
    tunggu_chat_kantor: RefCell<HashMap<String, CallbackChatKantor>>,
    pendengar_perubahan: RefCell<Vec<CallbackPerubahanUi>>,
    indeks_rotasi_aa: RefCell<usize>,
    cookie_versi_terpasang: RefCell<HashMap<String, i64>>,
}

impl PengelolaSesi {
    pub fn baru(brankas: PenyimpanBrankas) -> Rc<Self> {
        let diri = Rc::new(Self {
            brankas,
            sesi_map: RefCell::new(HashMap::new()),
            tunggu_chat_kantor: RefCell::new(HashMap::new()),
            pendengar_perubahan: RefCell::new(Vec::new()),
            indeks_rotasi_aa: RefCell::new(0),
            cookie_versi_terpasang: RefCell::new(HashMap::new()),
        });
        Self::pasang_loop_latar(Rc::clone(&diri));
        diri
    }

    pub fn tambah_pendengar_perubahan(&self, cb: CallbackPerubahanUi) {
        self.pendengar_perubahan.borrow_mut().push(cb);
    }

    fn beritahu_perubahan(&self) {
        let daftar = self.pendengar_perubahan.borrow().clone();
        for cb in daftar {
            cb();
        }
    }

    pub fn status_semua_sesi(&self) -> HashMap<String, StatusSesiAktif> {
        let tele = ukur_telemetri_sistem();
        let jumlah_aktif = self.sesi_map.borrow().len().max(1) as f32;
        let rss_rata = ((tele.rss_aplikasi_mb - 28.0).max(0.0) / jumlah_aktif).max(0.0);

        self.sesi_map
            .borrow()
            .iter()
            .map(|(id, s)| {
                let st = StatusSesiAktif {
                    id_akun: id.clone(),
                    pid_web_process: std::process::id() as u64,
                    ram_rss_mb: rss_rata,
                    dibuka_pada_millis: s.dibuka_pada_millis,
                    jendela_terbuka: s.window.is_visible(),
                    url_terkini: s.web_view.uri().map(|u| u.to_string()).unwrap_or_default(),
                };
                (id.clone(), st)
            })
            .collect()
    }

    pub fn buka_jendela_akun(self: &Rc<Self>, id_akun: &str) -> Result<(), String> {
        let akun = self
            .brankas
            .muat_semua_akun()
            .into_iter()
            .find(|a| a.id == id_akun)
            .ok_or_else(|| "Akun tidak ditemukan di brankas.".to_string())?;

        self.pastikan_sesi_siap(&akun, true)?;
        let _ = self.brankas.tandai_dibuka(id_akun);

        if let Some(sesi) = self.sesi_map.borrow().get(id_akun) {
            sesi.window.present();
        }
        self.beritahu_perubahan();
        Ok(())
    }

    pub fn pastikan_sesi_siap(
        self: &Rc<Self>,
        akun: &AkunMuse,
        tampilkan_window: bool,
    ) -> Result<(), String> {
        let sudah_ada = self.sesi_map.borrow().contains_key(&akun.id);
        if sudah_ada {
            self.terapkan_pembaruan_sesi_berjalan(akun);
            return Ok(());
        }

        let suffix = buat_suffix_direktori(&akun.id);
        let data_dir = self.brankas.dir_sesi_web(&format!("{suffix}/data"));
        let cache_dir = self.brankas.dir_sesi_web(&format!("{suffix}/cache"));
        let cookie_db = self.brankas.dir_sesi_web(suffix.as_str()).join("cookies.sqlite");

        let session = NetworkSession::new(data_dir.to_str(), cache_dir.to_str());
        if let Some(cm) = session.cookie_manager() {
            if let Some(path_str) = cookie_db.to_str() {
                cm.set_persistent_storage(path_str, CookiePersistentStorage::Sqlite);
            }
            cm.set_accept_policy(CookieAcceptPolicy::Always);
        }

        terapkan_proxy_ke_session(&session, &akun.proxy);

        let ucm = UserContentManager::new();
        ucm.add_script(&UserScript::new(
            SKRIP_BRIDGE_LINUX,
            UserContentInjectedFrames::TopFrame,
            UserScriptInjectionTime::Start,
            &[],
            &[],
        ));
        ucm.add_script(&UserScript::new(
            SKRIP_CEK_SESI_DOKUMEN,
            UserContentInjectedFrames::AllFrames,
            UserScriptInjectionTime::Start,
            &[],
            &[],
        ));
        ucm.add_script(&UserScript::new(
            &buat_skrip_auto_approve(akun.mode_auto_approve),
            UserContentInjectedFrames::TopFrame,
            UserScriptInjectionTime::Start,
            &[],
            &[],
        ));
        ucm.add_script(&UserScript::new(
            SKRIP_GUARD_COMPOSER_DAN_SCROLL,
            UserContentInjectedFrames::TopFrame,
            UserScriptInjectionTime::Start,
            &[],
            &[],
        ));
        if akun.proxy.aktif() {
            ucm.add_script(&UserScript::new(
                SKRIP_LINGKUNGAN_PROXY,
                UserContentInjectedFrames::AllFrames,
                UserScriptInjectionTime::Start,
                &[],
                &[],
            ));
        }

        let _ = ucm.register_script_message_handler("museBridge", None);
        let diri_bridge = Rc::clone(self);
        let id_akun_bridge = akun.id.clone();
        ucm.connect_script_message_received(Some("museBridge"), move |_, val| {
            let teks = val.to_str().to_string();
            diri_bridge.tangani_pesan_js(&id_akun_bridge, &teks);
        });

        let settings = WebSettings::new();
        settings.set_enable_javascript(true);
        settings.set_user_agent(Some(match akun.mode_peramban {
            ModePeramban::Desktop => USER_AGENT_DESKTOP,
            ModePeramban::Mobile => USER_AGENT_MOBILE,
        }));

        let web_view = WebView::builder()
            .network_session(&session)
            .user_content_manager(&ucm)
            .settings(&settings)
            .build();
        web_view.set_hexpand(true);
        web_view.set_vexpand(true);

        if let Some(cm) = session.cookie_manager() {
            let wv_muat = web_view.clone();
            let url_muat = akun.url_awal.clone();
            self.cookie_versi_terpasang
                .borrow_mut()
                .insert(akun.id.clone(), akun.cookie_sesi_versi);
            impor_cookie_ke_manager(&cm, akun, Some(Box::new(move || {
                wv_muat.load_uri(&url_muat);
            })));
        } else {
            web_view.load_uri(&akun.url_awal);
        }

        let (window, label_status, progress_bar) =
            self.bangun_window_peramban(akun, &web_view);

        let wv_weak = web_view.downgrade();
        let label_weak = label_status.downgrade();
        let prog_weak = progress_bar.downgrade();
        let id_load = akun.id.clone();
        let brankas_load = self.brankas.clone();
        let diri_load = Rc::clone(self);

        web_view.connect_load_changed(move |wv, ev| {
            if let Some(pb) = prog_weak.upgrade() {
                match ev {
                    LoadEvent::Started => {
                        pb.set_visible(true);
                        pb.set_fraction(0.2);
                    }
                    LoadEvent::Committed => {
                        pb.set_fraction(0.65);
                    }
                    LoadEvent::Finished => {
                        pb.set_visible(false);
                        let url_opt = wv.uri().map(|u| u.to_string());
                        if let Some(lbl) = label_weak.upgrade() {
                            if let Some(ref u) = url_opt {
                                lbl.set_text(u);
                            }
                        }
                        if apakah_origin_muse_dipercaya(url_opt.as_deref()) {
                            if let Some(ref u) = url_opt {
                                brankas_load.simpan_url_terakhir_muse(&id_load, u);
                            }
                            let mode_saat_ini = brankas_load
                                .muat_semua_akun()
                                .into_iter()
                                .find(|a| a.id == id_load)
                                .map(|a| a.mode_auto_approve)
                                .unwrap_or(ModeAutoApprove::Mati);
                            wv.evaluate_javascript(SKRIP_BRIDGE_LINUX, None, None, None::<&gio::Cancellable>, |_| {});
                            wv.evaluate_javascript(SKRIP_EKSTRAK_RESOURCE, None, None, None::<&gio::Cancellable>, |_| {});
                            wv.evaluate_javascript(
                                &buat_skrip_auto_approve(mode_saat_ini),
                                None,
                                None,
                                None::<&gio::Cancellable>,
                                |_| {},
                            );
                        }
                        diri_load.beritahu_perubahan();
                    }
                    _ => {}
                }
            }
        });

        let wv_popup = wv_weak.clone();
        web_view.connect_create(move |_, nav| {
            if let Some(req) = nav.request() {
                if let Some(uri) = req.uri() {
                    if let Some(wv) = wv_popup.upgrade() {
                        wv.load_uri(&uri);
                    }
                }
            }
            None
        });

        if tampilkan_window {
            window.present();
        } else {
            window.set_visible(false);
        }

        self.sesi_map.borrow_mut().insert(
            akun.id.clone(),
            SesiWebAktif {
                akun: akun.clone(),
                session,
                ucm,
                web_view,
                window,
                label_status,
                progress_bar,
                dibuka_pada_millis: chrono::Utc::now().timestamp_millis(),
            },
        );
        self.beritahu_perubahan();
        Ok(())
    }

    fn terapkan_pembaruan_sesi_berjalan(&self, akun: &AkunMuse) {
        let mut peta = self.sesi_map.borrow_mut();
        if let Some(sesi) = peta.get_mut(&akun.id) {
            terapkan_proxy_ke_session(&sesi.session, &akun.proxy);
            let lama_ver = self
                .cookie_versi_terpasang
                .borrow()
                .get(&akun.id)
                .copied()
                .unwrap_or(0);
            if !akun.cookie_sesi_mentah.trim().is_empty() && akun.cookie_sesi_versi > lama_ver {
                if let Some(cm) = sesi.session.cookie_manager() {
                    impor_cookie_ke_manager(&cm, akun, None);
                }
                self.cookie_versi_terpasang
                    .borrow_mut()
                    .insert(akun.id.clone(), akun.cookie_sesi_versi);
                sesi.web_view.load_uri(&akun.url_awal);
            }
            let aktif = akun.mode_auto_approve != ModeAutoApprove::Mati;
            let penuh = akun.mode_auto_approve == ModeAutoApprove::Penuh;
            let js = format!(
                "window.__museAutoApprove={aktif};window.__museAutoApproveFull={penuh};"
            );
            sesi.web_view
                .evaluate_javascript(&js, None, None, None::<&gio::Cancellable>, |_| {});
            sesi.akun = akun.clone();
        }
    }

    fn bangun_window_peramban(
        self: &Rc<Self>,
        akun: &AkunMuse,
        web_view: &WebView,
    ) -> (gtk::Window, gtk::Label, gtk::ProgressBar) {
        let win = gtk::Window::builder()
            .title(&format!("SkyMuse - {} ({})", akun.alias, akun.proxy.ringkasan()))
            .default_width(1240)
            .default_height(820)
            .build();
        win.set_hide_on_close(true);

        let root = gtk::Box::new(gtk::Orientation::Vertical, 0);

        let bar = gtk::Box::new(gtk::Orientation::Horizontal, 8);
        bar.add_css_class("manga-browser-bar");
        bar.set_margin_start(10);
        bar.set_margin_end(10);
        bar.set_margin_top(8);
        bar.set_margin_bottom(8);

        let badge_akun = gtk::Label::new(Some(&format!(
            "{} | {}",
            akun.alias,
            akun.proxy.ringkasan()
        )));
        badge_akun.add_css_class("manga-tag-gelap");
        bar.append(&badge_akun);

        let lbl_url = gtk::Label::new(Some(&akun.url_awal));
        lbl_url.set_hexpand(true);
        lbl_url.set_xalign(0.0);
        lbl_url.set_ellipsize(gtk::pango::EllipsizeMode::End);
        lbl_url.add_css_class("teks-sekunder");
        bar.append(&lbl_url);

        let btn_mundur = gtk::Button::with_label("Mundur");
        let wv_b = web_view.downgrade();
        btn_mundur.connect_clicked(move |_| {
            if let Some(wv) = wv_b.upgrade() {
                if wv.can_go_back() {
                    wv.go_back();
                }
            }
        });
        bar.append(&btn_mundur);

        let btn_reload = gtk::Button::with_label("Muat Ulang");
        let wv_r = web_view.downgrade();
        btn_reload.connect_clicked(move |_| {
            if let Some(wv) = wv_r.upgrade() {
                wv.reload();
            }
        });
        bar.append(&btn_reload);

        let btn_ua = gtk::Button::with_label(akun.mode_peramban.label());
        let wv_u = web_view.downgrade();
        let desktop_flag = Rc::new(RefCell::new(akun.mode_peramban == ModePeramban::Desktop));
        let btn_ua_ref = btn_ua.clone();
        btn_ua.connect_clicked(move |_| {
            let mut is_desk = desktop_flag.borrow_mut();
            *is_desk = !*is_desk;
            btn_ua_ref.set_label(if *is_desk { "Desktop" } else { "Mobile" });
            if let Some(wv) = wv_u.upgrade() {
                if let Some(st) = WebViewExt::settings(&wv) {
                    st.set_user_agent(Some(if *is_desk {
                        USER_AGENT_DESKTOP
                    } else {
                        USER_AGENT_MOBILE
                    }));
                }
                wv.reload();
            }
        });
        bar.append(&btn_ua);

        let btn_tidur = gtk::Button::with_label("Tidurkan Sesi");
        btn_tidur.add_css_class("manga-btn-bahaya");
        let diri_t = Rc::clone(self);
        let id_t = akun.id.clone();
        btn_tidur.connect_clicked(move |_| {
            diri_t.tidurkan_sesi(&id_t);
        });
        bar.append(&btn_tidur);

        let prog = gtk::ProgressBar::new();
        prog.set_visible(false);

        root.append(&bar);
        root.append(&prog);
        root.append(web_view);
        win.set_child(Some(&root));

        let diri_vis = Rc::clone(self);
        win.connect_hide(move |_| {
            diri_vis.beritahu_perubahan();
        });

        (win, lbl_url, prog)
    }

    pub fn tidurkan_sesi(&self, id_akun: &str) {
        if let Some(sesi) = self.sesi_map.borrow_mut().remove(id_akun) {
            sesi.window.set_hide_on_close(false);
            sesi.window.close();
            sesi.window.destroy();
        }
        self.beritahu_perubahan();
    }

    pub fn tidurkan_semua(&self) -> usize {
        let semua_id: Vec<String> = self.sesi_map.borrow().keys().cloned().collect();
        let jumlah = semua_id.len();
        for id in semua_id {
            if let Some(sesi) = self.sesi_map.borrow_mut().remove(&id) {
                sesi.window.set_hide_on_close(false);
                sesi.window.close();
                sesi.window.destroy();
            }
        }
        self.beritahu_perubahan();
        jumlah
    }

    pub fn reset_cookie_akun(&self, id_akun: &str) -> Result<(), String> {
        self.tidurkan_sesi(id_akun);
        self.cookie_versi_terpasang.borrow_mut().remove(id_akun);
        let suffix = buat_suffix_direktori(id_akun);
        self.brankas.hapus_dir_sesi_web(&suffix)?;
        self.beritahu_perubahan();
        Ok(())
    }

    pub fn daftar_akun_terkini_url_origin_terpercaya(&self, id_akun: &str) -> bool {
        self.sesi_map
            .borrow()
            .get(id_akun)
            .and_then(|s| s.web_view.uri())
            .is_some_and(|u| apakah_origin_muse_dipercaya(Some(&u)))
    }

    pub fn kirim_chat_kantor(
        self: &Rc<Self>,
        akun: &AkunMuse,
        req_id: &str,
        prompt: &str,
        callback: CallbackChatKantor,
    ) {
        self.tunggu_chat_kantor
            .borrow_mut()
            .insert(req_id.to_string(), callback);

        if let Err(e) = self.pastikan_sesi_siap(akun, false) {
            if let Some(cb) = self.tunggu_chat_kantor.borrow_mut().remove(req_id) {
                cb(false, String::new(), e);
            }
            return;
        }

        let diri = Rc::clone(self);
        let id_akun = akun.id.clone();
        let req = req_id.to_string();
        let prompt_str = prompt.to_string();
        let auto_approve = akun.mode_auto_approve != ModeAutoApprove::Mati;
        let mode_aa = akun.mode_auto_approve;

        glib::MainContext::default().spawn_local(async move {
            let mut siap = false;
            for _ in 0..50 {
                let cek = {
                    let peta = diri.sesi_map.borrow();
                    peta.get(&id_akun).map(|s| {
                        let url = s.web_view.uri().map(|u| u.to_string());
                        let muat = s.web_view.is_loading();
                        apakah_origin_muse_dipercaya(url.as_deref()) && !muat
                    })
                };
                if cek == Some(true) {
                    siap = true;
                    break;
                }
                glib::timeout_future(std::time::Duration::from_millis(500)).await;
            }

            if !siap {
                if let Some(cb) = diri.tunggu_chat_kantor.borrow_mut().remove(&req) {
                    cb(
                        false,
                        String::new(),
                        "Halaman muse.ai pada sesi akun belum terbuka atau masih login.".to_string(),
                    );
                }
                return;
            }

            let wv_opt = diri.sesi_map.borrow().get(&id_akun).map(|s| s.web_view.clone());
            let Some(wv) = wv_opt else {
                if let Some(cb) = diri.tunggu_chat_kantor.borrow_mut().remove(&req) {
                    cb(false, String::new(), "WebView sesi tertutup.".to_string());
                }
                return;
            };

            wv.evaluate_javascript(SKRIP_BRIDGE_LINUX, None, None, None::<&gio::Cancellable>, |_| {});
            wv.evaluate_javascript(SKRIP_DRIVER_CHAT_MUSE, None, None, None::<&gio::Cancellable>, |_| {});
            if auto_approve {
                wv.evaluate_javascript(
                    &buat_skrip_auto_approve(mode_aa),
                    None,
                    None,
                    None::<&gio::Cancellable>,
                    |_| {},
                );
            }

            let req_q = serde_json::to_string(&req).unwrap_or_else(|_| "\"\"".to_string());
            let prompt_q = serde_json::to_string(&prompt_str).unwrap_or_else(|_| "\"\"".to_string());
            let js_panggil = format!(
                "(function(){{ if(typeof window.__museKantorKirimDanPantau==='function'){{ window.__museKantorKirimDanPantau({req_q},{prompt_q},{auto_approve}); }} else if(window.MuseUnduhBridge){{ window.MuseUnduhBridge.hasilChatKantor({req_q},false,'','Driver chat belum siap.'); }} }})();"
            );
            wv.evaluate_javascript(&js_panggil, None, None, None::<&gio::Cancellable>, |_| {});

            let diri_to = Rc::clone(&diri);
            let req_to = req.clone();
            glib::timeout_add_local_once(std::time::Duration::from_secs(190), move || {
                if let Some(cb) = diri_to.tunggu_chat_kantor.borrow_mut().remove(&req_to) {
                    cb(
                        false,
                        String::new(),
                        "Timeout menunggu respons Muse (190 detik).".to_string(),
                    );
                }
            });
        });
    }

    pub fn batalkan_chat_kantor(&self, req_id: &str) {
        self.tunggu_chat_kantor.borrow_mut().remove(req_id);
    }

    pub fn sinkronkan_kuota_semua(self: &Rc<Self>) -> (usize, usize) {
        let semua = self.brankas.muat_semua_akun();
        let resource_lama = self.brankas.muat_semua_resource();
        let target: Vec<AkunMuse> = semua
            .into_iter()
            .filter(|a| {
                self.sesi_map.borrow().contains_key(&a.id)
                    || resource_lama.contains_key(&a.id)
                    || !a.cookie_sesi_mentah.trim().is_empty()
                    || a.jumlah_dibuka > 0
            })
            .collect();
        let total = target.len();
        let mut siap_count = 0;
        for akun in target {
            if self.pastikan_sesi_siap(&akun, false).is_ok() {
                siap_count += 1;
                if let Some(s) = self.sesi_map.borrow().get(&akun.id) {
                    s.web_view.evaluate_javascript(
                        "(function(){try{if(window.__museVerifySession)window.__museVerifySession(true);if(window.__museRefreshBackendQuota)window.__museRefreshBackendQuota(true);if(window.__museKirimSync)window.__museKirimSync();}catch(_){}})();",
                        None,
                        None,
                        None::<&gio::Cancellable>,
                        |_| {},
                    );
                }
            }
        }
        (siap_count, total)
    }

    fn tangani_pesan_js(self: &Rc<Self>, id_akun: &str, payload: &str) {
        let Ok(msg) = serde_json::from_str::<PesanBridgeJs>(payload) else {
            return;
        };
        match msg.jenis.as_str() {
            "resource" => {
                if !self.daftar_akun_terkini_url_origin_terpercaya(id_akun) {
                    return;
                }
                if let Ok(meta) = serde_json::from_str::<MetaMuseJs>(&msg.meta_json) {
                    let avatar_opt = if msg.avatar_data_url.trim().is_empty() {
                        None
                    } else {
                        Some(msg.avatar_data_url.as_str())
                    };
                    let avatar_url = meta.avatar_url.clone();
                    let limit_deteksi = if meta.limit_video_aktif {
                        Some(meta.info_limit_video.clone())
                    } else {
                        deteksi_limit_video(&meta.info_ekstra)
                    };
                    let info = InfoResourceMuse {
                        id_akun: id_akun.to_string(),
                        id_vm: meta.id_vm,
                        tipe_vm: meta.tipe_vm,
                        status_vm: meta.status_vm,
                        label_plan: meta.label_plan,
                        nilai_kuota_plan: meta.nilai_kuota_plan,
                        persen_kuota_mingguan: meta.persen_kuota_mingguan,
                        info_reset: meta.info_reset,
                        label_ekstra: meta.label_ekstra,
                        info_ekstra: meta.info_ekstra,
                        persen_kuota_ekstra: meta.persen_kuota_ekstra,
                        total_token_ekstra: meta.total_token_ekstra,
                        sisa_token_ekstra: meta.sisa_token_ekstra,
                        status_auth: meta.status_auth,
                        path_avatar_lokal: String::new(),
                        sinkron_pada_millis: chrono::Utc::now().timestamp_millis(),
                        limit_video_aktif: limit_deteksi.is_some(),
                        info_limit_video: limit_deteksi.unwrap_or_default(),
                        reset_limit_video_millis: 0,
                        jumlah_tugas_terjadwal: meta.jumlah_tugas_terjadwal,
                        daftar_konektor_terdeteksi: meta.daftar_konektor_terdeteksi,
                        izin_terdeteksi: meta.izin_terdeteksi,
                        interests_iklan_aktif: meta.interests_iklan_aktif,
                        media_terakhir_url: meta.media_terakhir_url,
                    };
                    self.brankas.simpan_resource(info, avatar_opt);
                    if avatar_opt.is_none()
                        && (avatar_url.starts_with("https://") || avatar_url.starts_with("http://"))
                    {
                        self.unduh_avatar_fallback_latar(id_akun, &avatar_url);
                    }
                    self.beritahu_perubahan();
                }
            }
            "chatKantor" => {
                if let Some(cb) = self.tunggu_chat_kantor.borrow_mut().remove(&msg.request_id) {
                    cb(msg.sukses, msg.teks, msg.galat);
                }
            }
            _ => {}
        }
    }

    pub fn buka_akun_siap_video(self: &Rc<Self>) -> Result<AkunMuse, String> {
        let semua = self.brankas.muat_semua_akun();
        let peta = self.brankas.muat_semua_resource();
        let kandidat = semua
            .into_iter()
            .find(|a| apakah_akun_siap_video(peta.get(&a.id)))
            .ok_or_else(|| "Tidak ada akun yang siap video (semua kena limit atau logout).".to_string())?;
        self.buka_jendela_akun(&kandidat.id)?;
        Ok(kandidat)
    }

    fn unduh_avatar_fallback_latar(self: &Rc<Self>, id_akun: &str, url_avatar: &str) {
        let proxy = self
            .brankas
            .muat_semua_akun()
            .into_iter()
            .find(|a| a.id == id_akun)
            .map(|a| a.proxy)
            .unwrap_or_default();
        let url_str = url_avatar.to_string();
        let id_str = id_akun.to_string();
        let (tx, rx) = std::sync::mpsc::channel();
        std::thread::spawn(move || {
            let bytes = crate::data::jaringan::unduh_byte_avatar(&url_str, &proxy);
            let _ = tx.send(bytes);
        });
        let diri = Rc::clone(self);
        glib::timeout_add_local(std::time::Duration::from_millis(80), move || match rx.try_recv() {
            Ok(Some(bytes)) => {
                if diri.brankas.simpan_avatar_bytes(&id_str, &bytes).is_some() {
                    diri.beritahu_perubahan();
                }
                glib::ControlFlow::Break
            }
            Ok(None) | Err(std::sync::mpsc::TryRecvError::Disconnected) => {
                glib::ControlFlow::Break
            }
            Err(std::sync::mpsc::TryRecvError::Empty) => glib::ControlFlow::Continue,
        });
    }

    fn pasang_loop_latar(diri: Rc<Self>) {
        let tick = Rc::new(RefCell::new(0u64));
        glib::timeout_add_local(std::time::Duration::from_secs(5), move || {
            let mut n = tick.borrow_mut();
            *n += 1;

            let peng = diri.brankas.muat_pengaturan();
            if peng.auto_approve_latar_aktif {
                let kandidat: Vec<AkunMuse> = diri
                    .brankas
                    .muat_semua_akun()
                    .into_iter()
                    .filter(|a| a.mode_auto_approve != ModeAutoApprove::Mati)
                    .collect();
                if !kandidat.is_empty() {
                    let rot = *diri.indeks_rotasi_aa.borrow();
                    let ambil = kandidat.len().min(3);
                    for off in 0..ambil {
                        let ak = &kandidat[(rot + off) % kandidat.len()];
                        if diri.pastikan_sesi_siap(ak, false).is_ok() {
                            diri.jalankan_scan_aa_untuk_akun(ak);
                        }
                    }
                    if *n % 12 == 0 && kandidat.len() > 3 {
                        *diri.indeks_rotasi_aa.borrow_mut() += 3;
                    }
                }
            }

            let semua_akun = diri.brankas.muat_semua_akun();
            let sesi_ids: Vec<String> = diri.sesi_map.borrow().keys().cloned().collect();
            for id in sesi_ids {
                if let Some(ak) = semua_akun.iter().find(|a| a.id == id) {
                    if ak.mode_auto_approve != ModeAutoApprove::Mati {
                        diri.jalankan_scan_aa_untuk_akun(ak);
                    }
                }
            }
            glib::ControlFlow::Continue
        });
    }

    fn jalankan_scan_aa_untuk_akun(self: &Rc<Self>, akun: &AkunMuse) {
        let Some(sesi) = self.sesi_map.borrow().get(&akun.id).map(|s| {
            (
                s.web_view.clone(),
                !s.window.is_visible(),
                s.web_view.uri().map(|u| u.to_string()),
            )
        }) else {
            return;
        };
        let (wv, tersembunyi, url_opt) = sesi;
        if !apakah_origin_muse_dipercaya(url_opt.as_deref()) {
            return;
        }
        let aktif = akun.mode_auto_approve != ModeAutoApprove::Mati;
        let penuh = akun.mode_auto_approve == ModeAutoApprove::Penuh;
        let last_chat = self.brankas.ambil_url_terakhir_muse(&akun.id);
        let last_q = serde_json::to_string(&last_chat).unwrap_or_else(|_| "\"\"".to_string());
        let skrip_aa = buat_skrip_auto_approve(akun.mode_auto_approve);
        let js = format!(
            "{skrip_aa}\nwindow.__museAutoApprove={aktif};window.__museAutoApproveFull={penuh};window.__museAutoApproveHidden={tersembunyi};window.__museAutoApproveLastChatUrl={last_q};if(typeof window.__museScanAutoApprove==='function')window.__museScanAutoApprove();JSON.stringify(typeof window.__museAutoApproveDrainLog==='function'?window.__museAutoApproveDrainLog():[]);"
        );

        let brankas = self.brankas.clone();
        let id_ak = akun.id.clone();
        let alias_ak = akun.alias.clone();
        let label_mode = akun.mode_auto_approve.label().to_string();
        let diri = Rc::clone(self);

        wv.evaluate_javascript(&js, None, None, None::<&gio::Cancellable>, move |res| {
            if let Ok(val) = res {
                let raw = val.to_str().to_string();
                if let Ok(entri_list) = serde_json::from_str::<Vec<EntriLogAaJs>>(&raw) {
                    if !entri_list.is_empty() {
                        let catatan: Vec<CatatanAutoApprove> = entri_list
                            .into_iter()
                            .filter(|e| !e.label.trim().is_empty())
                            .map(|e| CatatanAutoApprove {
                                id_akun: id_ak.clone(),
                                nama_akun: alias_ak.clone(),
                                label_tombol: format!("{} ({label_mode})", e.label.trim()),
                                waktu_millis: if e.at > 0 {
                                    e.at
                                } else {
                                    chrono::Utc::now().timestamp_millis()
                                },
                            })
                            .collect();
                        if !catatan.is_empty() {
                            brankas.tambah_log_auto_approve(catatan);
                            diri.beritahu_perubahan();
                        }
                    }
                }
            }
        });
    }
}

fn terapkan_proxy_ke_session(session: &NetworkSession, proxy: &crate::inti::model::KonfigurasiProxy) {
    if !proxy.aktif() {
        session.set_proxy_settings(NetworkProxyMode::Default, None);
        return;
    }
    let skema = match proxy.jenis {
        JenisProxy::Http => "http",
        JenisProxy::Socks5 => "socks5",
        JenisProxy::TanpaProxy => {
            session.set_proxy_settings(NetworkProxyMode::Default, None);
            return;
        }
    };
    let uri = if !proxy.nama_pengguna.trim().is_empty() {
        format!(
            "{skema}://{}:{}@{}:{}",
            proxy.nama_pengguna.trim(),
            proxy.kata_sandi,
            proxy.host.trim(),
            proxy.port
        )
    } else {
        format!("{skema}://{}:{}", proxy.host.trim(), proxy.port)
    };
    let settings = NetworkProxySettings::new(Some(&uri), &[]);
    session.set_proxy_settings(NetworkProxyMode::Custom, Some(&settings));
}

fn impor_cookie_ke_manager(
    cm: &webkit6::CookieManager,
    akun: &AkunMuse,
    on_selesai: Option<Box<dyn FnOnce() + 'static>>,
) {
    let daftar = urai_cookie_mentah(&akun.cookie_sesi_mentah);
    let now = chrono::Utc::now().timestamp();
    let mut cookies_valid = Vec::new();
    for item in daftar {
        if let Some(exp) = item.kedaluwarsa_detik {
            if exp > 0 && exp <= now {
                continue;
            }
        }
        let max_age = item
            .kedaluwarsa_detik
            .map(|e| (e - now).clamp(60, i32::MAX as i64) as i32)
            .unwrap_or(60 * 60 * 24 * 30);
        let domain = if item.domain.trim().is_empty() {
            ".muse.ai".to_string()
        } else {
            item.domain
        };
        let jalur = if item.jalur.trim().is_empty() {
            "/".to_string()
        } else {
            item.jalur
        };
        let mut cookie = webkit6::soup::Cookie::new(&item.nama, &item.nilai, &domain, &jalur, max_age);
        cookie.set_secure(item.aman);
        cookie.set_http_only(item.http_only);
        cookies_valid.push(cookie);
    }

    if cookies_valid.is_empty() {
        if let Some(cb) = on_selesai {
            cb();
        }
        return;
    }

    let sisa = Rc::new(RefCell::new(cookies_valid.len()));
    let cb_slot = Rc::new(RefCell::new(on_selesai));
    for cookie in cookies_valid {
        let sisa_c = sisa.clone();
        let cb_c = cb_slot.clone();
        cm.add_cookie(&cookie, None::<&gio::Cancellable>, move |_| {
            let mut n = sisa_c.borrow_mut();
            *n = n.saturating_sub(1);
            if *n == 0 {
                if let Some(cb) = cb_c.borrow_mut().take() {
                    cb();
                }
            }
        });
    }
}
