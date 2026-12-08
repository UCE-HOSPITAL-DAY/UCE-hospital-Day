import { Browser } from '@capacitor/browser'
import { webPlatformAdapter } from '@uce/shared'
import type { PlatformAdapter } from '@uce/shared'

/** Everything that changes when the web runs inside an Android app (Capacitor) */
export const capacitorPlatformAdapter: PlatformAdapter = {
  platform: 'mobile',
  
  tokenStorage: webPlatformAdapter.tokenStorage,
  getSignInRedirectUri: () => 'com.uce.dayhospital:/oauth2redirect',
  openExternalLink: async (url) => {
    await Browser.open({ url })
  },
}