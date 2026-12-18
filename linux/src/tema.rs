use crate::inti::model::ModeTema;

#[derive(Debug, Clone, Copy)]
pub struct TokenWarnaCanvas {
    pub gelap: bool,
    pub latar_utama: (f64, f64, f64),
    pub kartu_utama: (f64, f64, f64),
    pub kartu_sekunder: (f64, f64, f64),
    pub teks_utama: (f64, f64, f64),
    pub teks_sekunder: (f64, f64, f64),
    pub tinta_panel: (f64, f64, f64),
    pub aksen_utama: (f64, f64, f64),
    pub batas_halus: (f64, f64, f64),
    pub hijau_ok: (f64, f64, f64),
}

pub fn apakah_tema_gelap(mode: ModeTema) -> bool {
    match mode {
        ModeTema::Terang => false,
        ModeTema::Gelap => true,
        ModeTema::Sistem => gtk::Settings::default()
            .is_some_and(|s| s.is_gtk_application_prefer_dark_theme()),
    }
}

pub fn token_canvas(gelap: bool) -> TokenWarnaCanvas {
    if gelap {
        TokenWarnaCanvas {
            gelap: true,
            latar_utama: (0.0, 0.0, 0.0),
            kartu_utama: (0.05, 0.05, 0.06),
            kartu_sekunder: (0.10, 0.10, 0.12),
            teks_utama: (0.96, 0.96, 0.96),
            teks_sekunder: (0.64, 0.65, 0.68),
            tinta_panel: (0.92, 0.92, 0.94),
            aksen_utama: (0.94, 0.27, 0.27),
            batas_halus: (0.20, 0.21, 0.24),
            hijau_ok: (0.13, 0.77, 0.37),
        }
    } else {
        TokenWarnaCanvas {
            gelap: false,
            latar_utama: (0.96, 0.94, 0.90),
            kartu_utama: (1.0, 1.0, 1.0),
            kartu_sekunder: (0.93, 0.90, 0.85),
            teks_utama: (0.08, 0.08, 0.09),
            teks_sekunder: (0.40, 0.38, 0.36),
            tinta_panel: (0.08, 0.08, 0.09),
            aksen_utama: (0.86, 0.15, 0.15),
            batas_halus: (0.82, 0.79, 0.74),
            hijau_ok: (0.07, 0.50, 0.26),
        }
    }
}

