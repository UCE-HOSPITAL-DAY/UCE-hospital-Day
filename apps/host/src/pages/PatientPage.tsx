import { useState } from 'react'
import type { ReactNode } from 'react'
import { Box, Paper, Stack, Typography } from '@mui/material'
import type { AvailabilitySlot } from '@uce/shared'
import AvailabilitySlotSelect from '../components/AvailabilitySlotSelect'
import BookingConfirmButton from '../components/booking/BookingConfirmButton'
import BookingOutcome from '../components/booking/BookingOutcome'
import BookingStepper from '../components/booking/BookingStepper'
import BookingSummary from '../components/booking/BookingSummary'
import ClosedDayNotices from '../components/booking/ClosedDayNotices'
import CareUnitProfessionalSelector from '../components/catalog/CareUnitProfessionalSelector'
import type { CatalogSelection } from '../components/catalog/CareUnitProfessionalSelector'
import { useBookAppointment } from '../hooks/useBookAppointment'
import { useProfessionalAvailability } from '../hooks/useProfessionalAvailability'

/** Hides the text on screen but keeps it available to screen readers. */
const visuallyHidden = {
  position: 'absolute',
  width: '1px',
  height: '1px',
  overflow: 'hidden',
  clipPath: 'inset(50%)',
  whiteSpace: 'nowrap',
} as const

function describeSelection({ careUnit, professional }: CatalogSelection): string {
  if (!careUnit) return 'Aún no has elegido una unidad.'
  if (!professional) return `Unidad: ${careUnit.name}. Aún no has elegido un profesional.`
  return `Unidad: ${careUnit.name}. Profesional: ${professional.displayName}.`
}

function currentStep({ professional }: CatalogSelection, slot: AvailabilitySlot | null): number {
  if (!professional) return 0
  return slot ? 2 : 1
}

function BookingSection({ title, children }: { title: string; children: ReactNode }) {
  return (
    <Paper component="section" variant="outlined" aria-label={title} sx={{ p: { xs: 2, sm: 3 } }}>
      <Typography variant="h2" sx={{ mb: 2 }}>
        {title}
      </Typography>
      {children}
    </Paper>
  )
}

export default function PatientPage() {
  const [selection, setSelection] = useState<CatalogSelection>({
    careUnit: null,
    professional: null,
  })
  const [slot, setSlot] = useState<AvailabilitySlot | null>(null)
  const [availability, retryAvailability] = useProfessionalAvailability(
    selection.professional?.id ?? null,
  )

  const { state: booking, book, reset } = useBookAppointment()
  const timeZone = availability.status === 'success' ? availability.availability.timeZone : null

  async function confirm() {
    if (!selection.careUnit || !selection.professional || !slot) return
    const result = await book({
      professionalId: selection.professional.id,
      careUnitId: selection.careUnit.id,
      slotStart: slot.start,
    })
    if (result.status === 'error' && result.slotIsStale) {
      setSlot(null)
      retryAvailability()
    }
  }

  function bookAnother() {
    setSelection({ careUnit: null, professional: null })
    setSlot(null)
    reset()
  }

  function changeSelection(next: CatalogSelection) {
    // A slot belongs to one professional: choosing another one clears it.
    if (next.professional?.id !== selection.professional?.id) setSlot(null)
    setSelection(next)
  }

  if (booking.status === 'booked' && timeZone) {
    return (
      <Stack spacing={3} sx={{ maxWidth: 1120 }}>
        <Typography variant="h1">Agendar cita</Typography>
        <BookingOutcome
          appointment={booking.appointment}
          careUnit={selection.careUnit}
          professional={selection.professional}
          timeZone={timeZone}
          onBookAnother={bookAnother}
        />
      </Stack>
    )
  }

  return (
    <Stack spacing={3} sx={{ maxWidth: 1120, position: 'relative' }}>
      <Typography variant="h1">Agendar cita</Typography>
      <BookingStepper activeStep={currentStep(selection, slot)} />
      <Box
        sx={{
          display: 'grid',
          gap: 3,
          alignItems: 'start',
          gridTemplateColumns: { xs: 'minmax(0, 1fr)', lg: 'minmax(0, 1fr) 340px' },
        }}
      >
        <Stack spacing={3}>
          <BookingSection title="Elige la unidad y el profesional">
            <CareUnitProfessionalSelector value={selection} onChange={changeSelection} />
          </BookingSection>
          <BookingSection title="Elige el día y la hora">
            <Stack spacing={2}>
              <ClosedDayNotices />
              <AvailabilitySlotSelect
                state={availability}
                value={slot}
                onChange={setSlot}
                onRetry={retryAvailability}
              />
            </Stack>
          </BookingSection>
        </Stack>
        <Stack spacing={3}>
          <BookingSummary
            careUnit={selection.careUnit}
            professional={selection.professional}
            slot={slot}
            timeZone={timeZone}
          />
          <BookingConfirmButton state={booking} ready={slot !== null} onConfirm={confirm} />
        </Stack>
      </Box>
      <Typography aria-live="polite" sx={visuallyHidden}>
        {describeSelection(selection)}
      </Typography>
    </Stack>
  )
}