use std::cell::RefCell;
use std::collections::{HashMap, VecDeque};
use std::future::Future;
use std::pin::Pin;
use std::rc::Rc;
use std::sync::{Arc, Mutex};
use std::task::{Context, Poll, Waker};

use uuid::Uuid;
use webkit6::glib;

use crate::data::brankas::PenyimpanBrankas;
use crate::data::jaringan;
use crate::inti::fitur_muse::{ekstrak_url_media_dari_teks, pilih_akun_handoff_kuota};
use crate::inti::kantor_prompt::{
    bangun_prompt_diskusi_peserta, bangun_prompt_lanjutan_boss, bangun_prompt_obrolan_antar_peran,
    bangun_prompt_pekerja, bangun_prompt_perencanaan_mandor, bangun_prompt_ringkasan_mandor,
    bangun_prompt_sintesis_mandor, bersihkan_teks_balasan, urai_tugas_delegasi, PesertaKantorInfo,
    SkillKantorRingkas, TranskripRingkas,
};
use crate::inti::model::{
    AkunMuse, MisiKantor, ModeKantor, PeranKantor, PesanKantor, StatusMisiKantor, TipePesanKantor,
};
use crate::sesi::pengelola_sesi::PengelolaSesi;

struct NegaraSinyal<T> {
    nilai: Option<T>,
    waker: Option<Waker>,
}

struct SinyalSatuKali<T>(Arc<Mutex<NegaraSinyal<T>>>);

impl<T> SinyalSatuKali<T> {
    fn baru() -> (Self, Arc<Mutex<NegaraSinyal<T>>>) {
        let inner = Arc::new(Mutex::new(NegaraSinyal {
            nilai: None,
            waker: None,
        }));
        (Self(Arc::clone(&inner)), inner)
    }

    fn selesaikan(inner: &Arc<Mutex<NegaraSinyal<T>>>, nilai: T) {
        if let Ok(mut g) = inner.lock() {
            g.nilai = Some(nilai);
            if let Some(w) = g.waker.take() {
                w.wake();
            }
        }
    }
}

impl<T> Future for SinyalSatuKali<T> {
    type Output = T;
    fn poll(self: Pin<&mut Self>, cx: &mut Context<'_>) -> Poll<Self::Output> {
        let mut g = self.0.lock().expect("mutex sinyal");
        if let Some(v) = g.nilai.take() {
            Poll::Ready(v)
        } else {
            g.waker = Some(cx.waker().clone());
            Poll::Pending
        }
    }
}

pub type CallbackMisi = Rc<dyn Fn()>;

pub struct PengelolaKantor {
    brankas: PenyimpanBrankas,
    pengelola_sesi: Rc<PengelolaSesi>,
    misi_aktif: RefCell<Option<MisiKantor>>,
    riwayat_misi: RefCell<Vec<MisiKantor>>,
    token_misi_aktif: RefCell<u64>,
    pesan_sisipan_boss: RefCell<VecDeque<PesanKantor>>,
    pendengar: RefCell<Vec<CallbackMisi>>,
}

impl PengelolaKantor {
    pub fn baru(brankas: PenyimpanBrankas, pengelola_sesi: Rc<PengelolaSesi>) -> Rc<Self> {
        let riwayat = brankas.muat_riwayat_misi();
        let awal = riwayat.first().cloned();
        Rc::new(Self {
            brankas,
            pengelola_sesi,
            misi_aktif: RefCell::new(awal),
            riwayat_misi: RefCell::new(riwayat),
            token_misi_aktif: RefCell::new(0),
            pesan_sisipan_boss: RefCell::new(VecDeque::new()),
            pendengar: RefCell::new(Vec::new()),
        })
    }

    pub fn tambah_pendengar(&self, cb: CallbackMisi) {
        self.pendengar.borrow_mut().push(cb);
    }

    fn beritahu(&self) {
        *self.riwayat_misi.borrow_mut() = self.brankas.muat_riwayat_misi();
        let list = self.pendengar.borrow().clone();
        for cb in list {
            cb();
        }
    }

    pub fn misi_sekarang(&self) -> Option<MisiKantor> {
        self.misi_aktif.borrow().clone()
    }

    pub fn daftar_riwayat(&self) -> Vec<MisiKantor> {
        self.riwayat_misi.borrow().clone()
    }

    pub fn pilih_misi_riwayat(&self, misi: MisiKantor) {
        if self
            .misi_aktif
            .borrow()
            .as_ref()
            .is_some_and(|m| m.status == StatusMisiKantor::Berjalan)
        {
            return;
        }
        *self.misi_aktif.borrow_mut() = Some(misi);
        self.beritahu();
    }

    pub fn hapus_misi(&self, id_misi: &str) {
        if self
            .misi_aktif
            .borrow()
            .as_ref()
            .is_some_and(|m| m.id == id_misi && m.status == StatusMisiKantor::Berjalan)
        {
            return;
        }
        self.brankas.hapus_misi(id_misi);
        if self
            .misi_aktif
            .borrow()
            .as_ref()
            .is_some_and(|m| m.id == id_misi)
        {
            *self.misi_aktif.borrow_mut() = None;
        }
        self.beritahu();
    }

