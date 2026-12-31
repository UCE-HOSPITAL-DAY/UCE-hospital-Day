import { alpha, createTheme } from '@mui/material/styles'
import { appointmentStatusColors, colors, shape, typography, SPACING_UNIT } from '@uce/shared'

export const focusRing = { outer: colors.actionBlue, inner: colors.surface } as const

export const focusRingStyles = {
  outline: `3px solid ${focusRing.outer}`,
  outlineOffset: 2,
  boxShadow: `0 0 0 2px ${focusRing.inner}`,
} as const

export const theme = createTheme({
  palette: {
    primary: { main: colors.primaryBlue, light: colors.lightBlue, dark: colors.darkBlue, contrastText: colors.surface },
    secondary: { main: colors.institutionalGold, contrastText: colors.darkBlue },
    info: { main: colors.actionBlue },
    success: { main: appointmentStatusColors.ATTENDED.background },
    error: { main: appointmentStatusColors.CANCELLED.background },
    warning: { main: appointmentStatusColors.PENDING.text, light: appointmentStatusColors.PENDING.background },
    background: { default: colors.background, paper: colors.surface },
    text: { primary: colors.textPrimary, secondary: colors.textSecondary },
    divider: colors.lightBlue,
    action: { selected: alpha(colors.actionBlue, 0.12) },
  },
  typography: {
    fontFamily: typography.fontFamily,
    h1: { fontSize: typography.fontSize.pageTitle, fontWeight: 600, lineHeight: 1.2 },
    h2: { fontSize: typography.fontSize.sectionTitle, fontWeight: 600, lineHeight: 1.3 },
    h3: { fontSize: typography.fontSize.cardTitle, fontWeight: 600, lineHeight: 1.3 },
    body1: { fontSize: typography.fontSize.body },
    body2: { fontSize: typography.fontSize.bodySmall },
    button: { textTransform: 'none', fontWeight: 600 },
  },
  spacing: SPACING_UNIT,
  shape: { borderRadius: shape.radius.control },
  components: {
    MuiCssBaseline: {
      styleOverrides: {
        'a:focus-visible, button:focus-visible, [role="button"]:focus-visible': focusRingStyles,
      },
    },
    MuiButton: {
      defaultProps: { disableElevation: true },
      styleOverrides: {
        root: {
          minHeight: 44,
          paddingInline: SPACING_UNIT * 2.5,
          '&.Mui-focusVisible': { boxShadow: `0 0 0 2px ${focusRing.inner}` },
        },
      },
    },
    // The tab list clips what is outside each tab, so the focus ring is drawn inside it.
    MuiTab: { styleOverrides: { root: { '&.Mui-focusVisible': { outlineOffset: -3, boxShadow: 'none' } } } },
    MuiIconButton: { styleOverrides: { root: { minWidth: 44, minHeight: 44 } } },
    MuiPaper: { styleOverrides: { rounded: { borderRadius: shape.radius.card } } },
    MuiChip: { styleOverrides: { root: { borderRadius: shape.radius.pill, fontWeight: 600 } } },
    MuiOutlinedInput: { styleOverrides: { root: { minHeight: 44 } } },
  },
})
