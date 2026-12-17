//! Sign-in through the system browser (RFC 8252 loopback redirect).
//!
//! The React Host asks for a listener on 127.0.0.1 with a port chosen by the
//! operating system, builds the authorization URL with that redirect URI, and
//! asks the shell to open it in the system browser. The listener accepts one
//! callback request and returns its URL to the React Host, where oidc-client-ts
//! validates the state and exchanges the code with PKCE.

use std::io::{BufRead, BufReader, ErrorKind, Write};
use std::net::{TcpListener, TcpStream};
use std::sync::Mutex;
use std::thread;
use std::time::{Duration, Instant};

use tauri::{AppHandle, State};
use tauri_plugin_opener::OpenerExt;

/// Path of the redirect URI; it must match the platform adapter in packages/shared.
const CALLBACK_PATH: &str = "/callback";
/// Time the user has to complete the sign-in in the browser.
const SIGN_IN_TIMEOUT: Duration = Duration::from_secs(300);
const REQUEST_READ_TIMEOUT: Duration = Duration::from_secs(5);
const ACCEPT_POLL_INTERVAL: Duration = Duration::from_millis(100);

const SIGNED_IN_PAGE: &str = "<!DOCTYPE html><html lang=\"en\"><head><meta charset=\"utf-8\">\
<title>UCE Day Hospital</title></head><body style=\"font-family:sans-serif;text-align:center;padding:3rem\">\
<h1>Sign-in complete</h1><p>You can close this tab and return to UCE Day Hospital.</p></body></html>";

/// Listener waiting for the callback of the sign-in in progress.
#[derive(Default)]
pub struct LoopbackState(Mutex<Option<TcpListener>>);

/// Binds a loopback listener on a dynamic port and returns the port.
#[tauri::command]
pub fn loopback_listen(state: State<'_, LoopbackState>) -> Result<u16, String> {
  let listener = TcpListener::bind(("127.0.0.1", 0)).map_err(|error| error.to_string())?;
  let port = listener.local_addr().map_err(|error| error.to_string())?.port();
  // A new sign-in replaces any listener left by an abandoned one.
  *state.0.lock().map_err(|error| error.to_string())? = Some(listener);
  Ok(port)
}

/// Opens the authorization URL in the system browser and waits for the callback.
#[tauri::command]
pub async fn loopback_authorize(
  app: AppHandle,
  state: State<'_, LoopbackState>,
  url: String,
) -> Result<String, String> {
  ensure_web_url(&url)?;
  let listener = state
    .0
    .lock()
    .map_err(|error| error.to_string())?
    .take()
    .ok_or("No sign-in is in progress")?;

  app.opener().open_url(url, None::<&str>).map_err(|error| error.to_string())?;

  tauri::async_runtime::spawn_blocking(move || wait_for_callback(&listener, SIGN_IN_TIMEOUT))
    .await
    .map_err(|error| error.to_string())?
}

/// Opens an http or https URL in the system browser (for example, the Keycloak sign-out page).
#[tauri::command]
pub fn open_in_system_browser(app: AppHandle, url: String) -> Result<(), String> {
  ensure_web_url(&url)?;
  app.opener().open_url(url, None::<&str>).map_err(|error| error.to_string())
}

fn ensure_web_url(url: &str) -> Result<(), String> {
  if url.starts_with("https://") || url.starts_with("http://") {
    Ok(())
  } else {
    Err("Only http and https URLs can be opened".into())
  }
}

/// Accepts connections until one requests the callback path, then returns its full URL.
fn wait_for_callback(listener: &TcpListener, timeout: Duration) -> Result<String, String> {
  let port = listener.local_addr().map_err(|error| error.to_string())?.port();
  listener.set_nonblocking(true).map_err(|error| error.to_string())?;
  let deadline = Instant::now() + timeout;

  loop {
    match listener.accept() {
      Ok((stream, _)) => {
        if let Some(target) = handle_connection(stream) {
          return Ok(format!("http://127.0.0.1:{port}{target}"));
        }
      }
      Err(error) if error.kind() == ErrorKind::WouldBlock => {
        if Instant::now() >= deadline {
          return Err("Sign-in timed out".into());
        }
        thread::sleep(ACCEPT_POLL_INTERVAL);
      }
      Err(error) => return Err(error.to_string()),
    }
  }
}

