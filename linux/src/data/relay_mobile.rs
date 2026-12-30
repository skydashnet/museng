use std::io::{Read, Write};
use std::net::{TcpListener, TcpStream};
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::{mpsc, Arc, Mutex};
use std::thread;
use std::time::Duration;

use serde::{Deserialize, Serialize};

use crate::inti::fitur_muse::{dekripsi_payload_relay_b64, enkripsi_payload_relay_b64};

#[derive(Debug, Clone, Serialize, Deserialize, Default)]
#[serde(rename_all = "camelCase")]
pub struct RingkasanAkunRelay {
    pub id: String,
    pub alias: String,
    pub email: String,
    pub persen_mingguan: i32,
    pub sisa_token: String,
    pub persen_ekstra_sisa: i32,
    pub siap_video: bool,
    pub info_limit_video: String,
    pub aktif_ram: bool,
    pub ram_mb: f32,
    pub status_auth: String,
}

#[derive(Debug, Clone, Serialize, Deserialize, Default)]
#[serde(rename_all = "camelCase")]
pub struct SnapshotStatusRelay {
    pub versi: String,
    pub diperbarui_millis: i64,
    pub status_kantor: String,
    pub langkah_kantor: String,
    pub daftar_akun: Vec<RingkasanAkunRelay>,
}

#[derive(Debug, Clone, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct PerintahRelay {
    pub cmd: String,
    #[serde(default)]
    pub id_akun: String,
}

pub struct ServerRelayMobile {
    aktif: Arc<AtomicBool>,
    port: u16,
    kunci_b64: String,
    snapshot: Arc<Mutex<SnapshotStatusRelay>>,
}

impl ServerRelayMobile {
    pub fn mulai(
        port: u16,
        kunci_b64: String,
        snapshot_awal: SnapshotStatusRelay,
        tx_perintah: mpsc::Sender<PerintahRelay>,
    ) -> Result<Self, String> {
        let port_bind = if port == 0 { 8787 } else { port };
        let listener = TcpListener::bind(("0.0.0.0", port_bind))
            .map_err(|e| format!("Gagal membuka port relay {port_bind}: {e}"))?;
        let _ = listener.set_nonblocking(true);

        let aktif = Arc::new(AtomicBool::new(true));
        let snapshot = Arc::new(Mutex::new(snapshot_awal));

        let aktif_t = Arc::clone(&aktif);
        let snap_t = Arc::clone(&snapshot);
        let kunci_t = kunci_b64.clone();

        thread::spawn(move || {
            while aktif_t.load(Ordering::Relaxed) {
                match listener.accept() {
                    Ok((stream, _)) => {
                        let _ = stream.set_read_timeout(Some(Duration::from_secs(4)));
                        let _ = stream.set_write_timeout(Some(Duration::from_secs(4)));
                        tangani_koneksi(stream, &kunci_t, &snap_t, &tx_perintah);
                    }
                    Err(ref e) if e.kind() == std::io::ErrorKind::WouldBlock => {
                        thread::sleep(Duration::from_millis(120));
                    }
                    Err(_) => break,
                }
            }
        });

        Ok(Self {
            aktif,
            port: port_bind,
            kunci_b64,
            snapshot,
        })
    }

    pub fn perbarui_snapshot(&self, snap: SnapshotStatusRelay) {
        if let Ok(mut g) = self.snapshot.lock() {
            *g = snap;
        }
    }

    pub fn url_pairing(&self) -> String {
        let ip = deteksi_ip_lan().unwrap_or_else(|| "127.0.0.1".to_string());
        format!("http://{ip}:{}/#k={}", self.port, self.kunci_b64)
    }

    pub fn port(&self) -> u16 {
        self.port
    }

    pub fn hentikan(&self) {
        self.aktif.store(false, Ordering::Relaxed);
    }
}

impl Drop for ServerRelayMobile {
    fn drop(&mut self) {
        self.hentikan();
    }
}

fn deteksi_ip_lan() -> Option<String> {
    let sock = std::net::UdpSocket::bind("0.0.0.0:0").ok()?;
    sock.connect("8.8.8.8:80").ok()?;
    Some(sock.local_addr().ok()?.ip().to_string())
}

