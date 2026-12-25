import { defineConfig } from '@playwright/test'

export default defineConfig({
  testDir: 'tests',
  timeout: 45000,
  use: {
    baseURL: process.env.BASE_URL || 'http://127.0.0.1:8080',
    channel: process.env.BROWSER_CHANNEL || undefined,
    viewport: { width: 1366, height: 960 }
  }
})
