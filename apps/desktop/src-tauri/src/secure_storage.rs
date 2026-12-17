//! Session storage for the desktop client.
//!
//! The OIDC user (access, refresh and ID tokens) is larger than the ~2560 bytes
//! Windows Credential Manager allows per secret. The operating-system credential
//! store (Credential Manager, macOS Keychain or Secret Service) therefore keeps
//! only a random AES-256 key, and the session is stored encrypted with AES-GCM in
//! the app's local data directory. Without that key the file cannot be read.
//!
//! The webview can only use the key of the desktop OIDC user: the credential it
//! reaches in the operating-system store is fixed here, never chosen by the caller.

use std::collections::BTreeMap;
use std::fs;
use std::io::ErrorKind;
use std::path::PathBuf;
use std::sync::Mutex;

use aes_gcm::aead::{Aead, Generate, Key, KeyInit, Payload};
use aes_gcm::{Aes256Gcm, Nonce};
use tauri::State;

/// Credential in the operating-system store that holds the encryption key.
const KEYRING_SERVICE: &str = "com.uce.dayhospital.desktop";
const KEYRING_USER: &str = "session-encryption-key";

const SESSION_FILE: &str = "session.bin";
/// Associated data: binds the ciphertext to this format.
const FORMAT_AAD: &[u8] = b"uce-day-hospital-session-v1";
const NONCE_LEN: usize = 12;
const KEY_LEN: usize = 32;

/// Only the user record that oidc-client-ts writes for the desktop client is accepted.
const ALLOWED_KEY_PREFIX: &str = "oidc.user:";
const ALLOWED_KEY_SUFFIX: &str = ":hospital-desktop";
const MAX_KEY_LEN: usize = 512;
const MAX_VALUE_LEN: usize = 64 * 1024;

/// Where the encryption key lives. The operating-system store in the app; memory in tests.
pub trait KeyStore: Send + Sync {
  fn load(&self) -> Result<Option<Vec<u8>>, String>;
  fn save(&self, key: &[u8]) -> Result<(), String>;
  fn delete(&self) -> Result<(), String>;
}

/// Windows Credential Manager, macOS Keychain or Secret Service, through `keyring`.
pub struct OsKeyStore {
  service: &'static str,
  user: &'static str,
}

impl OsKeyStore {
  /// The credential of this app. Fixed: never derived from input sent by the webview.
  pub fn app() -> Self {
    Self { service: KEYRING_SERVICE, user: KEYRING_USER }
  }

  fn entry(&self) -> Result<keyring::Entry, String> {
    keyring::Entry::new(self.service, self.user).map_err(|error| error.to_string())
  }
}

impl KeyStore for OsKeyStore {
  fn load(&self) -> Result<Option<Vec<u8>>, String> {
    match self.entry()?.get_secret() {
      Ok(secret) => Ok(Some(secret)),
      Err(keyring::Error::NoEntry) => Ok(None),
      Err(error) => Err(error.to_string()),
    }
  }

  fn save(&self, key: &[u8]) -> Result<(), String> {
    self.entry()?.set_secret(key).map_err(|error| error.to_string())
  }

  fn delete(&self) -> Result<(), String> {
    match self.entry()?.delete_credential() {
      Ok(()) | Err(keyring::Error::NoEntry) => Ok(()),
      Err(error) => Err(error.to_string()),
    }
  }
}

/// Encrypted key-value store for the session.
pub struct SessionVault {
  file: PathBuf,
  keys: Box<dyn KeyStore>,
  lock: Mutex<()>,
}

impl SessionVault {
  pub fn new(directory: PathBuf, keys: Box<dyn KeyStore>) -> Self {
    Self { file: directory.join(SESSION_FILE), keys, lock: Mutex::new(()) }
  }

  pub fn get(&self, key: &str) -> Result<Option<String>, String> {
    validate_key(key)?;
    let _guard = self.lock.lock().map_err(|error| error.to_string())?;
    Ok(self.read()?.remove(key))
  }

  pub fn set(&self, key: &str, value: String) -> Result<(), String> {
    validate_key(key)?;
    if value.len() > MAX_VALUE_LEN {
      return Err("The session value is too large".into());
    }
    let _guard = self.lock.lock().map_err(|error| error.to_string())?;
    let mut entries = self.read()?;
    entries.insert(key.to_owned(), value);
    self.write(&entries)
  }

  /// Removes the value. Removing the last one deletes the file and the encryption key.
  pub fn remove(&self, key: &str) -> Result<(), String> {
    validate_key(key)?;
    let _guard = self.lock.lock().map_err(|error| error.to_string())?;
    let mut entries = self.read()?;
    entries.remove(key);
    if entries.is_empty() { self.clear() } else { self.write(&entries) }
  }

  fn read(&self) -> Result<BTreeMap<String, String>, String> {
    let sealed = match fs::read(&self.file) {
      Ok(bytes) => bytes,
      Err(error) if error.kind() == ErrorKind::NotFound => return Ok(BTreeMap::new()),
      Err(error) => return Err(error.to_string()),
    };
    let entries = self
      .keys
      .load()?
      .and_then(|key| open(&key, &sealed))
      .and_then(|plain| serde_json::from_slice(&plain).ok());
    match entries {
      Some(entries) => Ok(entries),
      // Lost key, tampered or unreadable file: discard it; the user signs in again.
      None => self.clear().map(|()| BTreeMap::new()),
    }
  }