fn tangani_koneksi(
    mut stream: TcpStream,
    kunci_b64: &str,
    snapshot: &Arc<Mutex<SnapshotStatusRelay>>,
    tx_perintah: &mpsc::Sender<PerintahRelay>,
) {
    let mut buf = [0u8; 16_384];
    let n = match stream.read(&mut buf) {
        Ok(n) if n > 0 => n,
        _ => return,
    };
    let req = String::from_utf8_lossy(&buf[..n]);
    let mut baris = req.lines();
    let baris_awal = baris.next().unwrap_or("");
    let mut bagian = baris_awal.split_whitespace();
    let metode = bagian.next().unwrap_or("");
    let path = bagian.next().unwrap_or("/").split('?').next().unwrap_or("/");
    let body = req.split_once("\r\n\r\n").map(|(_, b)| b).unwrap_or("");

    match (metode, path) {
        ("OPTIONS", _) => kirim_respons(&mut stream, "204 No Content", "text/plain", ""),
        ("GET", "/") | ("GET", "/index.html") => {
            kirim_respons(&mut stream, "200 OK", "text/html; charset=utf-8", HTML_PWA_RELAY)
        }
        ("GET", "/manifest.json") => {
            kirim_respons(&mut stream, "200 OK", "application/json", MANIFEST_PWA)
        }
        ("GET", "/api/status") => {
            let json = snapshot
                .lock()
                .ok()
                .and_then(|s| serde_json::to_string(&*s).ok())
                .unwrap_or_else(|| "{}".to_string());
            match enkripsi_payload_relay_b64(&json, kunci_b64) {
                Ok(enc) => {
                    let body = serde_json::json!({ "enc": enc }).to_string();
                    kirim_respons(&mut stream, "200 OK", "application/json", &body);
                }
                Err(err) => {
                    let body = serde_json::json!({ "error": err }).to_string();
                    kirim_respons(&mut stream, "500 Internal Server Error", "application/json", &body);
                }
            }
        }
        ("POST", "/api/perintah") => {
            let val: serde_json::Value = match serde_json::from_str(body) {
                Ok(v) => v,
                Err(_) => {
                    kirim_respons(&mut stream, "400 Bad Request", "application/json", r#"{"error":"JSON tidak valid"}"#);
                    return;
                }
            };
            let enc = val.get("enc").and_then(|v| v.as_str()).unwrap_or("");
            let polos = match dekripsi_payload_relay_b64(enc, kunci_b64) {
                Ok(p) => p,
                Err(_) => {
                    kirim_respons(&mut stream, "403 Forbidden", "application/json", r#"{"error":"Kunci E2EE tidak cocok"}"#);
                    return;
                }
            };
            let perintah: PerintahRelay = match serde_json::from_str(&polos) {
                Ok(p) => p,
                Err(_) => {
                    kirim_respons(&mut stream, "400 Bad Request", "application/json", r#"{"error":"Perintah invalid"}"#);
                    return;
                }
            };
            let _ = tx_perintah.send(perintah);
            kirim_respons(&mut stream, "200 OK", "application/json", r#"{"ok":true}"#);
        }
        _ => kirim_respons(&mut stream, "404 Not Found", "application/json", r#"{"error":"Not found"}"#),
    }
}

fn kirim_respons(stream: &mut TcpStream, status: &str, content_type: &str, body: &str) {
    let resp = format!(
        "HTTP/1.1 {status}\r\nContent-Type: {content_type}\r\nContent-Length: {}\r\nAccess-Control-Allow-Origin: *\r\nAccess-Control-Allow-Headers: Content-Type\r\nAccess-Control-Allow-Methods: GET, POST, OPTIONS\r\nConnection: close\r\n\r\n{body}",
        body.len()
    );
    let _ = stream.write_all(resp.as_bytes());
    let _ = stream.flush();
}

const MANIFEST_PWA: &str = r##"{"name":"SkyMuse Relay","short_name":"SkyMuse","start_url":"/","display":"standalone","background_color":"#0B0B0E","theme_color":"#C81E27"}"##;

const HTML_PWA_RELAY: &str = r##"<!doctype html>
<html lang="id">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<meta name="theme-color" content="#0B0B0E">
<link rel="manifest" href="/manifest.json">
<title>SkyMuse Relay E2EE</title>
<style>
body{margin:0;background:#0B0B0E;color:#F5F0E4;font-family:system-ui,-apple-system,sans-serif;padding:16px}
.hdr{display:flex;justify-content:space-between;align-items:center;border:2px solid #F5F0E4;padding:12px 14px;background:#141418;margin-bottom:14px}
.badge{background:#C81E27;color:#fff;font-size:11px;font-weight:800;padding:3px 8px;text-transform:uppercase}
.card{border:2px solid #2A2A32;background:#141418;padding:14px;margin-bottom:12px}
.card.ok{border-color:#1B6B3A}
.card.warn{border-color:#B45309}
.row{display:flex;justify-content:space-between;align-items:center;gap:8px}
.btn{background:#C81E27;color:#fff;border:none;padding:9px 12px;font-weight:800;cursor:pointer}
.btn.alt{background:#1D4F8A}
.btn.sec{background:#2A2A32;color:#F5F0E4}
.bar{height:8px;background:#2A2A32;margin:6px 0}
.fill{height:100%;background:#1B6B3A}
.fill.b{background:#1D4F8A}
input{width:100%;box-sizing:border-box;background:#0B0B0E;color:#F5F0E4;border:1px solid #444;padding:8px;margin-top:8px}
small{color:#B3ACA0}
</style>
</head>
<body>
<div class="hdr"><div><b>SkyMuse Relay</b><br><small id="meta">Menghubungkan...</small></div><span class="badge">E2EE AES-256</span></div>
<div class="card" id="kunciBox" style="display:none">
<b>Kunci Pairing AES-256</b>
<input id="kunciIn" placeholder="Tempel kunci base64 dari Pengaturan Linux">
<button class="btn" style="margin-top:8px" onclick="simpanKunci()">Simpan & Muat</button>
</div>
<div class="row" style="margin-bottom:12px">
<button class="btn sec" onclick="kirim({cmd:'segarkan'})">Segarkan</button>
<button class="btn alt" onclick="kirim({cmd:'switch_video_ready'})">Buka Akun Siap Video</button>
</div>
<div class="card" id="kantorBox"><small>Kantor: memuat...</small></div>
<div id="list"></div>
<script>
const b64ToBytes = s => Uint8Array.from(atob(s), c => c.charCodeAt(0));
const bytesToB64 = b => btoa(String.fromCharCode(...new Uint8Array(b)));
let keyStr = (location.hash.match(/k=([^&]+)/) || [])[1] || localStorage.getItem('skymuse_k') || '';
if (keyStr) { keyStr = decodeURIComponent(keyStr); localStorage.setItem('skymuse_k', keyStr); }
async function getKey() {
  if (!keyStr) throw new Error('no key');
  return crypto.subtle.importKey('raw', b64ToBytes(keyStr), 'AES-GCM', false, ['encrypt','decrypt']);
}
async function dec(b64) {
  const raw = b64ToBytes(b64);
  const pt = await crypto.subtle.decrypt({name:'AES-GCM', iv:raw.slice(0,12)}, await getKey(), raw.slice(12));
  return JSON.parse(new TextDecoder().decode(pt));
}
async function enc(obj) {
  const iv = crypto.getRandomValues(new Uint8Array(12));
  const ct = await crypto.subtle.encrypt({name:'AES-GCM', iv}, await getKey(), new TextEncoder().encode(JSON.stringify(obj)));
  const out = new Uint8Array(12 + ct.byteLength);
  out.set(iv, 0); out.set(new Uint8Array(ct), 12);
  return bytesToB64(out);
}
function simpanKunci() {
  keyStr = document.getElementById('kunciIn').value.trim();
  localStorage.setItem('skymuse_k', keyStr);
  document.getElementById('kunciBox').style.display = 'none';
  muat();
}
async function kirim(cmd) {
  const token = await enc(cmd);
  await fetch('/api/perintah', {method:'POST', headers:{'Content-Type':'application/json'}, body:JSON.stringify({enc:token})});
  setTimeout(muat, 700);
}
async function muat() {
  if (!keyStr) { document.getElementById('kunciBox').style.display = 'block'; document.getElementById('meta').textContent='Butuh kunci pairing'; return; }
  try {
    const r = await fetch('/api/status');
    const j = await r.json();
    const d = await dec(j.enc);
    document.getElementById('meta').textContent = 'v' + d.versi + ' • ' + d.daftarAkun.length + ' akun';
    document.getElementById('kantorBox').innerHTML = '<b>Kantor:</b> ' + (d.statusKantor || 'Idle') + '<br><small>' + (d.langkahKantor || '') + '</small>';
    const box = document.getElementById('list');
    box.innerHTML = '';
    for (const a of d.daftarAkun) {
      const el = document.createElement('div');
      el.className = 'card ' + (a.siapVideo ? 'ok' : 'warn');
      el.innerHTML = '<div class="row"><div><b>'+a.alias+'</b><br><small>'+(a.aktifRam?('Aktif '+Math.round(a.ramMb)+' MB'):'Idle')+' • '+(a.siapVideo?'Siap Video':'Limit Video')+'</small></div><button class="btn" data-id="'+a.id+'">Buka</button></div>'
        + '<div class="bar"><div class="fill" style="width:'+Math.max(0,a.persenMingguan)+'%"></div></div><small>Mingguan: '+(a.persenMingguan>=0?a.persenMingguan+'%':'--')+'</small>'
        + '<div class="bar"><div class="fill b" style="width:'+Math.max(0,a.persenEkstraSisa)+'%"></div></div><small>Ekstra: '+(a.sisaToken||'-')+'</small>';
      el.querySelector('button').onclick = () => kirim({cmd:'buka', idAkun:a.id});
      box.appendChild(el);
    }
  } catch (e) {
    document.getElementById('kunciBox').style.display = 'block';
    document.getElementById('meta').textContent = 'Kunci salah / koneksi terputus';
  }
}
muat();
setInterval(muat, 10000);
</script>
</body>
</html>"##;
