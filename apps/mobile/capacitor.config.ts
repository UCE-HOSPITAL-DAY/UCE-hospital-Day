import type { CapacitorConfig } from '@capacitor/cli'

// CAPACITOR_DEV=true is ONLY for testing in the emulator with Keycloak running on your PC (http)

declare const process: { env: Record<string, string | undefined> }

const isLocalTest = process.env.CAPACITOR_DEV === 'true'

const config: CapacitorConfig = {
  appId: 'com.uce.dayhospital',
  appName: 'UCE Day Hospital',
  webDir: '../host/dist',
  ...(isLocalTest
    ? { server: { cleartext: true }, android: { allowMixedContent: true } }
    : {}),
}

export default config