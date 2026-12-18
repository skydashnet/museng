mod app;
mod data;
mod inti;
mod sesi;
mod tema;
mod ui;

use gtk::glib;
use gtk::prelude::*;

fn main() -> glib::ExitCode {
    let aplikasi = gtk::Application::builder()
        .application_id("id.skydash.musevault.linux")
        .build();

    aplikasi.connect_activate(|app| {
        app::jalankan_jendela_utama(app);
    });

    aplikasi.run()
}
