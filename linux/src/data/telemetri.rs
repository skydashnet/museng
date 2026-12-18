use std::fs;

#[derive(Debug, Clone, Default)]
pub struct TelemetriLinux {
    pub ram_sistem_persen: i32,
    pub ram_terpakai_gb: f32,
    pub ram_total_gb: f32,
    pub rss_aplikasi_mb: f32,
}

pub fn ukur_ram_proses_mb(pid: u64) -> f32 {
    let path = format!("/proc/{pid}/statm");
    let Ok(teks) = fs::read_to_string(path) else {
        return 0.0;
    };
    let pages_rss: u64 = teks
        .split_whitespace()
        .nth(1)
        .and_then(|s| s.parse().ok())
        .unwrap_or(0);
    (pages_rss as f32 * 4096.0) / (1024.0 * 1024.0)
}

pub fn ukur_telemetri_sistem() -> TelemetriLinux {
    let mut mem_total_kb: u64 = 0;
    let mut mem_avail_kb: u64 = 0;
    if let Ok(isi) = fs::read_to_string("/proc/meminfo") {
        for baris in isi.lines() {
            if let Some(rest) = baris.strip_prefix("MemTotal:") {
                mem_total_kb = rest
                    .split_whitespace()
                    .next()
                    .and_then(|s| s.parse().ok())
                    .unwrap_or(0);
            } else if let Some(rest) = baris.strip_prefix("MemAvailable:") {
                mem_avail_kb = rest
                    .split_whitespace()
                    .next()
                    .and_then(|s| s.parse().ok())
                    .unwrap_or(0);
            }
        }
    }
    let terpakai_kb = mem_total_kb.saturating_sub(mem_avail_kb);
    let persen = if mem_total_kb > 0 {
        ((terpakai_kb as f64 / mem_total_kb as f64) * 100.0).round() as i32
    } else {
        0
    };
    let total_gb = mem_total_kb as f32 / (1024.0 * 1024.0);
    let terpakai_gb = terpakai_kb as f32 / (1024.0 * 1024.0);

    let pid_sendiri = std::process::id() as u64;
    let mut rss_mb = ukur_ram_proses_mb(pid_sendiri);
    if let Ok(entri_proc) = fs::read_dir("/proc") {
        for item in entri_proc.flatten() {
            let Some(nama) = item.file_name().to_str().and_then(|s| s.parse::<u64>().ok()) else {
                continue;
            };
            if nama == pid_sendiri {
                continue;
            }
            if let Ok(stat) = fs::read_to_string(item.path().join("stat")) {
                if let Some(pos_akhir) = stat.rfind(')') {
                    let ppid: u64 = stat[pos_akhir + 1..]
                        .split_whitespace()
                        .nth(1)
                        .and_then(|s| s.parse().ok())
                        .unwrap_or(0);
                    if ppid == pid_sendiri {
                        rss_mb += ukur_ram_proses_mb(nama);
                    }
                }
            }
        }
    }

    TelemetriLinux {
        ram_sistem_persen: persen.clamp(0, 100),
        ram_terpakai_gb: terpakai_gb,
        ram_total_gb: total_gb,
        rss_aplikasi_mb: rss_mb,
    }
}
