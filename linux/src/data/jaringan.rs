use std::net::{TcpStream, ToSocketAddrs};
use std::time::{Duration, Instant};

use base64::{engine::general_purpose::STANDARD as B64, Engine as _};
use serde::Deserialize;

use crate::inti::model::{
    InfoPembaruan, JenisProxy, KonfigurasiGlimmerLokal, KonfigurasiProxy, KonfigurasiWebDav,
    NAMA_REPO_GITHUB, PEMILIK_REPO_GITHUB, VERSI_APLIKASI_LINUX,
};
use crate::inti::pengurai::apakah_lebih_baru_semantik;

#[derive(Debug, Deserialize)]
struct AsetGithubDto {
    name: Option<String>,
    browser_download_url: Option<String>,
}

#[derive(Debug, Deserialize)]
struct RilisGithubDto {
    tag_name: Option<String>,
    name: Option<String>,
    body: Option<String>,
    html_url: Option<String>,
    draft: Option<bool>,
    assets: Option<Vec<AsetGithubDto>>,
}

pub fn ukur_ping_muse_ms() -> Option<i64> {
    let mulai = Instant::now();
    let addrs = ("muse.ai", 443).to_socket_addrs().ok()?;
    for addr in addrs {
        if TcpStream::connect_timeout(&addr, Duration::from_millis(3500)).is_ok() {
            return Some(mulai.elapsed().as_millis() as i64);
        }
    }
    None
}

fn buat_agent_proxy(proxy: &KonfigurasiProxy) -> Result<ureq::Agent, String> {
    let mut b = ureq::AgentBuilder::new()
        .timeout_connect(Duration::from_secs(7))
        .timeout(Duration::from_secs(10));
    if proxy.aktif() {
        let skema = match proxy.jenis {
            JenisProxy::Socks5 => {
                if !proxy.nama_pengguna.trim().is_empty() {
                    format!(
                        "socks5://{}:{}@{}:{}",
                        proxy.nama_pengguna.trim(),
                        proxy.kata_sandi,
                        proxy.host.trim(),
                        proxy.port
                    )
                } else {
                    format!("socks5://{}:{}", proxy.host.trim(), proxy.port)
                }
            }
            JenisProxy::Http => {
                if !proxy.nama_pengguna.trim().is_empty() {
                    format!(
                        "http://{}:{}@{}:{}",
                        proxy.nama_pengguna.trim(),
                        proxy.kata_sandi,
                        proxy.host.trim(),
                        proxy.port
                    )
                } else {
                    format!("http://{}:{}", proxy.host.trim(), proxy.port)
                }
            }
            JenisProxy::TanpaProxy => String::new(),
        };
        if !skema.is_empty() {
            let p = ureq::Proxy::new(&skema).map_err(|e| format!("Format proxy invalid: {e}"))?;
            b = b.proxy(p);
        }
    }
    Ok(b.build())
}

pub fn unduh_byte_avatar(url: &str, proxy: &KonfigurasiProxy) -> Option<Vec<u8>> {
    let u = url.trim();
    if !u.starts_with("https://") && !u.starts_with("http://") {
        return None;
    }
    let agent = buat_agent_proxy(proxy).ok()?;
    let resp = agent
        .get(u)
        .set("User-Agent", "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 Chrome/128.0.0.0 Safari/537.36")
        .call()
        .ok()?;
    let mut reader = resp.into_reader();
    let mut buf = Vec::new();
    std::io::Read::read_to_end(&mut std::io::Read::take(&mut reader, 650_000), &mut buf).ok()?;
    if buf.len() < 16 || buf.len() > 600_000 {
        return None;
    }
    Some(buf)
}

pub fn uji_koneksi_proxy(proxy: &KonfigurasiProxy) -> Result<(i64, String), String> {
    if !proxy.aktif() {
        return Err("Proxy tidak aktif atau host/port belum diisi.".to_string());
    }
    let mulai = Instant::now();
    let agent = buat_agent_proxy(proxy)?;

    let resp = agent
        .head("https://muse.ai")
        .call()
        .or_else(|e| match e {
            ureq::Error::Status(code, r) if code < 500 => Ok(r),
            lain => Err(lain),
        })
        .map_err(|e| format!("Gagal terhubung lewat proxy: {e}"))?;

    let latensi = mulai.elapsed().as_millis() as i64;
    Ok((
        latensi,
        format!(
            "Proxy {} aktif (HTTP {}, {} ms)",
            proxy.jenis.label(),
            resp.status(),
            latensi
        ),
    ))
}

