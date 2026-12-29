import { useId, useState } from 'react'
import {
  Alert,
  Button,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  FormControlLabel,
  Stack,
  Switch,
  TextField,
  Typography,
} from '@mui/material'
import type { AdminProfessional, CareUnit, UpdateProfessionalRequest } from '@uce/shared'
import { apiClient } from '../../api/client'
import { professionalLimits } from '../../config/professionals'
import { describeProfessionalSaveError } from './professional-errors'

interface ProfessionalEditDialogProps {
  professional: AdminProfessional
  /** Active care units the professional can be moved to. */
  units: CareUnit[]
  onClose: () => void
  onSaved: () => void
}

interface FormValues {
  displayName: string
  careUnitId: string
  active: boolean
}

/** Only the fields that differ from the stored professional, so the backend keeps everything else as it is. */
function changesOf(professional: AdminProfessional, form: FormValues): UpdateProfessionalRequest {
  const changes: UpdateProfessionalRequest = {}
  if (form.displayName.trim() !== professional.displayName) changes.displayName = form.displayName.trim()
  if (form.careUnitId !== professional.careUnitId) changes.careUnitId = form.careUnitId
  if (form.active !== professional.active) changes.active = form.active
  return changes
}

export default function ProfessionalEditDialog({ professional, units, onClose, onSaved }: ProfessionalEditDialogProps) {
  const titleId = useId()
  const [displayName, setDisplayName] = useState(professional.displayName)
  const [careUnitId, setCareUnitId] = useState(professional.careUnitId)
  const [active, setActive] = useState(professional.active)
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState<string | null>(null)

  // The unit of the professional can be inactive: it is not in the list, but it must still be shown.
  const currentUnitIsListed = units.some((unit) => unit.id === professional.careUnitId)
  const nameMissing = displayName.trim() === ''
  const changes = changesOf(professional, { displayName, careUnitId, active })
  const canSave = !submitting && !nameMissing && Object.keys(changes).length > 0

  function close() {
    if (!submitting) onClose()
  }

  async function save() {
    if (!canSave) return
    setSubmitting(true)
    setError(null)
    try {
      await apiClient.updateProfessional(professional.id, changes)
      onClose()
      onSaved()
    } catch (failure) {
      setError(describeProfessionalSaveError(failure))
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <Dialog open onClose={close} fullWidth maxWidth="sm" aria-labelledby={titleId}>
      <DialogTitle id={titleId}>Editar profesional</DialogTitle>
      <DialogContent>
        <Stack spacing={2.5} sx={{ pt: 1 }}>
          <TextField
            label="Nombre"
            value={displayName}
            onChange={(event) => setDisplayName(event.target.value)}
            required
            error={nameMissing}
            helperText={nameMissing ? 'Escribe el nombre del profesional.' : undefined}
            slotProps={{ htmlInput: { maxLength: professionalLimits.displayName } }}
          />
          <TextField
            select
            label="Unidad de atención"
            value={careUnitId}
            onChange={(event) => setCareUnitId(event.target.value)}
            helperText="Las citas anteriores conservan su unidad."
            slotProps={{ select: { native: true }, inputLabel: { shrink: true } }}
          >
            {!currentUnitIsListed && <option value={professional.careUnitId}>Unidad inactiva (actual)</option>}
            {units.map((unit) => (
              <option key={unit.id} value={unit.id}>
                {unit.name}
              </option>
            ))}
          </TextField>
          <Stack>
            <FormControlLabel
              control={<Switch checked={active} onChange={(event) => setActive(event.target.checked)} />}
              label="Profesional activo"
            />
            <Typography variant="body2" color="text.secondary">
              Un profesional inactivo no aparece al reservar. Desactivarlo no borra nada: sus citas anteriores se
              conservan.
            </Typography>
          </Stack>
          {error && <Alert severity="error">{error}</Alert>}
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button onClick={close} disabled={submitting} sx={{ minHeight: 44 }}>
          Cancelar
        </Button>
        <Button variant="contained" onClick={save} disabled={!canSave} sx={{ minHeight: 44 }}>
          {submitting ? 'Guardando…' : 'Guardar cambios'}
        </Button>
      </DialogActions>
    </Dialog>
  )
}
