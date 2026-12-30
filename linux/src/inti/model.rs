use serde::{Deserialize, Serialize};

pub const URL_BAWAAN_MUSE: &str = "https://muse.ai";
pub const MAKS_SLOT_KANTOR: usize = 2;
pub const PEMILIK_REPO_GITHUB: &str = "skydashnet";
pub const NAMA_REPO_GITHUB: &str = "museng";
pub const VERSI_APLIKASI_LINUX: &str = env!("CARGO_PKG_VERSION");

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize, Default)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum WarnaPenandaAkun {
    #[default]
    BiruCerulean,
    HijauZamrud,
    OranyeAmber,
    Terakota,
    TealLaut,
    MerahDelima,
    AbuGrafit,
}

impl WarnaPenandaAkun {
    pub fn semua() -> &'static [WarnaPenandaAkun] {
        &[
            Self::BiruCerulean,
            Self::HijauZamrud,
            Self::OranyeAmber,
            Self::Terakota,
            Self::TealLaut,
            Self::MerahDelima,
            Self::AbuGrafit,
        ]
    }

    pub fn label(&self) -> &'static str {
        match self {
            Self::BiruCerulean => "Biru Laut",
            Self::HijauZamrud => "Hijau Zamrud",
            Self::OranyeAmber => "Amber",
            Self::Terakota => "Terakota",
            Self::TealLaut => "Teal",
            Self::MerahDelima => "Delima",
            Self::AbuGrafit => "Grafit",
        }
    }

    pub fn rgb(&self) -> (f64, f64, f64) {
        match self {
            Self::BiruCerulean => (0.0, 0.32, 0.71),
            Self::HijauZamrud => (0.04, 0.41, 0.25),
            Self::OranyeAmber => (0.62, 0.28, 0.02),
            Self::Terakota => (0.64, 0.18, 0.07),
            Self::TealLaut => (0.04, 0.38, 0.35),
            Self::MerahDelima => (0.59, 0.08, 0.21),
            Self::AbuGrafit => (0.12, 0.15, 0.20),
        }
    }

    pub fn hex(&self) -> &'static str {
        match self {
            Self::BiruCerulean => "#0052B4",
            Self::HijauZamrud => "#0B6941",
            Self::OranyeAmber => "#9E4706",
            Self::Terakota => "#A32F12",
            Self::TealLaut => "#0B615A",
            Self::MerahDelima => "#961436",
            Self::AbuGrafit => "#1E2734",
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize, Default)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum JenisProxy {
    #[default]
    TanpaProxy,
    Http,
    Socks5,
}

impl JenisProxy {
    pub fn label(&self) -> &'static str {
        match self {
            Self::TanpaProxy => "Tanpa Proxy",
            Self::Http => "HTTP",
            Self::Socks5 => "SOCKS5",
        }
    }
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize, Default)]
#[serde(rename_all = "camelCase", default)]
pub struct KonfigurasiProxy {
    pub jenis: JenisProxy,
    pub host: String,
    pub port: u16,
    pub nama_pengguna: String,
    pub kata_sandi: String,
}

impl KonfigurasiProxy {
    pub fn aktif(&self) -> bool {
        self.jenis != JenisProxy::TanpaProxy && !self.host.trim().is_empty() && self.port > 0
    }

