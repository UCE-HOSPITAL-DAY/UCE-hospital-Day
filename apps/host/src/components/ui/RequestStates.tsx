import { Alert, Button, CircularProgress, Stack, Typography } from '@mui/material'

export interface LoadingStateProps {
  /** What is being loaded, for example "Cargando unidades…". */
  label: string
}

/** Spinner with a text; screen readers announce it as a status. */
export function LoadingState({ label }: LoadingStateProps) {
  return (
    <Stack direction="row" spacing={1} role="status" sx={{ alignItems: 'center' }}>
      <CircularProgress size={20} aria-hidden />
      <Typography>{label}</Typography>
    </Stack>
  )
}

export interface EmptyStateProps {
  message: string
}

/** Informative message when a request succeeded but returned nothing. */
export function EmptyState({ message }: EmptyStateProps) {
  return <Alert severity="info">{message}</Alert>
}

export interface ErrorStateProps {
  message: string
  /** Repeats the failed request. */
  onRetry: () => void
}

/** Readable error with a button that repeats the failed request. */
export function ErrorState({ message, onRetry }: ErrorStateProps) {
  return (
    <Alert
      severity="error"
      action={
        <Button color="inherit" size="small" onClick={onRetry} sx={{ minHeight: 44 }}>
          Reintentar
        </Button>
      }
    >
      {message}
    </Alert>
  )
}