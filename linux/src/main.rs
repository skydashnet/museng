mod app;
mod data;
mod inti;
mod sesi;
mod tema;
mod ui;

use gtk::{gio, glib};
use gtk::prelude::*;

fn main() -> glib::ExitCode {
    // Renderer Cairo menghemat ~150-200 MB RAM dibandingkan ngl/vulkan di Linux
    if std::env::var_os("GSK_RENDERER").is_none() {
        // SAFETY: Dipanggil di awal main sebelum GTK atau thread lain dibuat
        unsafe {
            std::env::set_var("GSK_RENDERER", "cairo");
        }
    }
    let mut builder = gtk::Application::builder()
        .application_id("id.skydash.musevault.linux");
    if std::env::var_os("SKYMUSE_NON_UNIQUE").is_some() {
        builder = builder.flags(gio::ApplicationFlags::NON_UNIQUE);
    }
    let aplikasi = builder.build();

    aplikasi.connect_activate(|app| {
        app::jalankan_jendela_utama(app);
    });

    aplikasi.run()
}
