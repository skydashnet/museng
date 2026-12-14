# Rencana Fitur & Arsitektur Project (Muse Vault)

Dokumen ini mencatat rencana pengembangan **Muse Vault** untuk manajemen dan isolasi multi-akun Muse AI (`muse.ai`), dimulai dari **Android Native (`v0.1.0`)** terlebih dahulu lalu dilanjutkan ke **Linux Native** dan **Backend Go** pada fase berikutnya.

## 1. Fase Saat Ini: Android Native (`v0.1.0`)

- **Bahasa & UI**: Kotlin Native + Jetpack Compose (Material 3 dengan gaya iOS Liquid Glass, tanpa warna ungu)
- **Arsitektur**: Clean Architecture multi-modul (`:core`, `:domain`, `:data`, `:designsystem`, `:app`)
- **Isolasi Sesi**: Multi-Process `WebView` (`android:process=":sesi_0"` sampai `":sesi_9"` + `WebView.setDataDirectorySuffix` unik per ID akun)
- **Jaringan**: Proxy per akun via `androidx.webkit.ProxyController` (HTTP dan SOCKS5) + alat uji koneksi TCP/HTTP langsung
- **Keamanan**: Penyimpanan lokal terenkripsi Android Keystore AES-256-GCM, kunci PIN privasi, `allowBackup="false"`, serta ekspor/impor cadangan `.musebak` terenkripsi kata sandi (PBKDF2 + AES-256-GCM)

### Fitur v0.1.0 (Android Native MVP)
1. **Brankas Akun Terpusat**: Tambah, ubah, cari, filter, dan hapus akun dengan label warna non-ungu, catatan, mode User-Agent (Mobile/Desktop), dan URL awal.
2. **Isolasi Cookie & Storage Mutlak**: Setiap akun memakai direktori data `WebView` sendiri sehingga bebas login banyak akun tanpa saling menimpa sesi.
3. **Alokasi Slot Memori & Tidurkan Sesi**: Hingga 10 proses sesi hangat secara bersamaan untuk pindah instan tanpa reload, plus pemantauan proses aktif OS dan tombol untuk mematikan proses sesi agar RAM tetap hemat.
4. **Quick Switcher Mengambang di Dalam Peramban**: Bilah kaca ringkas (dapat diciutkan) di dalam `WebView` untuk berpindah antar akun, muat ulang, ganti mode Desktop/Mobile, atau kembali ke beranda.
5. **Proxy Per Akun & Diagnostik**: Atur proxy HTTP/SOCKS5 per akun dan uji keterjangkauan host/port sebelum membuka sesi.
6. **Tema Terang/Gelap & Kunci Privasi PIN**: Dukungan penuh mode terang, gelap, dan ikuti sistem, ditambah proteksi PIN opsional.
7. **Ekspor & Impor Cadangan Terenkripsi**: Backup daftar akun dan konfigurasi proxy via Storage Access Framework.

---

## 2. Fase Berikutnya (Setelah Android Native Stabil)

- **v0.2.0 (Android Intelligence & Ekspansi)**: Cek status sesi/kuota via HTTP (setelah verifikasi endpoint aktual `muse.ai`), indikator kuota mingguan, dan helper login OTP email.
- **v0.3.0 (Linux Native Desktop)**: Klien desktop Linux super hemat RAM (Qt6 / GTK4) dengan profil terisolasi dan manajemen RAM.
- **v0.4.0+ (Backend Go & Sinkronisasi)**: Layanan sinkronisasi Go + PostgreSQL/SQLite untuk menyelaraskan daftar akun, proxy, dan status antara Linux Native dan Android Native.