  fn write(&self, entries: &BTreeMap<String, String>) -> Result<(), String> {
    let key = match self.keys.load()? {
      Some(key) if key.len() == KEY_LEN => key,
      _ => {
        let key = Key::<Aes256Gcm>::generate().to_vec();
        self.keys.save(&key)?;
        key
      }
    };
    let plain = serde_json::to_vec(entries).map_err(|error| error.to_string())?;
    let sealed = seal(&key, &plain)?;

    if let Some(directory) = self.file.parent() {
      fs::create_dir_all(directory).map_err(|error| error.to_string())?;
    }
    // Write and rename, so a crash never leaves a half-written file.
    let temporary = self.file.with_extension("tmp");
    fs::write(&temporary, sealed).map_err(|error| error.to_string())?;
    fs::rename(&temporary, &self.file).map_err(|error| error.to_string())
  }

  fn clear(&self) -> Result<(), String> {
    match fs::remove_file(&self.file) {
      Ok(()) => {}
      Err(error) if error.kind() == ErrorKind::NotFound => {}
      Err(error) => return Err(error.to_string()),
    }
    self.keys.delete()
  }
}

/// Encrypts with a fresh random nonce; the output is `nonce || ciphertext`.
fn seal(key: &[u8], plain: &[u8]) -> Result<Vec<u8>, String> {
  let cipher = Aes256Gcm::new_from_slice(key).map_err(|error| error.to_string())?;
  let nonce = Nonce::generate();
  let ciphertext = cipher
    .encrypt(&nonce, Payload { msg: plain, aad: FORMAT_AAD })
    .map_err(|error| error.to_string())?;
  let mut sealed = nonce.to_vec();
  sealed.extend_from_slice(&ciphertext);
  Ok(sealed)
}

/// Decrypts `nonce || ciphertext`. Returns `None` if the key is wrong or the data was changed.
fn open(key: &[u8], sealed: &[u8]) -> Option<Vec<u8>> {
  if sealed.len() < NONCE_LEN {
    return None;
  }
  let cipher = Aes256Gcm::new_from_slice(key).ok()?;
  let (nonce, ciphertext) = sealed.split_at(NONCE_LEN);
  let nonce = Nonce::try_from(nonce).ok()?;
  cipher.decrypt(&nonce, Payload { msg: ciphertext, aad: FORMAT_AAD }).ok()
}

/// Accepts only `oidc.user:<http(s) authority>:hospital-desktop`.
fn validate_key(key: &str) -> Result<(), String> {
  let allowed = key.len() <= MAX_KEY_LEN
    && key.len() > ALLOWED_KEY_PREFIX.len() + ALLOWED_KEY_SUFFIX.len()
    && key.starts_with(ALLOWED_KEY_PREFIX)
    && key.ends_with(ALLOWED_KEY_SUFFIX)
    && {
      let authority = &key[ALLOWED_KEY_PREFIX.len()..key.len() - ALLOWED_KEY_SUFFIX.len()];
      (authority.starts_with("https://") || authority.starts_with("http://"))
        && !authority.chars().any(|character| character.is_whitespace() || character.is_control())
    };
  if allowed { Ok(()) } else { Err("This storage key is not allowed".into()) }
}

#[tauri::command]
pub fn secure_storage_get(vault: State<'_, SessionVault>, key: String) -> Result<Option<String>, String> {
  vault.get(&key)
}

#[tauri::command]
pub fn secure_storage_set(vault: State<'_, SessionVault>, key: String, value: String) -> Result<(), String> {
  vault.set(&key, value)
}

#[tauri::command]
pub fn secure_storage_remove(vault: State<'_, SessionVault>, key: String) -> Result<(), String> {
  vault.remove(&key)
}

#[cfg(test)]
mod tests {
  use super::*;
  use std::sync::Arc;

  const USER_KEY: &str = "oidc.user:http://localhost:8081/realms/uce-day-hospital:hospital-desktop";
  const USER_VALUE: &str = "{\"access_token\":\"secret-access-token\",\"refresh_token\":\"secret-refresh\"}";

  /// In-memory stand-in for the operating-system credential store.
  #[derive(Clone, Default)]
  struct MemoryKeyStore(Arc<Mutex<Option<Vec<u8>>>>);

  impl KeyStore for MemoryKeyStore {
    fn load(&self) -> Result<Option<Vec<u8>>, String> {
      Ok(self.0.lock().unwrap().clone())
    }
    fn save(&self, key: &[u8]) -> Result<(), String> {
      *self.0.lock().unwrap() = Some(key.to_vec());
      Ok(())
    }
    fn delete(&self) -> Result<(), String> {
      *self.0.lock().unwrap() = None;
      Ok(())
    }
  }

