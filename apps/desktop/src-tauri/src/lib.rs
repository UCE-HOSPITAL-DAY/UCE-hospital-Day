/// Starts the desktop shell. The window loads the apps/host build (or its Vite
/// dev server in development); no screens are defined here.
#[cfg_attr(mobile, tauri::mobile_entry_point)]
pub fn run() {
  tauri::Builder::default()
    .run(tauri::generate_context!())
    .expect("error while running the UCE Day Hospital desktop client");
}
