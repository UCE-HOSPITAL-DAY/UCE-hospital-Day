import { Browser } from '@capacitor/browser'
import { SecureStoragePlugin } from 'capacitor-secure-storage-plugin'
import type { PlatformAdapter, SecureTokenStorage } from '@uce/shared'

/** Store the tokens in the Android Keystore (encrypted by the system). */
const secureTokenStorage: SecureTokenStorage = {
  get: async (key) => {
    try {
      const { value } = await SecureStoragePlugin.get({ key })
      return value
    } catch {
      return null // the key does not yet exist
    }
  },
  set: async (key, value) => {
    await SecureStoragePlugin.set({ key, value })
  },
  remove: async (key) => {
    try {
      await SecureStoragePlugin.remove({ key })
    } catch {
      // it no longer existed: it’s no big deal
    }
  },
}

/** Everything that changes when the web runs inside an Android app (Capacitor). */
export const capacitorPlatformAdapter: PlatformAdapter = {
  platform: 'mobile',
  tokenStorage: secureTokenStorage,
  getSignInRedirectUri: () => 'com.uce.dayhospital:/oauth2redirect',
  openExternalLink: async (url) => {
    await Browser.open({ url })
  },
}