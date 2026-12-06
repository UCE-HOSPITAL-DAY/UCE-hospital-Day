import { isTauri } from '@tauri-apps/api/core'
import type { PlatformAdapter } from './platform-adapter'
import { tauriPlatformAdapter } from './tauri-platform-adapter'
import { webPlatformAdapter } from './web-platform-adapter'

/** Picks the adapter for the runtime: the Tauri desktop shell or a regular browser. */
export function selectPlatformAdapter(): PlatformAdapter {
  return isTauri() ? tauriPlatformAdapter : webPlatformAdapter
}