    pub fn hentikan_misi(&self) {
        *self.token_misi_aktif.borrow_mut() += 1;
        let nama_boss = self.brankas.muat_pengaturan().nama_pemberi_misi;
        let mut opt = self.misi_aktif.borrow_mut();
        if let Some(m) = opt.as_mut() {
            if m.status == StatusMisiKantor::Berjalan {
                m.status = StatusMisiKantor::Dibatalkan;
                m.langkah_sekarang = format!("Dihentikan oleh {nama_boss}");
                m.selesai_pada_millis = chrono::Utc::now().timestamp_millis();
                self.brankas.simpan_misi(m.clone());
            }
        }
        drop(opt);
        self.pesan_sisipan_boss.borrow_mut().clear();
        self.beritahu();
    }

    pub fn mulai_misi(
        self: &Rc<Self>,
        brief: &str,
        mode: ModeKantor,
        jumlah_ronde: i32,
        maks_konkuren: usize,
        id_mandor: &str,
        daftar_id_peserta: &[String],
        peta_peran_override: &HashMap<String, PeranKantor>,
    ) -> Result<MisiKantor, String> {
        if self
            .misi_aktif
            .borrow()
            .as_ref()
            .is_some_and(|m| m.status == StatusMisiKantor::Berjalan)
        {
            return Err("Masih ada sesi Kantor yang sedang berjalan.".to_string());
        }
        let brief_bersih = brief.trim();
        if brief_bersih.is_empty() {
            return Err("Brief tugas tidak boleh kosong.".to_string());
        }

        let semua_akun = self.brankas.muat_semua_akun();
        let peta_akun: HashMap<String, AkunMuse> =
            semua_akun.into_iter().map(|a| (a.id.clone(), a)).collect();
        let mandor_akun = peta_akun
            .get(id_mandor)
            .cloned()
            .ok_or_else(|| "Pilih akun Mandor terlebih dahulu.".to_string())?;

        let mut peserta_unik = Vec::new();
        for id in daftar_id_peserta {
            if let Some(ak) = peta_akun.get(id) {
                if !peserta_unik.iter().any(|x: &AkunMuse| x.id == ak.id) {
                    peserta_unik.push(ak.clone());
                }
            }
        }
        if peserta_unik.is_empty() {
            return Err("Pilih minimal 1 akun untuk bergabung di ruang Kantor.".to_string());
        }

        let skill_aktif: Vec<_> = self
            .brankas
            .muat_daftar_skill()
            .into_iter()
            .filter(|s| s.aktif)
            .collect();
        if skill_aktif.is_empty() {
            return Err("Aturan wajib: aktifkan minimal 1 Skill di Skills Library.".to_string());
        }
        let daftar_skill_ringkas: Vec<SkillKantorRingkas> = skill_aktif
            .iter()
            .map(|s| SkillKantorRingkas {
                nama: s.nama.clone(),
                kategori: s.kategori,
                aturan_wajib: s.instruksi.clone(),
                target_peran: s.target_peran,
            })
            .collect();

        let ronde_aman = if jumlah_ronde <= 0 {
            0
        } else {
            jumlah_ronde.clamp(1, 3)
        };
        let nama_boss = self.brankas.muat_pengaturan().nama_pemberi_misi;
        let id_misi = Uuid::new_v4().to_string();
        let judul: String = brief_bersih
            .lines()
            .next()
            .unwrap_or("Misi Kantor")
            .trim()
            .chars()
            .take(48)
            .collect();
        let sekarang = chrono::Utc::now().timestamp_millis();

        let pesan_boss = PesanKantor {
            id: Uuid::new_v4().to_string(),
            id_misi: id_misi.clone(),
            pengirim_id: "boss".to_string(),
            pengirim_alias: nama_boss,
            peran: PeranKantor::Umum,
            isi: brief_bersih.to_string(),
            ronde: 0,
            tipe: TipePesanKantor::BriefBoss,
            waktu_millis: sekarang,
            gagal: false,
            daftar_media_url: Vec::new(),
        };

        let misi_awal = MisiKantor {
            id: id_misi,
            judul,
            brief: brief_bersih.to_string(),
            mode,
            jumlah_ronde: ronde_aman,
            maks_konkuren: maks_konkuren.clamp(1, 2),
            id_mandor: mandor_akun.id.clone(),
            daftar_id_peserta: peserta_unik.iter().map(|a| a.id.clone()).collect(),
            daftar_id_skill: skill_aktif.iter().map(|s| s.id.clone()).collect(),
            daftar_nama_skill: skill_aktif.iter().map(|s| s.nama.clone()).collect(),
            status: StatusMisiKantor::Berjalan,
            langkah_sekarang: "Menyiapkan ruang kerja Kantor...".to_string(),
            dibuat_pada_millis: sekarang,
            selesai_pada_millis: 0,
            daftar_pesan: vec![pesan_boss],
            ringkasan_akhir: String::new(),
        };

        let token = {
            let mut t = self.token_misi_aktif.borrow_mut();
            *t += 1;
            *t
        };
        self.pesan_sisipan_boss.borrow_mut().clear();
        *self.misi_aktif.borrow_mut() = Some(misi_awal.clone());
        self.brankas.simpan_misi(misi_awal.clone());
        self.beritahu();

        let diri = Rc::clone(self);
        let override_map = peta_peran_override.clone();
        let misi_clone = misi_awal.clone();
        glib::MainContext::default().spawn_local(async move {
            diri.jalankan_siklus_misi(
                token,
                misi_clone,
                mandor_akun,
                peserta_unik,
                override_map,
                daftar_skill_ringkas,
            )
            .await;
        });

        Ok(misi_awal)
    }

