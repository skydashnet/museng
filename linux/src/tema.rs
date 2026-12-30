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
    pub bayangan_manga: (f64, f64, f64),
    pub aksen_utama: (f64, f64, f64),
    pub aksen_tint: (f64, f64, f64),
    pub batas_halus: (f64, f64, f64),
    pub hijau_teks: (f64, f64, f64),
    pub amber_teks: (f64, f64, f64),
    pub merah_teks: (f64, f64, f64),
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
            kartu_utama: (0.063, 0.063, 0.078),
            kartu_sekunder: (0.102, 0.102, 0.125),
            teks_utama: (0.961, 0.941, 0.894),
            teks_sekunder: (0.702, 0.675, 0.627),
            tinta_panel: (0.941, 0.918, 0.878),
            bayangan_manga: (0.176, 0.169, 0.153),
            aksen_utama: (0.902, 0.224, 0.275),
            aksen_tint: (0.424, 0.651, 0.804),
            batas_halus: (0.227, 0.220, 0.204),
            hijau_teks: (0.298, 0.686, 0.463),
            amber_teks: (0.914, 0.706, 0.298),
            merah_teks: (1.0, 0.420, 0.420),
        }
    } else {
        TokenWarnaCanvas {
            gelap: false,
            latar_utama: (0.953, 0.929, 0.878),
            kartu_utama: (1.0, 0.988, 0.957),
            kartu_sekunder: (0.906, 0.875, 0.804),
            teks_utama: (0.043, 0.043, 0.055),
            teks_sekunder: (0.290, 0.275, 0.243),
            tinta_panel: (0.043, 0.043, 0.055),
            bayangan_manga: (0.043, 0.043, 0.055),
            aksen_utama: (0.839, 0.157, 0.157),
            aksen_tint: (0.114, 0.306, 0.537),
            batas_halus: (0.796, 0.749, 0.651),
            hijau_teks: (0.106, 0.420, 0.227),
            amber_teks: (0.706, 0.325, 0.035),
            merah_teks: (0.757, 0.071, 0.122),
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
        aksen_tint,
        hijau,
        merah_teks,
    ) = if gelap {
        (
            "#000000", "#101014", "#1A1A20", "#F5F0E4", "#B3ACA0", "#F0EAE0", "#2D2B27",
            "#E63946", "#6CA6CD", "#4CAF76", "#FF6B6B",
        )
    } else {
        (
            "#F3EDE0", "#FFFCF4", "#E7DFCD", "#0B0B0E", "#4A463E", "#0B0B0E", "#0B0B0E",
            "#D62828", "#1D4E89", "#1B6B3A", "#C1121F",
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
    font-size: 27px;
    font-weight: 900;
    letter-spacing: -0.6px;
}}
.subjudul-bagian {{
    color: {teks_utama};
    font-size: 15px;
    font-weight: 800;
}}
.manga-tag-merah {{
    background-color: {aksen};
    color: #FFFFFF;
    border: 1.3px solid {tinta};
    font-size: 10px;
    font-weight: 900;
    padding: 2px 8px;
    border-radius: 3px;
}}
.manga-tag-gelap {{
    background-color: {tinta};
    color: {bg_kartu};
    font-size: 10px;
    font-weight: 900;
    padding: 2px 8px;
    border-radius: 3px;
}}
.kartu-manga {{
    background-color: {bg_kartu};
    border: 1.8px solid {tinta};
    border-radius: 4px;
    box-shadow: 4px 4px 0px {bayangan};
    padding: 14px;
}}
.kartu-manga-aktif {{
    background-color: {bg_kartu};
    border: 2.2px solid {aksen};
    border-radius: 4px;
    box-shadow: 4px 4px 0px {aksen};
    padding: 14px;
}}
.kartu-sekunder {{
    background-color: {bg_sekunder};
    border: 1.5px solid {tinta};
    border-radius: 4px;
    padding: 10px;
}}
.kartu-tracker-dalam {{
    background-color: {bg_sekunder};
    border: 1.5px solid {tinta};
    border-radius: 4px;
    padding: 10px;
}}
.btn-transparan, menubutton.btn-transparan > button {{
    background-color: transparent;
    background-image: none;
    border: none;
    box-shadow: none;
    padding: 4px;
    min-width: 0;
    min-height: 0;
    transition: transform 120ms cubic-bezier(0.22, 1, 0.36, 1), opacity 120ms ease;
}}
.btn-transparan:hover, menubutton.btn-transparan > button:hover {{
    opacity: 0.90;
    transform: scale(1.03);
}}
.btn-transparan:active, menubutton.btn-transparan > button:active {{
    transform: scale(0.94);
}}
.btn-utama {{
    background-color: {aksen};
    background-image: none;
    color: #FFFFFF;
    border: 1.8px solid {tinta};
    border-radius: 4px;
    font-weight: 900;
    padding: 9px 15px;
    box-shadow: 3px 3px 0px {bayangan};
    transition: transform 120ms cubic-bezier(0.22, 1, 0.36, 1), opacity 120ms ease;
}}
.btn-utama:hover {{
    opacity: 0.94;
    transform: translate(-1px, -1px);
}}
.btn-utama:active {{
    transform: translate(2px, 2px);
    box-shadow: 1px 1px 0px {bayangan};
}}
.btn-tinta {{
    background-color: {tinta};
    background-image: none;
    color: {bg_kartu};
    border: 1.8px solid {tinta};
    border-radius: 4px;
    font-weight: 900;
    padding: 8px 14px;
}}
.btn-sekunder {{
    background-color: {bg_kartu};
    background-image: none;
    color: {teks_utama};
    border: 1.6px solid {tinta};
    border-radius: 4px;
    font-weight: 800;
    padding: 7px 12px;
    box-shadow: 2.5px 2.5px 0px {bayangan};
    transition: transform 120ms cubic-bezier(0.22, 1, 0.36, 1), opacity 120ms ease;
}}
.btn-sekunder:hover {{
    transform: translate(-1px, -1px);
}}
.btn-sekunder:active {{
    transform: translate(2px, 2px);
    box-shadow: 1px 1px 0px {bayangan};
}}
.btn-bahaya {{
    background-color: {bg_kartu};
    background-image: none;
    color: {merah_teks};
    border: 1.6px solid {merah_teks};
    border-radius: 4px;
    font-weight: 800;
    padding: 7px 12px;
    transition: transform 120ms cubic-bezier(0.22, 1, 0.36, 1), opacity 120ms ease;
}}
.btn-bahaya:active {{
    transform: translate(1.5px, 1.5px);
}}
.teks-hijau {{
    color: {hijau};
    font-weight: 800;
}}
.teks-biru {{
    color: {aksen_tint};
    font-weight: 800;
}}
.teks-merah {{
    color: {merah_teks};
    font-weight: 800;
}}
.bubble-boss {{
    background-color: #141418;
    color: #FFFFFF;
    border: 2px solid {aksen};
    border-radius: 4px;
    box-shadow: 3px 3px 0px {bayangan};
    padding: 12px;
}}
.bubble-tim {{
    background-color: {bg_kartu};
    color: {teks_utama};
    border: 1.8px solid {tinta};
    border-radius: 4px;
    box-shadow: 3px 3px 0px {bayangan};
    padding: 12px;
}}
.pembatas-ronde {{
    background-color: {bg_sekunder};
    color: {teks_utama};
    border: 1.4px solid {tinta};
    border-radius: 2px;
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
    border-radius: 4px;
    box-shadow: 4px 4px 0px {aksen};
    padding: 9px 16px;
    font-weight: 800;
}}
progressbar trough {{
    min-height: 7px;
    background-color: {bg_kartu};
    border: 1px solid {tinta};
    border-radius: 4px;
}}
progressbar.bar-hijau progress {{
    min-height: 7px;
    background-color: {hijau};
    border-radius: 3px;
}}
progressbar.bar-biru progress {{
    min-height: 5px;
    background-color: {aksen_tint};
    border-radius: 3px;
}}
progressbar.bar-merah progress {{
    min-height: 7px;
    background-color: {aksen};
    border-radius: 3px;
}}
entry, textview {{
    background-color: {bg_sekunder};
    color: {teks_utama};
    border: 1.6px solid {tinta};
    border-radius: 4px;
    padding: 6px;
}}
"#
    );

    provider.load_from_string(&css);
}
