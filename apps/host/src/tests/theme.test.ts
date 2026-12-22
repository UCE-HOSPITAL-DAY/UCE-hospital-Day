import { describe, expect, it } from 'vitest'
import { colors, shape, typography } from '@uce/shared'
import { theme } from '../styles/theme'

function luminance(hex: string): number {
  const channels = [1, 3, 5].map((start) => {
    const value = parseInt(hex.slice(start, start + 2), 16) / 255
    return value <= 0.03928 ? value / 12.92 : ((value + 0.055) / 1.055) ** 2.4
  })
  return 0.2126 * channels[0] + 0.7152 * channels[1] + 0.0722 * channels[2]
}

function contrast(a: string, b: string): number {
  const [light, dark] = [luminance(a), luminance(b)].sort((x, y) => y - x)
  return (light + 0.05) / (dark + 0.05)
}

describe('host theme', () => {
  it('takes its palette from the shared design tokens', () => {
    expect(theme.palette.primary.main).toBe(colors.primaryBlue)
    expect(theme.palette.primary.dark).toBe(colors.darkBlue)
    expect(theme.palette.secondary.main).toBe(colors.institutionalGold)
    expect(theme.palette.info.main).toBe(colors.actionBlue)
    expect(theme.palette.background.default).toBe(colors.background)
    expect(theme.palette.background.paper).toBe(colors.surface)
  })

  it('uses the shared typography and spacing', () => {
    expect(theme.typography.fontFamily).toBe(typography.fontFamily)
    expect(theme.typography.h1.fontSize).toBe(typography.fontSize.pageTitle)
    expect(theme.typography.h2.fontSize).toBe(typography.fontSize.sectionTitle)
    expect(theme.spacing(1)).toBe('8px')
  })

  it('uses the shared shape and keeps buttons readable', () => {
    expect(theme.shape.borderRadius).toBe(shape.radius.control)
    expect(theme.typography.button.textTransform).toBe('none')
  })

  it.each([
    ['primary text on the page background', colors.textPrimary, colors.background],
    ['secondary text on the page background', colors.textSecondary, colors.background],
    ['white text on the primary blue', colors.surface, colors.primaryBlue],
    ['white text on the action blue', colors.surface, colors.actionBlue],
    ['dark blue text on the gold', colors.darkBlue, colors.institutionalGold],
  ])('meets WCAG AA contrast for %s', (_name, foreground, background) => {
    expect(contrast(foreground, background)).toBeGreaterThanOrEqual(4.5)
  })
})