    pub fn kirim_balasan_rapat(
        self: &Rc<Self>,
        teks: &str,
        hanya_mandor: bool,
        peta_peran_override: &HashMap<String, PeranKantor>,
    ) -> Result<bool, String> {
        let teks_bersih = teks.trim();
        if teks_bersih.is_empty() {
            return Err("Tulis pesan lanjutan terlebih dahulu.".to_string());
        }
        let misi_sekarang = self
            .misi_aktif
            .borrow()
            .clone()
            .ok_or_else(|| "Belum ada rapat aktif untuk dibalas.".to_string())?;
        let nama_boss = self.brankas.muat_pengaturan().nama_pemberi_misi;
        let sedang_berjalan = misi_sekarang.status == StatusMisiKantor::Berjalan;
        let ronde_maks = misi_sekarang
            .daftar_pesan
            .iter()
            .map(|p| p.ronde)
            .max()
            .unwrap_or(0);
        let ronde_pesan = if sedang_berjalan {
            ronde_maks.max(1)
        } else {
            (ronde_maks + 1).max(1)
        };

        let pesan_boss = PesanKantor {
            id: Uuid::new_v4().to_string(),
            id_misi: misi_sekarang.id.clone(),
            pengirim_id: "boss".to_string(),
            pengirim_alias: nama_boss.clone(),
            peran: PeranKantor::Umum,
            isi: teks_bersih.to_string(),
            ronde: ronde_pesan,
            tipe: TipePesanKantor::BriefBoss,
            waktu_millis: chrono::Utc::now().timestamp_millis(),
            gagal: false,
            daftar_media_url: Vec::new(),
        };

        if sedang_berjalan {
            let mut diperbarui = misi_sekarang;
            diperbarui.daftar_pesan.push(pesan_boss.clone());
            *self.misi_aktif.borrow_mut() = Some(diperbarui.clone());
            self.brankas.simpan_misi(diperbarui);
            self.pesan_sisipan_boss.borrow_mut().push_back(pesan_boss);
            self.beritahu();
            return Ok(true);
        }

        let semua_akun = self.brankas.muat_semua_akun();
        let peta_akun: HashMap<String, AkunMuse> =
            semua_akun.iter().map(|a| (a.id.clone(), a.clone())).collect();
        let mandor_akun = peta_akun
            .get(&misi_sekarang.id_mandor)
            .cloned()
            .or_else(|| semua_akun.first().cloned())
            .ok_or_else(|| "Akun Mandor rapat ini sudah tidak tersedia.".to_string())?;
        let mut peserta_akun: Vec<AkunMuse> = misi_sekarang
            .daftar_id_peserta
            .iter()
            .filter_map(|id| peta_akun.get(id).cloned())
            .collect();
        if peserta_akun.is_empty() {
            peserta_akun.push(mandor_akun.clone());
        }

        let skill_ringkas: Vec<SkillKantorRingkas> = self
            .brankas
            .muat_daftar_skill()
            .into_iter()
            .filter(|s| s.aktif)
            .map(|s| SkillKantorRingkas {
                nama: s.nama,
                kategori: s.kategori,
                aturan_wajib: s.instruksi,
                target_peran: s.target_peran,
            })
            .collect();
        if skill_ringkas.is_empty() {
            return Err("Aktifkan minimal 1 Skill di Skills Library sebelum lanjut chat.".to_string());
        }

        let mut misi_lanjut = misi_sekarang;
        misi_lanjut.status = StatusMisiKantor::Berjalan;
        misi_lanjut.langkah_sekarang = format!("{nama_boss} mengirim lanjutan rapat...");
        misi_lanjut.selesai_pada_millis = 0;
        misi_lanjut.daftar_pesan.push(pesan_boss);

        let token = {
            let mut t = self.token_misi_aktif.borrow_mut();
            *t += 1;
            *t
        };
        self.pesan_sisipan_boss.borrow_mut().clear();
        *self.misi_aktif.borrow_mut() = Some(misi_lanjut.clone());
        self.brankas.simpan_misi(misi_lanjut.clone());
        self.beritahu();

        let diri = Rc::clone(self);
        let teks_owned = teks_bersih.to_string();
        let override_map = peta_peran_override.clone();
        glib::MainContext::default().spawn_local(async move {
            diri.jalankan_lanjutan_misi(
                token,
                misi_lanjut,
                teks_owned,
                nama_boss,
                ronde_pesan,
                hanya_mandor,
                mandor_akun,
                peserta_akun,
                override_map,
                skill_ringkas,
            )
            .await;
        });

        Ok(false)
    }

