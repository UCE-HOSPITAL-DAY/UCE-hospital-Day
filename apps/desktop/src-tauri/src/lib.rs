mod loopback;

/// Starts the desktop shell. The window loads the apps/host build (or its Vite
/// dev server in development); no screens are defined here.
#[cfg_attr(mobile, tauri::mobile_entry_point)]
pub fn run() {
  tauri::Builder::default()
    // Used from Rust only; the webview gets no opener permission.
    .plugin(tauri_plugin_opener::init())
    .manage(loopback::LoopbackState::default())
    .invoke_handler(tauri::generate_handler![
      loopback::loopback_listen,
      loopback::loopback_authorize,
      loopback::open_in_system_browser,
    ])
    .run(tauri::generate_context!())
    .expect("error while running the UCE Day Hospital desktop client");
}
