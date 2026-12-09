import { Capacitor } from '@capacitor/core'
import { webPlatformAdapter } from '@uce/shared'
import type { PlatformAdapter } from '@uce/shared'
import { capacitorPlatformAdapter } from './capacitor-platform-adapter'

/** In the Android app, use Capacitor; in the browser, use the web adapter */
export const platformAdapter: PlatformAdapter = Capacitor.isNativePlatform()
  ? capacitorPlatformAdapter
  : webPlatformAdapter