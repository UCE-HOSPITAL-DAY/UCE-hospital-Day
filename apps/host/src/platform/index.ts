import { isTauri } from '@tauri-apps/api/core'
import { Capacitor } from '@capacitor/core'
import { webPlatformAdapter } from '@uce/shared'
import type { PlatformAdapter } from '@uce/shared'
import { capacitorPlatformAdapter } from './capacitor-platform-adapter'
import { tauriPlatformAdapter } from './tauri-platform-adapter'

/** In the desktop shell, use Tauri; in the Android app, Capacitor; in the browser, the web adapter. */
function detectPlatformAdapter(): PlatformAdapter {
  if (isTauri()) return tauriPlatformAdapter
  if (Capacitor.isNativePlatform()) return capacitorPlatformAdapter
  return webPlatformAdapter
}

export const platformAdapter: PlatformAdapter = detectPlatformAdapter()
