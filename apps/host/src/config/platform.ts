import { selectPlatformAdapter } from '@uce/shared'

/** Adapter for the runtime: the Tauri desktop shell or a regular browser. */
export const platformAdapter = selectPlatformAdapter()