    async fn kirim_satu_prompt(
        &self,
        akun: &AkunMuse,
        prompt: &str,
    ) -> (bool, String) {
        let mut prompt_final = prompt.to_string();
        let media_relay: Vec<String> = self
            .misi_aktif
            .borrow()
            .as_ref()
            .map(|m| {
                let mut urls = Vec::new();
                for p in m.daftar_pesan.iter().rev().take(6) {
                    for u in &p.daftar_media_url {
                        if !urls.contains(u) {
                            urls.push(u.clone());
                            if urls.len() >= 4 {
                                break;
                            }
                        }
                    }
                    if urls.len() >= 4 {
                        break;
                    }
                }
                urls
            })
            .unwrap_or_default();
        if !media_relay.is_empty() {
            prompt_final.push_str("\n\n[Auto-Relay Media dari giliran sebelumnya]:\n");
            for u in &media_relay {
                prompt_final.push_str(&format!("- {u}\n"));
            }
        }

        let (ok, isi) = self.kirim_ke_akun_tunggal(akun, &prompt_final).await;
        if ok {
            return (true, isi);
        }

        let peng = self.brankas.muat_pengaturan();
        if peng.auto_handoff_kuota {
            let butuh_video = prompt.to_ascii_lowercase().contains("video");
            let semua = self.brankas.muat_semua_akun();
            let peta_res = self.brankas.muat_semua_resource();
            if let Some(cadangan) = pilih_akun_handoff_kuota(&semua, &peta_res, &akun.id, butuh_video) {
                let (ok2, isi2) = self.kirim_ke_akun_tunggal(&cadangan, &prompt_final).await;
                if ok2 {
                    return (
                        true,
                        format!("[Handoff kuota otomatis dari {} -> {}]\n{}", akun.alias, cadangan.alias, isi2),
                    );
                }
            }
        }

        if peng.glimmer_lokal.aktif && peng.glimmer_lokal.gunakan_di_kantor {
            let cfg = peng.glimmer_lokal.clone();
            let p_glimmer = prompt_final.clone();
            let (future, sinyal) = SinyalSatuKali::baru();
            std::thread::spawn(move || {
                let hasil = jaringan::kirim_chat_glimmer(&cfg, &p_glimmer);
                SinyalSatuKali::selesaikan(&sinyal, hasil);
            });
            if let Ok(teks_lokal) = future.await {
                return (
                    true,
                    format!("[Fallback Lokal {}]\n{}", peng.glimmer_lokal.nama_model, teks_lokal),
                );
            }
        }

        (false, isi)
    }

    async fn kirim_ke_akun_tunggal(
        &self,
        akun: &AkunMuse,
        prompt: &str,
    ) -> (bool, String) {
        let req_id = Uuid::new_v4().to_string();
        let (future, sinyal) = SinyalSatuKali::baru();
        self.pengelola_sesi.kirim_chat_kantor(
            akun,
            &req_id,
            prompt,
            Box::new(move |ok, teks, galat| {
                let isi = if ok { teks } else { galat };
                SinyalSatuKali::selesaikan(&sinyal, (ok, isi));
            }),
        );
        future.await
    }

    fn info_peserta(akun: &AkunMuse, override_map: &HashMap<String, PeranKantor>) -> PesertaKantorInfo {
        let peran = override_map
            .get(&akun.id)
            .copied()
            .unwrap_or(akun.peran_kantor);
        PesertaKantorInfo {
            id_akun: akun.id.clone(),
            alias: akun.alias.clone(),
            peran,
            keahlian: akun.keahlian_kantor.clone(),
        }
    }

    fn catat_pesan(&self, id_misi: &str, mut pesan: PesanKantor, langkah: &str) {
        if !pesan.gagal {
            let mut media = ekstrak_url_media_dari_teks(&pesan.isi);
            if pesan.pengirim_id != "boss" {
                if let Some(res) = self.brankas.muat_semua_resource().get(&pesan.pengirim_id) {
                    if !res.media_terakhir_url.is_empty() && !media.contains(&res.media_terakhir_url) {
                        media.push(res.media_terakhir_url.clone());
                    }
                }
            }
            for u in media {
                if !pesan.daftar_media_url.contains(&u) {
                    pesan.daftar_media_url.push(u);
                }
            }
        }
        let mut opt = self.misi_aktif.borrow_mut();
        if let Some(m) = opt.as_mut().filter(|m| m.id == id_misi) {
            m.langkah_sekarang = langkah.to_string();
            m.daftar_pesan.push(pesan);
            self.brankas.simpan_misi(m.clone());
        }
        drop(opt);
        self.beritahu();
    }

    fn perbarui_langkah(&self, id_misi: &str, langkah: &str) {
        let mut opt = self.misi_aktif.borrow_mut();
        if let Some(m) = opt.as_mut().filter(|m| m.id == id_misi) {
            m.langkah_sekarang = langkah.to_string();
        }
        drop(opt);
        self.beritahu();
    }

    fn selesaikan_status(&self, id_misi: &str, status: StatusMisiKantor, langkah: &str, ringkasan: Option<String>) {
        let mut opt = self.misi_aktif.borrow_mut();
        if let Some(m) = opt.as_mut().filter(|m| m.id == id_misi) {
            m.status = status;
            m.langkah_sekarang = langkah.to_string();
            m.selesai_pada_millis = chrono::Utc::now().timestamp_millis();
            if let Some(r) = ringkasan {
                m.ringkasan_akhir = r;
            }
            self.brankas.simpan_misi(m.clone());
        }
        drop(opt);
        self.beritahu();
    }

