import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'

test('the portal home page is built with its title', async () => {
  const html = await readFile(new URL('../../dist/index.html', import.meta.url), 'utf8')
  assert.match(html, /<h1[^>]*>\s*Hospital del Día UCE\s*<\/h1>/)
})