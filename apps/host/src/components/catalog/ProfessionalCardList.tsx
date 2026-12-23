import { useId, useState } from 'react'
import type { KeyboardEvent } from 'react'
import { Box, Typography } from '@mui/material'
import type { Professional } from '@uce/shared'
import { focusRingStyles } from '../../styles/theme'
import { CheckCircleIcon, UsersIcon } from '../shell/icons'
import CircleBadge from '../ui/CircleBadge'

export interface ProfessionalCardListProps {
  professionals: Professional[]
  /** Id of the chosen professional, or null when none is chosen. */
  value: string | null
  onChange: (professional: Professional) => void
}

/** Index that a navigation key moves to, or null when the key does not navigate. */
function targetIndex(key: string, index: number, count: number): number | null {
  switch (key) {
    case 'ArrowDown':
    case 'ArrowRight':
      return Math.min(index + 1, count - 1)
    case 'ArrowUp':
    case 'ArrowLeft':
      return Math.max(index - 1, 0)
    case 'Home':
      return 0
    case 'End':
      return count - 1
    default:
      return null
  }
}

/**
 * Professionals as selectable cards. The list is a single tab stop: the arrow keys move the focus
 * and Enter or Space choose, so moving through the cards does not request their availability.
 */
export default function ProfessionalCardList({
  professionals,
  value,
  onChange,
}: ProfessionalCardListProps) {
  const labelId = useId()
  const [focusedId, setFocusedId] = useState<string | null>(null)
  const tabStopId = focusedId ?? value ?? professionals[0]?.id

  function handleKeyDown(event: KeyboardEvent<HTMLElement>, index: number) {
    if (event.key === 'Enter' || event.key === ' ') {
      event.preventDefault()
      onChange(professionals[index])
      return
    }
    const target = targetIndex(event.key, index, professionals.length)
    if (target === null) return
    event.preventDefault()
    const cards = event.currentTarget.parentElement?.children
    ;(cards?.[target] as HTMLElement | undefined)?.focus()
  }

  return (
    <div>
      <Typography id={labelId} variant="body2" sx={{ color: 'text.secondary', mb: 1 }}>
        Profesional
      </Typography>
      <Box
        role="listbox"
        aria-labelledby={labelId}
        sx={{
          display: 'grid',
          gap: 1.5,
          gridTemplateColumns: { xs: '1fr', sm: 'repeat(auto-fill, minmax(240px, 1fr))' },
        }}
      >
        {professionals.map((professional, index) => {
          const selected = professional.id === value
          return (
            <Box
              key={professional.id}
              role="option"
              aria-selected={selected}
              tabIndex={professional.id === tabStopId ? 0 : -1}
              onClick={() => onChange(professional)}
              onFocus={() => setFocusedId(professional.id)}
              onKeyDown={(event) => handleKeyDown(event, index)}
              sx={{
                display: 'flex',
                alignItems: 'center',
                gap: 1.5,
                p: 1.5,
                minHeight: 72,
                cursor: 'pointer',
                border: 2,
                borderColor: selected ? 'primary.main' : 'text.secondary',
                borderRadius: 1,
                bgcolor: selected ? 'primary.light' : 'background.paper',
                '&:hover': { borderColor: 'info.main' },
                '&:focus-visible': focusRingStyles,
              }}
            >
              <CircleBadge size={40} filled={selected}>
                <UsersIcon fontSize="small" />
              </CircleBadge>
              <Typography
                component="span"
                sx={{ flex: 1, minWidth: 0, fontWeight: 600, overflowWrap: 'anywhere' }}
              >
                {professional.displayName}
              </Typography>
              {selected && <CheckCircleIcon color="primary" />}
            </Box>
          )
        })}
      </Box>
    </div>
  )
}