    fn masih_aktif(&self, token: u64, id_misi: &str) -> bool {
        *self.token_misi_aktif.borrow() == token
            && self
                .misi_aktif
                .borrow()
                .as_ref()
                .is_some_and(|m| m.id == id_misi && m.status == StatusMisiKantor::Berjalan)
    }

    async fn jalankan_siklus_misi(
        self: Rc<Self>,
        token: u64,
        misi_awal: MisiKantor,
        mandor_akun: AkunMuse,
        peserta_akun: Vec<AkunMuse>,
        override_map: HashMap<String, PeranKantor>,
        daftar_skill: Vec<SkillKantorRingkas>,
    ) {
        let id_misi = misi_awal.id.clone();
        let info_mandor = Self::info_peserta(&mandor_akun, &override_map);
        let semua_info: Vec<(AkunMuse, PesertaKantorInfo)> = peserta_akun
            .iter()
            .map(|a| (a.clone(), Self::info_peserta(a, &override_map)))
            .collect();
        let daftar_info: Vec<PesertaKantorInfo> =
            semua_info.iter().map(|(_, info)| info.clone()).collect();

        if misi_awal.mode == ModeKantor::DiskusiBergilir {
            let mut transkrip: Vec<TranskripRingkas> = Vec::new();
            let tak_terbatas = misi_awal.jumlah_ronde <= 0;
            let mut ronde = 1;
            while tak_terbatas || ronde <= misi_awal.jumlah_ronde {
                let mut ada_sukses = false;
                for (akun, info) in &semua_info {
                    if !self.masih_aktif(token, &id_misi) {
                        return;
                    }
                    while let Some(sisipan) = self.pesan_sisipan_boss.borrow_mut().pop_front() {
                        transkrip.push(TranskripRingkas {
                            pengirim_alias: sisipan.pengirim_alias,
                            peran_label: "Pesan Tambahan Boss".to_string(),
                            ronde: sisipan.ronde,
                            isi: sisipan.isi,
                        });
                    }
                    let label_l = if tak_terbatas {
                        format!("Ronde {ronde} (Unlimited): {} berpendapat...", akun.alias)
                    } else {
                        format!("Ronde {ronde}/{}: {} berpendapat...", misi_awal.jumlah_ronde, akun.alias)
                    };
                    self.perbarui_langkah(&id_misi, &label_l);

                    let prompt = bangun_prompt_diskusi_peserta(
                        &misi_awal.brief,
                        &transkrip,
                        info,
                        ronde,
                        misi_awal.jumlah_ronde,
                        &daftar_skill,
                        &daftar_info,
                    );
                    let (ok, balasan) = self.kirim_satu_prompt(akun, &prompt).await;
                    if !self.masih_aktif(token, &id_misi) {
                        return;
                    }
                    let bersih = bersihkan_teks_balasan(&balasan);
                    let status_msg = if ok {
                        format!("{} selesai berbicara", akun.alias)
                    } else {
                        format!("{} terkendala", akun.alias)
                    };
                    self.catat_pesan(
                        &id_misi,
                        PesanKantor {
                            id: Uuid::new_v4().to_string(),
                            id_misi: id_misi.clone(),
                            pengirim_id: akun.id.clone(),
                            pengirim_alias: akun.alias.clone(),
                            peran: info.peran,
                            isi: bersih.clone(),
                            ronde,
                            tipe: TipePesanKantor::Diskusi,
                            waktu_millis: chrono::Utc::now().timestamp_millis(),
                            gagal: !ok,
                    daftar_media_url: Vec::new(),
                        },
                        &status_msg,
                    );
                    if ok && !bersih.is_empty() {
                        ada_sukses = true;
                        transkrip.push(TranskripRingkas {
                            pengirim_alias: akun.alias.clone(),
                            peran_label: info.peran.label().to_string(),
                            ronde,
                            isi: bersih,
                        });
                    }
                }
                if !ada_sukses && tak_terbatas {
                    break;
                }
                ronde += 1;
            }

            if !self.masih_aktif(token, &id_misi) {
                return;
            }
            if transkrip.is_empty() {
                self.selesai(&id_misi, StatusMisiKantor::Gagal, "Tidak ada anggota tim yang berhasil mengirim balasan.", None);
                return;
            }
            self.perbarui_langkah(&id_misi, &format!("{} (Mandor) merangkum keputusan akhir...", mandor_akun.alias));
            let prompt_r = bangun_prompt_ringkasan_mandor(&misi_awal.brief, &transkrip, &info_mandor, &daftar_skill);
            let (ok_r, teks_r) = self.kirim_satu_prompt(&mandor_akun, &prompt_r).await;
            if !self.masih_aktif(token, &id_misi) {
                return;
            }
            let r_bersih = bersihkan_teks_balasan(&teks_r);
            self.catat_pesan(
                &id_misi,
                PesanKantor {
                    id: Uuid::new_v4().to_string(),
                    id_misi: id_misi.clone(),
                    pengirim_id: mandor_akun.id.clone(),
                    pengirim_alias: mandor_akun.alias.clone(),
                    peran: info_mandor.peran,
                    isi: r_bersih.clone(),
                    ronde,
                    tipe: TipePesanKantor::HasilFinal,
                    waktu_millis: chrono::Utc::now().timestamp_millis(),
                    gagal: !ok_r,
                    daftar_media_url: Vec::new(),
                },
                if ok_r { "Rapat selesai" } else { "Gagal merangkum" },
            );
            self.selesai(
                &id_misi,
                if ok_r { StatusMisiKantor::Selesai } else { StatusMisiKantor::Gagal },
                if ok_r { "Keputusan akhir siap dibaca" } else { "Mandor gagal merangkum" },
                if ok_r { Some(r_bersih) } else { None },
            );
        } else {
            let mut pekerja: Vec<(AkunMuse, PesertaKantorInfo)> = semua_info
                .iter()
                .filter(|(a, _)| a.id != mandor_akun.id)
                .cloned()
                .collect();
            if pekerja.is_empty() {
                pekerja = semua_info.clone();
            }
            let pekerja_info: Vec<PesertaKantorInfo> =
                pekerja.iter().map(|(_, i)| i.clone()).collect();

            self.perbarui_langkah(&id_misi, &format!("{} (Mandor) memecah tugas tim...", mandor_akun.alias));
            let prompt_rec = bangun_prompt_perencanaan_mandor(&misi_awal.brief, &pekerja_info, &daftar_skill);
            let (ok_rec, teks_rec) = self.kirim_satu_prompt(&mandor_akun, &prompt_rec).await;
            if !self.masih_aktif(token, &id_misi) {
                return;
            }
            let rec_bersih = bersihkan_teks_balasan(&teks_rec);
            self.catat_pesan(
                &id_misi,
                PesanKantor {
                    id: Uuid::new_v4().to_string(),
                    id_misi: id_misi.clone(),
                    pengirim_id: mandor_akun.id.clone(),
                    pengirim_alias: mandor_akun.alias.clone(),
                    peran: info_mandor.peran,
                    isi: rec_bersih.clone(),
                    ronde: 1,
                    tipe: TipePesanKantor::RencanaMandor,
                    waktu_millis: chrono::Utc::now().timestamp_millis(),
                    gagal: !ok_rec,
                    daftar_media_url: Vec::new(),
                },
                "Mandor membagikan tugas",
            );

            let tugas_list = urai_tugas_delegasi(
                if ok_rec { &rec_bersih } else { "" },
                &pekerja_info,
                &misi_awal.brief,
            );
            let mut laporan: Vec<TranskripRingkas> = Vec::new();
            for tugas in tugas_list {
                if !self.masih_aktif(token, &id_misi) {
                    return;
                }
                let Some((ak_p, info_p)) = pekerja.iter().find(|(a, _)| a.id == tugas.id_akun) else {
                    continue;
                };
                self.perbarui_langkah(&id_misi, &format!("Worker {} ({}) mengerjakan tugas...", ak_p.alias, info_p.peran.label()));
                let p_kerja = bangun_prompt_pekerja(
                    &misi_awal.brief,
                    &tugas.instruksi,
                    info_p,
                    &pekerja_info,
                    &daftar_skill,
                );
                let (ok_k, teks_k) = self.kirim_satu_prompt(ak_p, &p_kerja).await;
                if !self.masih_aktif(token, &id_misi) {
                    return;
                }
                let b_k = bersihkan_teks_balasan(&teks_k);
                self.catat_pesan(
                    &id_misi,
                    PesanKantor {
                        id: Uuid::new_v4().to_string(),
                        id_misi: id_misi.clone(),
                        pengirim_id: ak_p.id.clone(),
                        pengirim_alias: ak_p.alias.clone(),
                        peran: info_p.peran,
                        isi: b_k.clone(),
                        ronde: 1,
                        tipe: TipePesanKantor::HasilWorker,
                        waktu_millis: chrono::Utc::now().timestamp_millis(),
                        gagal: !ok_k,
                        daftar_media_url: Vec::new(),
                    },
                    &format!("{} selesai laporan", ak_p.alias),
                );
                if ok_k && !b_k.is_empty() {
                    laporan.push(TranskripRingkas {
                        pengirim_alias: ak_p.alias.clone(),
                        peran_label: info_p.peran.label().to_string(),
                        ronde: 1,
                        isi: b_k,
                    });
                }
            }

            if !self.masih_aktif(token, &id_misi) {
                return;
            }
            if laporan.is_empty() {
                self.selesai(&id_misi, StatusMisiKantor::Gagal, "Seluruh worker gagal mengembalikan hasil.", None);
                return;
            }

            if pekerja.len() >= 2 {
                for (ak_ko, info_ko) in &pekerja {
                    if !self.masih_aktif(token, &id_misi) {
                        return;
                    }
                    self.perbarui_langkah(&id_misi, &format!("Koordinasi antar-role: {} menanggapi rekan...", ak_ko.alias));
                    let p_ob = bangun_prompt_obrolan_antar_peran(
                        &misi_awal.brief,
                        &laporan,
                        info_ko,
                        &pekerja_info,
                        &daftar_skill,
                    );
                    let (ok_ob, teks_ob) = self.kirim_satu_prompt(ak_ko, &p_ob).await;
                    if !self.masih_aktif(token, &id_misi) {
                        return;
                    }
                    let b_ob = bersihkan_teks_balasan(&teks_ob);
                    if !b_ob.is_empty() {
                        self.catat_pesan(
                            &id_misi,
                            PesanKantor {
                                id: Uuid::new_v4().to_string(),
                                id_misi: id_misi.clone(),
                                pengirim_id: ak_ko.id.clone(),
                                pengirim_alias: ak_ko.alias.clone(),
                                peran: info_ko.peran,
                                isi: b_ob.clone(),
                                ronde: 2,
                                tipe: TipePesanKantor::Diskusi,
                                waktu_millis: chrono::Utc::now().timestamp_millis(),
                                gagal: !ok_ob,
                                daftar_media_url: Vec::new(),
                            },
                            &format!("{} berkoordinasi dengan tim", ak_ko.alias),
                        );
                        if ok_ob {
                            laporan.push(TranskripRingkas {
                                pengirim_alias: ak_ko.alias.clone(),
                                peran_label: format!("{} - Koordinasi", info_ko.peran.label()),
                                ronde: 2,
                                isi: b_ob,
                            });
                        }
                    }
                }
            }

            self.perbarui_langkah(&id_misi, &format!("{} (Mandor) menyatukan hasil tim...", mandor_akun.alias));
            let p_sin = bangun_prompt_sintesis_mandor(&misi_awal.brief, &laporan, &daftar_skill);
            let (ok_s, teks_s) = self.kirim_satu_prompt(&mandor_akun, &p_sin).await;
            if !self.masih_aktif(token, &id_misi) {
                return;
            }
            let s_bersih = bersihkan_teks_balasan(&teks_s);
            self.catat_pesan(
                &id_misi,
                PesanKantor {
                    id: Uuid::new_v4().to_string(),
                    id_misi: id_misi.clone(),
                    pengirim_id: mandor_akun.id.clone(),
                    pengirim_alias: mandor_akun.alias.clone(),
                    peran: info_mandor.peran,
                    isi: s_bersih.clone(),
                    ronde: 2,
                    tipe: TipePesanKantor::HasilFinal,
                    waktu_millis: chrono::Utc::now().timestamp_millis(),
                    gagal: !ok_s,
                    daftar_media_url: Vec::new(),
                },
                if ok_s { "Delegasi paralel selesai" } else { "Sintesis gagal" },
            );
            self.selesai(
                &id_misi,
                if ok_s { StatusMisiKantor::Selesai } else { StatusMisiKantor::Gagal },
                if ok_s { "Hasil akhir tim siap digunakan" } else { "Gagal menyatukan laporan" },
                if ok_s { Some(s_bersih) } else { None },
            );
        }
    }

