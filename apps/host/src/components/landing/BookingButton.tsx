import { Button } from '@mui/material'
import type { ButtonProps } from '@mui/material'
import { Link as RouterLink } from 'react-router-dom'
import { useSession } from '../../hooks/useSession'

type BookingButtonProps = Pick<ButtonProps, 'variant' | 'color' | 'size' | 'sx' | 'endIcon' | 'children'>

export default function BookingButton({ children, ...props }: BookingButtonProps) {
  const { status, signIn } = useSession()

  if (status === 'authenticated') {
    return (
      <Button {...props} component={RouterLink} to="/patient">
        {children}
      </Button>
    )
  }
  return (
    <Button {...props} onClick={() => void signIn()}>
      {children}
    </Button>
  )
}