pub fn terapkan_css_tema(provider: &gtk::CssProvider, mode: ModeTema) {
    let gelap = apakah_tema_gelap(mode);
    if let Some(st) = gtk::Settings::default() {
        st.set_gtk_application_prefer_dark_theme(gelap);
    }

    let (
        bg_utama,
        bg_kartu,
        bg_sekunder,
        teks_utama,
        teks_sekunder,
        tinta,
        bayangan,
        aksen,
        hijau,
        biru,
    ) = if gelap {
        (
            "#000000", "#0C0C0E", "#16161A", "#F5F5F7", "#9CA3AF", "#F0F0F2", "#26262C",
            "#EF4444", "#22C55E", "#38BDF8",
        )
    } else {
        (
            "#F4EFE6", "#FFFFFF", "#EAE3D5", "#141416", "#645E56", "#141416", "#141416",
            "#DC2626", "#128243", "#0052B4",
        )
    };

    let css = format!(
        r#"
window, .latar-utama {{
    background-color: {bg_utama};
    color: {teks_utama};
    font-family: "Noto Sans", "Inter", sans-serif;
}}
.teks-utama {{
    color: {teks_utama};
}}
.teks-sekunder {{
    color: {teks_sekunder};
    font-size: 12px;
}}
.judul-halaman {{
    color: {teks_utama};
    font-size: 26px;
    font-weight: 900;
    letter-spacing: -0.5px;
}}
.subjudul-bagian {{
    color: {teks_utama};
    font-size: 15px;
    font-weight: 800;
}}
.manga-tag-merah {{
    background-color: {aksen};
    color: #FFFFFF;
    font-size: 10px;
    font-weight: 900;
    padding: 3px 9px;
    border-radius: 4px;
}}
.manga-tag-gelap {{
    background-color: {tinta};
    color: {bg_kartu};
    font-size: 10px;
    font-weight: 900;
    padding: 3px 9px;
    border-radius: 4px;
}}
.kartu-manga {{
    background-color: {bg_kartu};
    border: 2px solid {tinta};
    border-radius: 10px;
    box-shadow: 4px 4px 0px {bayangan};
    padding: 14px;
}}
.kartu-manga-aktif {{
    background-color: {bg_kartu};
    border: 2.4px solid {aksen};
    border-radius: 10px;
    box-shadow: 4px 4px 0px {aksen};
    padding: 14px;
}}
.kartu-sekunder {{
    background-color: {bg_sekunder};
    border: 1.5px solid {tinta};
    border-radius: 8px;
    padding: 10px;
}}
.kartu-fokus {{
    background: linear-gradient(135deg, #09203F 0%, #0D3A6B 65%, #07192F 100%);
    color: #FFFFFF;
    border: 2.4px solid {tinta};
    border-radius: 12px;
    box-shadow: 6px 6px 0px {bayangan};
    padding: 18px;
}}
.sfx-kanji {{
    color: rgba(255, 255, 255, 0.24);
    font-size: 32px;
    font-weight: 900;
}}
.btn-utama {{
    background-color: {aksen};
    background-image: none;
    color: #FFFFFF;
    border: 2px solid {tinta};
    border-radius: 8px;
    font-weight: 800;
    padding: 8px 14px;
    box-shadow: 2px 2px 0px {bayangan};
}}
.btn-utama:hover {{
    opacity: 0.92;
}}
.btn-tinta {{
    background-color: {tinta};
    background-image: none;
    color: {bg_kartu};
    border: 2px solid {tinta};
    border-radius: 8px;
    font-weight: 800;
    padding: 8px 14px;
}}
.btn-sekunder {{
    background-color: {bg_sekunder};
    background-image: none;
    color: {teks_utama};
    border: 1.6px solid {tinta};
    border-radius: 8px;
    font-weight: 700;
    padding: 7px 12px;
}}
.btn-bahaya {{
    background-color: {bg_kartu};
    background-image: none;
    color: {aksen};
    border: 1.6px solid {aksen};
    border-radius: 8px;
    font-weight: 800;
    padding: 7px 12px;
}}
.nav-sidebar {{
    background-color: {bg_kartu};
    border-right: 2px solid {tinta};
    padding: 12px;
}}
.nav-item {{
    background-color: transparent;
    background-image: none;
    color: {teks_utama};
    border: 1.5px solid transparent;
    border-radius: 8px;
    font-weight: 700;
    padding: 10px 12px;
}}
.nav-item:hover {{
    background-color: {bg_sekunder};
}}
.nav-item-aktif {{
    background-color: {tinta};
    background-image: none;
    color: {bg_kartu};
    border: 1.5px solid {tinta};
    border-radius: 8px;
    font-weight: 900;
    padding: 10px 12px;
}}
.nav-item-kantor-aktif {{
    background-color: {aksen};
    background-image: none;
    color: #FFFFFF;
    border: 2px solid {tinta};
    border-radius: 8px;
    font-weight: 900;
    padding: 10px 12px;
}}
.pill-online {{
    background-color: {bg_kartu};
    border: 1.6px solid {tinta};
    border-radius: 999px;
    padding: 4px 10px;
    font-size: 11px;
    font-weight: 800;
}}
.teks-hijau {{
    color: {hijau};
    font-weight: 800;
}}
.teks-biru {{
    color: {biru};
    font-weight: 800;
}}
.teks-merah {{
    color: {aksen};
    font-weight: 800;
}}
.bubble-boss {{
    background-color: #141418;
    color: #FFFFFF;
    border: 2px solid {aksen};
    border-radius: 10px;
    box-shadow: 3px 3px 0px {bayangan};
    padding: 12px;
}}
.bubble-tim {{
    background-color: {bg_kartu};
    color: {teks_utama};
    border: 1.8px solid {tinta};
    border-radius: 10px;
    box-shadow: 3px 3px 0px {bayangan};
    padding: 12px;
}}
.pembatas-ronde {{
    background-color: {bg_sekunder};
    color: {teks_utama};
    border: 1.4px solid {tinta};
    border-radius: 4px;
    padding: 2px 10px;
    font-size: 10px;
    font-weight: 900;
}}
.manga-browser-bar {{
    background-color: {bg_kartu};
    border-bottom: 2px solid {tinta};
}}
.toast-banner {{
    background-color: {tinta};
    color: {bg_kartu};
    border: 2px solid {aksen};
    border-radius: 8px;
    padding: 8px 14px;
    font-weight: 800;
}}
progressbar trough {{
    min-height: 8px;
    background-color: {bg_sekunder};
    border-radius: 4px;
}}
progressbar.bar-hijau progress {{
    min-height: 8px;
    background-color: {hijau};
    border-radius: 4px;
}}
progressbar.bar-biru progress {{
    min-height: 8px;
    background-color: {biru};
    border-radius: 4px;
}}
progressbar.bar-merah progress {{
    min-height: 8px;
    background-color: {aksen};
    border-radius: 4px;
}}
entry, textview {{
    background-color: {bg_sekunder};
    color: {teks_utama};
    border: 1.5px solid {tinta};
    border-radius: 8px;
    padding: 6px;
}}
"#
    );

    provider.load_from_string(&css);
}
