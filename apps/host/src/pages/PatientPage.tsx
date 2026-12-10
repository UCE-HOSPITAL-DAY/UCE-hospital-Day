import { useState } from 'react'
import { Stack, Typography } from '@mui/material'
import CareUnitProfessionalSelector from '../components/catalog/CareUnitProfessionalSelector'
import type { CatalogSelection } from '../components/catalog/CareUnitProfessionalSelector'

function describeSelection({ careUnit, professional }: CatalogSelection): string {
  if (!careUnit) return 'Aún no has elegido una unidad.'
  if (!professional) return `Unidad: ${careUnit.name}. Aún no has elegido un profesional.`
  return `Unidad: ${careUnit.name}. Profesional: ${professional.displayName}.`
}

export default function PatientPage() {
  const [selection, setSelection] = useState<CatalogSelection>({
    careUnit: null,
    professional: null,
  })

  return (
    <Stack spacing={3} sx={{ maxWidth: 480 }}>
      <Typography variant="h4" component="h1">
        Paciente
      </Typography>
      <Typography>Elige la unidad de atención y el profesional.</Typography>
      <CareUnitProfessionalSelector value={selection} onChange={setSelection} />
      <Typography aria-live="polite">{describeSelection(selection)}</Typography>
    </Stack>
  )
}
