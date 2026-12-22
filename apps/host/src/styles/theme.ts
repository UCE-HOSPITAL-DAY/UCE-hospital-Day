import { alpha, createTheme } from '@mui/material/styles'
import { colors, shape, typography, SPACING_UNIT } from '@uce/shared'

const focusRing = `3px solid ${colors.actionBlue}`

export const theme = createTheme({
  palette: {
    primary: { main: colors.primaryBlue, light: colors.lightBlue, dark: colors.darkBlue, contrastText: colors.surface },
    secondary: { main: colors.institutionalGold, contrastText: colors.darkBlue },
    info: { main: colors.actionBlue },
    success: { main: '#1E7B4F' },
    error: { main: '#B42318' },
    warning: { main: '#7A4B00', light: '#FFF4D6' },
    background: { default: colors.background, paper: colors.surface },
    text: { primary: colors.textPrimary, secondary: colors.textSecondary },
    divider: '#E1E5EC',
    action: { selected: alpha(colors.actionBlue, 0.12) },
  },
  typography: {
    fontFamily: typography.fontFamily,
    h1: { fontSize: typography.fontSize.pageTitle, fontWeight: 600, lineHeight: 1.2 },
    h2: { fontSize: typography.fontSize.sectionTitle, fontWeight: 600, lineHeight: 1.3 },
    h3: { fontSize: 18, fontWeight: 600, lineHeight: 1.3 },
    body1: { fontSize: typography.fontSize.body },
    body2: { fontSize: typography.fontSize.bodySmall },
    button: { textTransform: 'none', fontWeight: 600 },
  },
  spacing: SPACING_UNIT,
  shape: { borderRadius: shape.radius.control },
  components: {
    MuiCssBaseline: {
      styleOverrides: {
        'a:focus-visible, button:focus-visible, [role="button"]:focus-visible': {
          outline: focusRing,
          outlineOffset: 2,
        },
      },
    },
    MuiButton: {
      defaultProps: { disableElevation: true },
      styleOverrides: {
        root: { minHeight: 44, paddingInline: SPACING_UNIT * 2.5 },
      },
    },
    MuiIconButton: { styleOverrides: { root: { minWidth: 44, minHeight: 44 } } },
    MuiPaper: { styleOverrides: { rounded: { borderRadius: shape.radius.card } } },
    MuiChip: { styleOverrides: { root: { borderRadius: shape.radius.pill, fontWeight: 600 } } },
    MuiOutlinedInput: { styleOverrides: { root: { minHeight: 44 } } },
  },
})