    pub fn ringkasan(&self) -> String {
        if !self.aktif() {
            "Koneksi Langsung".to_string()
        } else {
            format!("{} {}:{}", self.jenis.label(), self.host.trim(), self.port)
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize, Default)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum ModePeramban {
    #[default]
    Desktop,
    Mobile,
}

impl ModePeramban {
    pub fn label(&self) -> &'static str {
        match self {
            Self::Desktop => "Desktop",
            Self::Mobile => "Mobile",
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize, Default)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum ModeAutoApprove {
    #[default]
    Mati,
    Terfilter,
    Penuh,
}

impl ModeAutoApprove {
    pub fn label(&self) -> &'static str {
        match self {
            Self::Mati => "Mati",
            Self::Terfilter => "Terfilter",
            Self::Penuh => "Penuh",
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize, Default)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum PeranKantor {
    Mandor,
    Riset,
    Eksekutor,
    Reviewer,
    #[default]
    Umum,
}

impl PeranKantor {
    pub fn semua() -> &'static [PeranKantor] {
        &[
            Self::Mandor,
            Self::Riset,
            Self::Eksekutor,
            Self::Reviewer,
            Self::Umum,
        ]
    }

    pub fn label(&self) -> &'static str {
        match self {
            Self::Mandor => "Mandor / Orchestrator",
            Self::Riset => "Riset & Ide",
            Self::Eksekutor => "Eksekutor / Kreator",
            Self::Reviewer => "Reviewer / QA",
            Self::Umum => "Anggota Tim",
        }
    }

    pub fn label_kanji(&self) -> &'static str {
        match self {
            Self::Mandor => "組長",
            Self::Riset => "調査",
            Self::Eksekutor => "制作",
            Self::Reviewer => "監査",
            Self::Umum => "社員",
        }
    }

    pub fn arahan_bawaan(&self) -> &'static str {
        match self {
            Self::Mandor => "Memecah tugas, mengatur strategi tim, dan menyimpulkan keputusan final.",
            Self::Riset => "Mencari fakta, sudut pandang kuat, hook tajam, dan referensi yang relevan.",
            Self::Eksekutor => "Menghasilkan draf konten, kode, atau langkah eksekusi konkret.",
            Self::Reviewer => "Mengkritisi celah, risiko, kejelasan, serta memvalidasi output sebelum selesai.",
            Self::Umum => "Memberikan usulan praktis dan membantu menyelesaikan brief dari Boss.",
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize, Default)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum ModeTema {
    #[default]
    Sistem,
    Terang,
    Gelap,
}

impl ModeTema {
    pub fn label(&self) -> &'static str {
        match self {
            Self::Sistem => "Ikuti Sistem",
            Self::Terang => "Terang (Manga)",
            Self::Gelap => "Gelap (AMOLED)",
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct AkunMuse {
    pub id: String,
    pub alias: String,
    pub email: String,
    pub warna_penanda: WarnaPenandaAkun,
    pub catatan: String,
    pub url_awal: String,
    pub mode_peramban: ModePeramban,
    pub mode_auto_approve: ModeAutoApprove,
    pub peran_kantor: PeranKantor,
    pub keahlian_kantor: String,
    pub proxy: KonfigurasiProxy,
    pub cookie_sesi_mentah: String,
    pub cookie_sesi_versi: i64,
    pub dibuat_pada_millis: i64,
    pub terakhir_dibuka_millis: i64,
    pub jumlah_dibuka: i32,
}

impl Default for AkunMuse {
    fn default() -> Self {
        Self {
            id: String::new(),
            alias: String::new(),
            email: String::new(),
            warna_penanda: WarnaPenandaAkun::BiruCerulean,
            catatan: String::new(),
            url_awal: URL_BAWAAN_MUSE.to_string(),
            mode_peramban: ModePeramban::Desktop,
            mode_auto_approve: ModeAutoApprove::Mati,
            peran_kantor: PeranKantor::Umum,
            keahlian_kantor: String::new(),
            proxy: KonfigurasiProxy::default(),
            cookie_sesi_mentah: String::new(),
            cookie_sesi_versi: 0,
            dibuat_pada_millis: 0,
            terakhir_dibuka_millis: 0,
            jumlah_dibuka: 0,
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize, Default)]
#[serde(rename_all = "camelCase", default)]
pub struct InfoResourceMuse {
    pub id_akun: String,
    pub id_vm: String,
    pub tipe_vm: String,
    pub status_vm: String,
    pub label_plan: String,
    pub nilai_kuota_plan: String,
    pub persen_kuota_mingguan: i32,
    pub info_reset: String,
    pub label_ekstra: String,
    pub info_ekstra: String,
    pub persen_kuota_ekstra: i32,
    pub total_token_ekstra: String,
    pub sisa_token_ekstra: String,
    pub status_auth: String,
    pub path_avatar_lokal: String,
    pub sinkron_pada_millis: i64,
    pub limit_video_aktif: bool,
    pub info_limit_video: String,
    pub reset_limit_video_millis: i64,
    pub jumlah_tugas_terjadwal: i32,
    pub daftar_konektor_terdeteksi: Vec<String>,
    pub izin_terdeteksi: String,
    pub interests_iklan_aktif: Option<bool>,
    pub media_terakhir_url: String,
}

#[derive(Debug, Clone, Serialize, Deserialize, Default)]
#[serde(rename_all = "camelCase", default)]
pub struct SnapshotKuotaHarian {
    pub tanggal_iso: String,
    pub id_akun: String,
    pub nama_akun: String,
    pub persen_mingguan: i32,
    pub persen_ekstra_sisa: i32,
    pub sisa_token_teks: String,
    pub limit_video_aktif: bool,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct KonfigurasiWebDav {
    pub aktif: bool,
    pub url_endpoint: String,
    pub nama_pengguna: String,
    pub kata_sandi: String,
    pub nama_file: String,
}

impl Default for KonfigurasiWebDav {
    fn default() -> Self {
        Self {
            aktif: false,
            url_endpoint: String::new(),
            nama_pengguna: String::new(),
            kata_sandi: String::new(),
            nama_file: "skymuse_backup.musebak".to_string(),
        }
    }
}

impl KonfigurasiWebDav {
    pub fn url_lengkap(&self) -> String {
        let base = self.url_endpoint.trim().trim_end_matches('/');
        let file = self.nama_file.trim().trim_start_matches('/');
        if base.is_empty() {
            String::new()
        } else if file.is_empty() {
            format!("{base}/skymuse_backup.musebak")
        } else if base.ends_with(".musebak") {
            base.to_string()
        } else {
            format!("{base}/{file}")
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct KonfigurasiGlimmerLokal {
    pub aktif: bool,
    pub url_base: String,
    pub nama_model: String,
    pub api_key: String,
    pub gunakan_di_kantor: bool,
}

impl Default for KonfigurasiGlimmerLokal {
    fn default() -> Self {
        Self {
            aktif: false,
            url_base: "http://127.0.0.1:8080/v1".to_string(),
            nama_model: "Muse-Glimmer-1.5-30B".to_string(),
            api_key: String::new(),
            gunakan_di_kantor: false,
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct KonfigurasiRelayMobile {
    pub aktif: bool,
    pub port: u16,
    pub token_kunci_b64: String,
}

impl Default for KonfigurasiRelayMobile {
    fn default() -> Self {
        Self {
            aktif: false,
            port: 8787,
            token_kunci_b64: String::new(),
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize, Default)]
#[serde(rename_all = "camelCase", default)]
pub struct StatusSesiAktif {
    pub id_akun: String,
    pub pid_web_process: u64,
    pub ram_rss_mb: f32,
    pub dibuka_pada_millis: i64,
    pub jendela_terbuka: bool,
    pub url_terkini: String,
}

#[derive(Debug, Clone, Serialize, Deserialize, Default)]
#[serde(rename_all = "camelCase", default)]
pub struct CatatanAutoApprove {
    pub id_akun: String,
    pub nama_akun: String,
    pub label_tombol: String,
    pub waktu_millis: i64,
}

#[derive(Debug, Clone, Serialize, Deserialize, Default)]
#[serde(rename_all = "camelCase", default)]
pub struct AktivitasHarian {
    pub tanggal_iso: String,
    pub label_hari: String,
    pub jumlah_sesi: i32,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct PengaturanAplikasi {
    pub mode_tema: ModeTema,
    pub pin_hash: Option<String>,
    pub pin_salt: Option<String>,
    pub nama_pemberi_misi: String,
    pub auto_approve_latar_aktif: bool,
    pub auto_handoff_kuota: bool,
    pub webdav: KonfigurasiWebDav,
    pub glimmer_lokal: KonfigurasiGlimmerLokal,
    pub relay_mobile: KonfigurasiRelayMobile,
}

impl Default for PengaturanAplikasi {
    fn default() -> Self {
        Self {
            mode_tema: ModeTema::Sistem,
            pin_hash: None,
            pin_salt: None,
            nama_pemberi_misi: "Boss".to_string(),
            auto_approve_latar_aktif: false,
            auto_handoff_kuota: true,
            webdav: KonfigurasiWebDav::default(),
            glimmer_lokal: KonfigurasiGlimmerLokal::default(),
            relay_mobile: KonfigurasiRelayMobile::default(),
        }
    }
}

impl PengaturanAplikasi {
    pub fn pin_aktif(&self) -> bool {
        self.pin_hash.as_ref().is_some_and(|s| !s.trim().is_empty())
            && self.pin_salt.as_ref().is_some_and(|s| !s.trim().is_empty())
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize, Default)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum ModeKantor {
    #[default]
    DiskusiBergilir,
    DelegasiParalel,
}

impl ModeKantor {
    pub fn label(&self) -> &'static str {
        match self {
            Self::DiskusiBergilir => "Diskusi Tim & Keputusan",
            Self::DelegasiParalel => "Delegasi Tugas Paralel",
        }
    }

    pub fn label_singkat(&self) -> &'static str {
        match self {
            Self::DiskusiBergilir => "Rapat",
            Self::DelegasiParalel => "Delegasi",
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize, Default)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum StatusMisiKantor {
    #[default]
    Siap,
    Berjalan,
    Selesai,
    Gagal,
    Dibatalkan,
}

impl StatusMisiKantor {
    pub fn label(&self) -> &'static str {
        match self {
            Self::Siap => "Siap",
            Self::Berjalan => "Berjalan",
            Self::Selesai => "Selesai",
            Self::Gagal => "Gagal",
            Self::Dibatalkan => "Dihentikan",
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize, Default)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum TipePesanKantor {
    BriefBoss,
    RencanaMandor,
    #[default]
    Diskusi,
    HasilWorker,
    HasilFinal,
}

impl TipePesanKantor {
    pub fn label(&self) -> &'static str {
        match self {
            Self::BriefBoss => "Brief Boss",
            Self::RencanaMandor => "Rencana Mandor",
            Self::Diskusi => "Diskusi",
            Self::HasilWorker => "Hasil Kerja",
            Self::HasilFinal => "Keputusan Final",
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize, Default)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum KategoriSkill {
    Riset,
    Konten,
    #[default]
    Eksekusi,
    Audit,
    Koordinasi,
}

impl KategoriSkill {
    pub fn semua() -> &'static [KategoriSkill] {
        &[
            Self::Riset,
            Self::Konten,
            Self::Eksekusi,
            Self::Audit,
            Self::Koordinasi,
        ]
    }

    pub fn label(&self) -> &'static str {
        match self {
            Self::Riset => "Riset",
            Self::Konten => "Konten",
            Self::Eksekusi => "Eksekusi",
            Self::Audit => "Audit",
            Self::Koordinasi => "Koordinasi",
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize, Default)]
#[serde(rename_all = "camelCase", default)]
pub struct SkillKantor {
    pub id: String,
    pub nama: String,
    pub kategori: KategoriSkill,
    pub ringkasan: String,
    pub instruksi: String,
    pub target_peran: Option<PeranKantor>,
    pub aktif: bool,
    pub bawaan: bool,
}

#[derive(Debug, Clone, Serialize, Deserialize, Default)]
#[serde(rename_all = "camelCase", default)]
pub struct PesanKantor {
    pub id: String,
    pub id_misi: String,
    pub pengirim_id: String,
    pub pengirim_alias: String,
    pub peran: PeranKantor,
    pub isi: String,
    pub ronde: i32,
    pub tipe: TipePesanKantor,
    pub waktu_millis: i64,
    pub gagal: bool,
    pub daftar_media_url: Vec<String>,
}

#[derive(Debug, Clone, Serialize, Deserialize, Default)]
#[serde(rename_all = "camelCase", default)]
pub struct MisiKantor {
    pub id: String,
    pub judul: String,
    pub brief: String,
    pub mode: ModeKantor,
    pub jumlah_ronde: i32,
    pub maks_konkuren: usize,
    pub id_mandor: String,
    pub daftar_id_peserta: Vec<String>,
    pub daftar_id_skill: Vec<String>,
    pub daftar_nama_skill: Vec<String>,
    pub status: StatusMisiKantor,
    pub langkah_sekarang: String,
    pub dibuat_pada_millis: i64,
    pub selesai_pada_millis: i64,
    pub daftar_pesan: Vec<PesanKantor>,
    pub ringkasan_akhir: String,
}

#[derive(Debug, Clone, Default)]
pub struct InfoPembaruan {
    pub versi_terbaru: String,
    pub nama_rilis: String,
    pub catatan_rilis: String,
    pub url_halaman: String,
    pub url_unduhan: String,
    pub nama_file_aset: String,
    pub ada_pembaruan: bool,
}