/// Answers one HTTP request. Returns the request target when it is the callback.
fn handle_connection(mut stream: TcpStream) -> Option<String> {
  stream.set_nonblocking(false).ok()?;
  stream.set_read_timeout(Some(REQUEST_READ_TIMEOUT)).ok()?;

  let mut reader = BufReader::new(&stream);
  let mut request_line = String::new();
  reader.read_line(&mut request_line).ok()?;
  // Read the headers too: closing a socket with unread data can reset the browser's connection.
  let mut header = String::new();
  while reader.read_line(&mut header).is_ok_and(|read| read > 0) && header.trim() != "" {
    header.clear();
  }

  match parse_callback_target(&request_line) {
    Some(target) => {
      respond(&mut stream, "200 OK", SIGNED_IN_PAGE);
      Some(target.to_owned())
    }
    None => {
      respond(&mut stream, "404 Not Found", "");
      None
    }
  }
}

fn respond(stream: &mut TcpStream, status: &str, body: &str) {
  let response = format!(
    "HTTP/1.1 {status}\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: {}\r\nConnection: close\r\n\r\n{body}",
    body.len()
  );
  let _ = stream.write_all(response.as_bytes());
}

/// Returns the target of a `GET /callback` request line, such as `/callback?code=…&state=…`.
fn parse_callback_target(request_line: &str) -> Option<&str> {
  let mut parts = request_line.split_whitespace();
  if parts.next()? != "GET" {
    return None;
  }
  let target = parts.next()?;
  let path = target.split('?').next()?;
  (path == CALLBACK_PATH).then_some(target)
}

#[cfg(test)]
mod tests {
  use super::*;

  #[test]
  fn accepts_the_callback_with_its_query() {
    assert_eq!(
      parse_callback_target("GET /callback?code=abc&state=xyz HTTP/1.1\r\n"),
      Some("/callback?code=abc&state=xyz")
    );
  }

  #[test]
  fn rejects_other_paths_and_methods() {
    assert_eq!(parse_callback_target("GET /favicon.ico HTTP/1.1\r\n"), None);
    assert_eq!(parse_callback_target("GET /callbackx?code=abc HTTP/1.1\r\n"), None);
    assert_eq!(parse_callback_target("POST /callback?code=abc HTTP/1.1\r\n"), None);
    assert_eq!(parse_callback_target(""), None);
  }

  #[test]
  fn only_web_urls_are_opened() {
    assert!(ensure_web_url("https://auth.example.com/realms/x").is_ok());
    assert!(ensure_web_url("http://localhost:8081/realms/x").is_ok());
    assert!(ensure_web_url("file:///C:/Windows/system32/calc.exe").is_err());
  }

  fn send(port: u16, request: &str) -> String {
    let mut stream = TcpStream::connect(("127.0.0.1", port)).unwrap();
    stream.write_all(request.as_bytes()).unwrap();
    let mut response = String::new();
    std::io::Read::read_to_string(&mut stream, &mut response).unwrap();
    response
  }

  #[test]
  fn returns_the_callback_url_and_ignores_other_requests() {
    let listener = TcpListener::bind(("127.0.0.1", 0)).unwrap();
    let port = listener.local_addr().unwrap().port();

    let client = thread::spawn(move || {
      let favicon = send(port, "GET /favicon.ico HTTP/1.1\r\n\r\n");
      let callback = send(port, "GET /callback?code=abc&state=xyz HTTP/1.1\r\n\r\n");
      (favicon, callback)
    });

    let result = wait_for_callback(&listener, Duration::from_secs(5));
    let (favicon, callback) = client.join().unwrap();

    assert_eq!(result, Ok(format!("http://127.0.0.1:{port}/callback?code=abc&state=xyz")));
    assert!(favicon.starts_with("HTTP/1.1 404"));
    assert!(callback.starts_with("HTTP/1.1 200"));
  }

  #[test]
  fn times_out_without_a_callback() {
    let listener = TcpListener::bind(("127.0.0.1", 0)).unwrap();
    assert_eq!(
      wait_for_callback(&listener, Duration::from_millis(200)),
      Err("Sign-in timed out".to_string())
    );
  }
}