    async fn jalankan_lanjutan_misi(
        self: Rc<Self>,
        token: u64,
        misi_awal: MisiKantor,
        pesan_lanjutan: String,
        nama_boss: String,
        ronde_lanjutan: i32,
        hanya_mandor: bool,
        mandor_akun: AkunMuse,
        peserta_akun: Vec<AkunMuse>,
        override_map: HashMap<String, PeranKantor>,
        daftar_skill: Vec<SkillKantorRingkas>,
    ) {
        let id_misi = misi_awal.id.clone();
        let info_mandor = Self::info_peserta(&mandor_akun, &override_map);
        let semua_info: Vec<(AkunMuse, PesertaKantorInfo)> = peserta_akun
            .iter()
            .map(|a| (a.clone(), Self::info_peserta(a, &override_map)))
            .collect();
        let daftar_info: Vec<PesertaKantorInfo> =
            semua_info.iter().map(|(_, info)| info.clone()).collect();

        let len_ambil = misi_awal.daftar_pesan.len().saturating_sub(1);
        let mut transkrip: Vec<TranskripRingkas> = misi_awal.daftar_pesan[..len_ambil]
            .iter()
            .filter(|p| !p.gagal && !p.isi.trim().is_empty())
            .map(|p| TranskripRingkas {
                pengirim_alias: p.pengirim_alias.clone(),
                peran_label: if p.pengirim_id == "boss" {
                    "Pemberi Misi".to_string()
                } else {
                    p.peran.label().to_string()
                },
                ronde: p.ronde,
                isi: p.isi.clone(),
            })
            .collect();

        if hanya_mandor {
            self.perbarui_langkah(&id_misi, &format!("{} (Mandor) membalas chat lanjutan...", mandor_akun.alias));
            let p = bangun_prompt_lanjutan_boss(
                &misi_awal.brief,
                &pesan_lanjutan,
                &transkrip,
                &info_mandor,
                &nama_boss,
                ronde_lanjutan,
                true,
                &daftar_skill,
                &daftar_info,
            );
            let (ok, teks) = self.kirim_satu_prompt(&mandor_akun, &p).await;
            if !self.masih_aktif(token, &id_misi) {
                return;
            }
            let bersih = bersihkan_teks_balasan(&teks);
            self.catat_pesan(
                &id_misi,
                PesanKantor {
                    id: Uuid::new_v4().to_string(),
                    id_misi: id_misi.clone(),
                    pengirim_id: mandor_akun.id.clone(),
                    pengirim_alias: mandor_akun.alias.clone(),
                    peran: info_mandor.peran,
                    isi: bersih.clone(),
                    ronde: ronde_lanjutan,
                    tipe: TipePesanKantor::Diskusi,
                    waktu_millis: chrono::Utc::now().timestamp_millis(),
                    gagal: !ok,
                    daftar_media_url: Vec::new(),
                },
                if ok { "Balasan lanjutan siap dibaca" } else { "Mandor gagal membalas" },
            );
            self.selesai(
                &id_misi,
                if ok { StatusMisiKantor::Selesai } else { StatusMisiKantor::Gagal },
                if ok { "Balasan lanjutan siap dibaca" } else { "Mandor gagal membalas" },
                if ok { Some(bersih) } else { None },
            );
            return;
        }

        let mut ada_sukses = false;
        for (akun, info) in &semua_info {
            if !self.masih_aktif(token, &id_misi) {
                return;
            }
            self.perbarui_langkah(&id_misi, &format!("Lanjutan R{ronde_lanjutan}: {} menanggapi...", akun.alias));
            let p = bangun_prompt_lanjutan_boss(
                &misi_awal.brief,
                &pesan_lanjutan,
                &transkrip,
                info,
                &nama_boss,
                ronde_lanjutan,
                akun.id == mandor_akun.id && semua_info.len() == 1,
                &daftar_skill,
                &daftar_info,
            );
            let (ok, teks) = self.kirim_satu_prompt(akun, &p).await;
            if !self.masih_aktif(token, &id_misi) {
                return;
            }
            let bersih = bersihkan_teks_balasan(&teks);
            let status_msg = if ok {
                format!("{} selesai menanggapi", akun.alias)
            } else {
                format!("{} terkendala", akun.alias)
            };
            self.catat_pesan(
                &id_misi,
                PesanKantor {
                    id: Uuid::new_v4().to_string(),
                    id_misi: id_misi.clone(),
                    pengirim_id: akun.id.clone(),
                    pengirim_alias: akun.alias.clone(),
                    peran: info.peran,
                    isi: bersih.clone(),
                    ronde: ronde_lanjutan,
                    tipe: TipePesanKantor::Diskusi,
                    waktu_millis: chrono::Utc::now().timestamp_millis(),
                    gagal: !ok,
                    daftar_media_url: Vec::new(),
                },
                &status_msg,
            );
            if ok && !bersih.is_empty() {
                ada_sukses = true;
                transkrip.push(TranskripRingkas {
                    pengirim_alias: akun.alias.clone(),
                    peran_label: info.peran.label().to_string(),
                    ronde: ronde_lanjutan,
                    isi: bersih,
                });
            }
        }

        if !self.masih_aktif(token, &id_misi) {
            return;
        }
        if !ada_sukses {
            self.selesai(&id_misi, StatusMisiKantor::Gagal, "Tim gagal merespons pesan lanjutan.", None);
        } else if semua_info.len() >= 2 {
            self.perbarui_langkah(&id_misi, &format!("{} (Mandor) merangkum keputusan lanjutan...", mandor_akun.alias));
            let brief_gabung = format!("{}\n\nFokus Lanjutan {nama_boss}:\n{pesan_lanjutan}", misi_awal.brief);
            let p_r = bangun_prompt_ringkasan_mandor(&brief_gabung, &transkrip, &info_mandor, &daftar_skill);
            let (ok_r, teks_r) = self.kirim_satu_prompt(&mandor_akun, &p_r).await;
            if !self.masih_aktif(token, &id_misi) {
                return;
            }
            let r_bersih = bersihkan_teks_balasan(&teks_r);
            self.catat_pesan(
                &id_misi,
                PesanKantor {
                    id: Uuid::new_v4().to_string(),
                    id_misi: id_misi.clone(),
                    pengirim_id: mandor_akun.id.clone(),
                    pengirim_alias: mandor_akun.alias.clone(),
                    peran: info_mandor.peran,
                    isi: r_bersih.clone(),
                    ronde: ronde_lanjutan,
                    tipe: TipePesanKantor::HasilFinal,
                    waktu_millis: chrono::Utc::now().timestamp_millis(),
                    gagal: !ok_r,
                    daftar_media_url: Vec::new(),
                },
                if ok_r { "Keputusan lanjutan siap dibaca" } else { "Mandor gagal merangkum" },
            );
            self.selesai(
                &id_misi,
                if ok_r { StatusMisiKantor::Selesai } else { StatusMisiKantor::Gagal },
                if ok_r { "Keputusan lanjutan siap dibaca" } else { "Mandor gagal merangkum" },
                if ok_r { Some(r_bersih) } else { None },
            );
        } else {
            self.selesai(&id_misi, StatusMisiKantor::Selesai, "Balasan lanjutan siap dibaca", None);
        }
    }

    fn selesai(&self, id_misi: &str, status: StatusMisiKantor, langkah: &str, ringkasan: Option<String>) {
        self.selesaikan_status(id_misi, status, langkah, ringkasan);
    }
}
