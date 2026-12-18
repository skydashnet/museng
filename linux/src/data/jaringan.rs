use std::net::{TcpStream, ToSocketAddrs};
use std::time::{Duration, Instant};

use serde::Deserialize;

use crate::inti::model::{
    InfoPembaruan, JenisProxy, KonfigurasiProxy, NAMA_REPO_GITHUB, PEMILIK_REPO_GITHUB,
    VERSI_APLIKASI_LINUX,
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

pub fn uji_koneksi_proxy(proxy: &KonfigurasiProxy) -> Result<(i64, String), String> {
    if !proxy.aktif() {
        return Err("Proxy tidak aktif atau host/port belum diisi.".to_string());
    }
    let mulai = Instant::now();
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
        JenisProxy::TanpaProxy => return Err("Tanpa proxy.".to_string()),
    };

    let p = ureq::Proxy::new(&skema).map_err(|e| format!("Format proxy invalid: {e}"))?;
    let agent = ureq::AgentBuilder::new()
        .proxy(p)
        .timeout_connect(Duration::from_secs(7))
        .timeout(Duration::from_secs(10))
        .build();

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
