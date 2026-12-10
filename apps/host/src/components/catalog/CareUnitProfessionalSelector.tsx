import { Stack } from '@mui/material'
import type { CareUnit, Professional } from '@uce/shared'
import CareUnitSelect from './CareUnitSelect'
import ProfessionalSelect from './ProfessionalSelect'

export interface CatalogSelection {
  careUnit: CareUnit | null
  professional: Professional | null
}

export interface CareUnitProfessionalSelectorProps {
  value: CatalogSelection
  onChange: (selection: CatalogSelection) => void
}

/** Unit and professional selectors: choosing another unit clears the chosen professional. */
export default function CareUnitProfessionalSelector({
  value,
  onChange,
}: CareUnitProfessionalSelectorProps) {
  return (
    <Stack spacing={2}>
      <CareUnitSelect
        value={value.careUnit?.id ?? null}
        onChange={(careUnit) => onChange({ careUnit, professional: null })}
      />
      <ProfessionalSelect
        careUnitId={value.careUnit?.id ?? null}
        value={value.professional?.id ?? null}
        onChange={(professional) => onChange({ careUnit: value.careUnit, professional })}
      />
    </Stack>
  )
}
