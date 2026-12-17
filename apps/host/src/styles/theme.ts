import { createTheme } from '@mui/material/styles'
import { colors, typography, SPACING_UNIT } from '@uce/shared'

export const theme = createTheme({
  palette: {
    primary: { main: colors.primaryBlue, dark: colors.darkBlue },
    secondary: { main: colors.institutionalGold },
    info: { main: colors.actionBlue },
    background: { default: colors.background, paper: colors.surface },
    text: { primary: colors.textPrimary, secondary: colors.textSecondary },
  },
  typography: {
    fontFamily: typography.fontFamily,
    h1: { fontSize: typography.fontSize.pageTitle },
    h2: { fontSize: typography.fontSize.sectionTitle },
    body1: { fontSize: typography.fontSize.body },
    body2: { fontSize: typography.fontSize.bodySmall },
  },
  spacing: SPACING_UNIT,
})