pub fn periksa_pembaruan_github() -> Result<InfoPembaruan, String> {
    let url = format!(
        "https://api.github.com/repos/{PEMILIK_REPO_GITHUB}/{NAMA_REPO_GITHUB}/releases"
    );
    let agent = ureq::AgentBuilder::new()
        .timeout_connect(Duration::from_secs(6))
        .timeout(Duration::from_secs(10))
        .build();

    let resp = agent
        .get(&url)
        .set("Accept", "application/vnd.github+json")
        .set(
            "User-Agent",
            &format!("SkyMuse-Linux/{VERSI_APLIKASI_LINUX}"),
        )
        .call()
        .map_err(|e| format!("Gagal menghubungi GitHub Releases: {e}"))?;

    let daftar: Vec<RilisGithubDto> = resp
        .into_json()
        .map_err(|e| format!("Gagal mengurai respons rilis GitHub: {e}"))?;

    let kandidat = daftar
        .into_iter()
        .filter(|r| !r.draft.unwrap_or(false))
        .find(|r| {
            let tag = r.tag_name.as_deref().unwrap_or("");
            let aset_linux = r.assets.as_ref().is_some_and(|list| {
                list.iter().any(|a| {
                    let n = a.name.as_deref().unwrap_or("").to_ascii_lowercase();
                    n.contains("linux")
                        || n.ends_with(".appimage")
                        || n.ends_with(".tar.gz")
                        || n.ends_with(".tar.zst")
                })
            });
            tag.to_ascii_lowercase().starts_with("linux-v") || aset_linux
        });

    let Some(rilis) = kandidat else {
        return Ok(InfoPembaruan {
            versi_terbaru: VERSI_APLIKASI_LINUX.to_string(),
            nama_rilis: format!("v{VERSI_APLIKASI_LINUX} (Terbaru)"),
            catatan_rilis: "Belum ada rilis Linux terpisah di GitHub Releases.".to_string(),
            ada_pembaruan: false,
            ..Default::default()
        });
    };

    let tag = rilis.tag_name.clone().unwrap_or_default();
    let aset_linux = rilis.assets.unwrap_or_default().into_iter().find(|a| {
        let n = a.name.as_deref().unwrap_or("").to_ascii_lowercase();
        n.contains("linux") || n.ends_with(".appimage") || n.ends_with(".tar.gz")
    });
    let versi_bersih = tag
        .trim_start_matches("linux-v")
        .trim_start_matches(['v', 'V'])
        .to_string();
    let ada_pembaruan = apakah_lebih_baru_semantik(&tag, VERSI_APLIKASI_LINUX);

    Ok(InfoPembaruan {
        versi_terbaru: versi_bersih,
        nama_rilis: rilis.name.unwrap_or(tag),
        catatan_rilis: rilis.body.unwrap_or_default().trim().to_string(),
        url_halaman: rilis.html_url.unwrap_or_default(),
        url_unduhan: aset_linux
            .as_ref()
            .and_then(|a| a.browser_download_url.clone())
            .unwrap_or_default(),
        nama_file_aset: aset_linux
            .and_then(|a| a.name)
            .unwrap_or_default(),
        ada_pembaruan,
    })
}

fn header_basic_auth(user: &str, pass: &str) -> Option<String> {
    if user.trim().is_empty() {
        return None;
    }
    Some(format!("Basic {}", B64.encode(format!("{}:{}", user.trim(), pass))))
}

pub fn webdav_unggah_cadangan(cfg: &KonfigurasiWebDav, bytes: &[u8]) -> Result<String, String> {
    let url = cfg.url_lengkap();
    if !url.starts_with("https://") && !url.starts_with("http://") {
        return Err("URL WebDAV harus diawali https:// atau http://".to_string());
    }
    let agent = ureq::AgentBuilder::new()
        .timeout_connect(Duration::from_secs(8))
        .timeout(Duration::from_secs(25))
        .build();
    let mut req = agent
        .put(&url)
        .set("Content-Type", "application/octet-stream");
    if let Some(auth) = header_basic_auth(&cfg.nama_pengguna, &cfg.kata_sandi) {
        req = req.set("Authorization", &auth);
    }
    let resp = req
        .send_bytes(bytes)
        .map_err(|e| format!("Gagal unggah ke WebDAV: {e}"))?;
    Ok(format!("Terkirim ke WebDAV (HTTP {}, {} byte)", resp.status(), bytes.len()))
}