  /// Temporary directory removed when the test ends.
  struct TestDirectory(PathBuf);

  impl TestDirectory {
    fn new(name: &str) -> Self {
      let path = std::env::temp_dir().join(format!("uce-session-vault-{}-{name}", std::process::id()));
      let _ = fs::remove_dir_all(&path);
      Self(path)
    }
  }

  impl Drop for TestDirectory {
    fn drop(&mut self) {
      let _ = fs::remove_dir_all(&self.0);
    }
  }

  fn vault(directory: &TestDirectory, keys: &MemoryKeyStore) -> SessionVault {
    SessionVault::new(directory.0.clone(), Box::new(keys.clone()))
  }

  #[test]
  fn stores_reads_and_removes_the_session() {
    let directory = TestDirectory::new("round-trip");
    let keys = MemoryKeyStore::default();
    let vault = vault(&directory, &keys);

    assert_eq!(vault.get(USER_KEY), Ok(None));
    vault.set(USER_KEY, USER_VALUE.into()).unwrap();
    assert_eq!(vault.get(USER_KEY), Ok(Some(USER_VALUE.into())));

    vault.remove(USER_KEY).unwrap();
    assert_eq!(vault.get(USER_KEY), Ok(None));
    assert!(!directory.0.join(SESSION_FILE).exists());
    assert_eq!(keys.load(), Ok(None));
  }

  #[test]
  fn the_file_is_encrypted_and_the_key_is_in_the_key_store() {
    let directory = TestDirectory::new("encrypted");
    let keys = MemoryKeyStore::default();
    vault(&directory, &keys).set(USER_KEY, USER_VALUE.into()).unwrap();

    let sealed = fs::read(directory.0.join(SESSION_FILE)).unwrap();
    assert!(!String::from_utf8_lossy(&sealed).contains("secret-access-token"));
    assert_eq!(keys.load().unwrap().map(|key| key.len()), Some(KEY_LEN));
  }

  #[test]
  fn the_session_survives_a_restart() {
    let directory = TestDirectory::new("restart");
    let keys = MemoryKeyStore::default();
    vault(&directory, &keys).set(USER_KEY, USER_VALUE.into()).unwrap();

    assert_eq!(vault(&directory, &keys).get(USER_KEY), Ok(Some(USER_VALUE.into())));
  }

  #[test]
  fn a_lost_key_or_a_tampered_file_discards_the_session() {
    let directory = TestDirectory::new("discard");
    let keys = MemoryKeyStore::default();
    let vault = vault(&directory, &keys);

    vault.set(USER_KEY, USER_VALUE.into()).unwrap();
    keys.delete().unwrap();
    assert_eq!(vault.get(USER_KEY), Ok(None));
    assert!(!directory.0.join(SESSION_FILE).exists());

    vault.set(USER_KEY, USER_VALUE.into()).unwrap();
    let file = directory.0.join(SESSION_FILE);
    let mut sealed = fs::read(&file).unwrap();
    let last = sealed.len() - 1;
    sealed[last] ^= 1;
    fs::write(&file, sealed).unwrap();
    assert_eq!(vault.get(USER_KEY), Ok(None));
  }

  #[test]
  fn rejects_keys_the_app_does_not_use() {
    let directory = TestDirectory::new("keys");
    let vault = vault(&directory, &MemoryKeyStore::default());

    for key in [
      "",
      "oidc.user:hospital-desktop",
      "oidc.user::hospital-desktop",
      "oidc.user:http://localhost:8081/realms/uce-day-hospital:hospital-web",
      "oidc.user:file:///C:/secrets:hospital-desktop",
      "oidc.user:http://evil host:hospital-desktop",
      "github.com/credentials",
      "session-encryption-key",
    ] {
      assert!(vault.get(key).is_err(), "{key} must be rejected");
      assert!(vault.set(key, "x".into()).is_err(), "{key} must be rejected");
      assert!(vault.remove(key).is_err(), "{key} must be rejected");
    }
    let too_long = format!("oidc.user:https://{}:hospital-desktop", "a".repeat(MAX_KEY_LEN));
    assert!(vault.get(&too_long).is_err());
    assert!(vault.get("oidc.user:https://auth.example.com/realms/uce-day-hospital:hospital-desktop").is_ok());
  }

  /// Uses the real operating-system store with a test-only credential.
  /// Run with `cargo test -- --ignored`.
  #[test]
  #[ignore = "writes to the operating-system credential store"]
  fn the_os_key_store_round_trip() {
    let store = OsKeyStore { service: "com.uce.dayhospital.desktop.test", user: "round-trip" };
    let key = Key::<Aes256Gcm>::generate().to_vec();

    store.save(&key).unwrap();
    assert_eq!(store.load(), Ok(Some(key)));
    store.delete().unwrap();
    assert_eq!(store.load(), Ok(None));
  }

  #[test]
  fn rejects_oversized_values() {
    let directory = TestDirectory::new("size");
    let vault = vault(&directory, &MemoryKeyStore::default());
    assert!(vault.set(USER_KEY, "x".repeat(MAX_VALUE_LEN + 1)).is_err());
  }
}
