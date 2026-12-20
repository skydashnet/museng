mod app;
mod data;
mod inti;
mod sesi;
mod tema;
mod ui;

use gtk::{gio, glib};
use gtk::prelude::*;

fn main() -> glib::ExitCode {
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