pub fn webdav_unduh_cadangan(cfg: &KonfigurasiWebDav) -> Result<Vec<u8>, String> {
    let url = cfg.url_lengkap();
    if !url.starts_with("https://") && !url.starts_with("http://") {
        return Err("URL WebDAV harus diawali https:// atau http://".to_string());
    }
    let agent = ureq::AgentBuilder::new()
        .timeout_connect(Duration::from_secs(8))
        .timeout(Duration::from_secs(25))
        .build();
    let mut req = agent.get(&url);
    if let Some(auth) = header_basic_auth(&cfg.nama_pengguna, &cfg.kata_sandi) {
        req = req.set("Authorization", &auth);
    }
    let resp = req
        .call()
        .map_err(|e| format!("Gagal mengunduh dari WebDAV: {e}"))?;
    let mut reader = resp.into_reader();
    let mut buf = Vec::new();
    std::io::Read::read_to_end(&mut std::io::Read::take(&mut reader, 16_000_000), &mut buf)
        .map_err(|e| format!("Gagal membaca isi WebDAV: {e}"))?;
    if buf.is_empty() {
        return Err("File cadangan di WebDAV kosong.".to_string());
    }
    Ok(buf)
}

pub fn uji_endpoint_glimmer(cfg: &KonfigurasiGlimmerLokal) -> Result<(i64, String), String> {
    let base = cfg.url_base.trim().trim_end_matches('/');
    if !base.starts_with("http://") && !base.starts_with("https://") {
        return Err("URL endpoint Glimmer harus diawali http:// atau https://".to_string());
    }
    let url = format!("{base}/models");
    let mulai = Instant::now();
    let agent = ureq::AgentBuilder::new()
        .timeout_connect(Duration::from_secs(5))
        .timeout(Duration::from_secs(8))
        .build();
    let mut req = agent.get(&url);
    if !cfg.api_key.trim().is_empty() {
        req = req.set("Authorization", &format!("Bearer {}", cfg.api_key.trim()));
    }
    let resp = req
        .call()
        .map_err(|e| format!("Endpoint Glimmer tidak terjangkau: {e}"))?;
    let ms = mulai.elapsed().as_millis() as i64;
    let body: serde_json::Value = resp.into_json().unwrap_or_default();
    let jml_model = body
        .get("data")
        .and_then(|d| d.as_array())
        .map(|a| a.len())
        .unwrap_or(0);
    Ok((
        ms,
        format!("Endpoint aktif ({jml_model} model, {ms} ms)"),
    ))
}

pub fn kirim_chat_glimmer(cfg: &KonfigurasiGlimmerLokal, prompt: &str) -> Result<String, String> {
    let base = cfg.url_base.trim().trim_end_matches('/');
    if !base.starts_with("http://") && !base.starts_with("https://") {
        return Err("URL endpoint Glimmer tidak valid.".to_string());
    }
    let url = format!("{base}/chat/completions");
    let model = if cfg.nama_model.trim().is_empty() {
        "Muse-Glimmer-1.5-30B"
    } else {
        cfg.nama_model.trim()
    };
    let agent = ureq::AgentBuilder::new()
        .timeout_connect(Duration::from_secs(8))
        .timeout(Duration::from_secs(120))
        .build();
    let mut req = agent.post(&url).set("Content-Type", "application/json");
    if !cfg.api_key.trim().is_empty() {
        req = req.set("Authorization", &format!("Bearer {}", cfg.api_key.trim()));
    }
    let payload = serde_json::json!({
        "model": model,
        "messages": [
            {"role": "user", "content": prompt}
        ],
        "temperature": 0.4
    });
    let resp = req
        .send_json(payload)
        .map_err(|e| format!("Gagal memanggil Glimmer lokal: {e}"))?;
    let json: serde_json::Value = resp
        .into_json()
        .map_err(|e| format!("Respons Glimmer bukan JSON valid: {e}"))?;
    let teks = json
        .pointer("/choices/0/message/content")
        .and_then(|v| v.as_str())
        .unwrap_or("")
        .trim()
        .to_string();
    if teks.is_empty() {
        return Err("Respons model lokal kosong.".to_string());
    }
    Ok(teks)
}
