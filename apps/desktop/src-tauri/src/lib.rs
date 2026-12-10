mod loopback;
mod secure_storage;

use tauri::Manager;

/// Starts the desktop shell. The window loads the apps/host build (or its Vite
/// dev server in development); no screens are defined here.
#[cfg_attr(mobile, tauri::mobile_entry_point)]
pub fn run() {
  tauri::Builder::default()
    // Used from Rust only; the webview gets no opener permission.
    .plugin(tauri_plugin_opener::init())
    .manage(loopback::LoopbackState::default())
    .setup(|app| {
      let directory = app.path().app_local_data_dir()?;
      app.manage(secure_storage::SessionVault::new(
        directory,
        Box::new(secure_storage::OsKeyStore::app()),
      ));
      Ok(())
    })
    .invoke_handler(tauri::generate_handler![
      loopback::loopback_listen,
      loopback::loopback_authorize,
      loopback::open_in_system_browser,
      secure_storage::secure_storage_get,
      secure_storage::secure_storage_set,
      secure_storage::secure_storage_remove,
    ])
    .run(tauri::generate_context!())
    .expect("error while running the UCE Day Hospital desktop client");
}
