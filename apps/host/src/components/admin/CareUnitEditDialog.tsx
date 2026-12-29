import { useId, useState } from 'react'
import {
  Alert,
  Button,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  FormControlLabel,
  InputAdornment,
  Stack,
  Switch,
  TextField,
  Typography,
} from '@mui/material'
import type { AdminCareUnit, UpdateCareUnitRequest } from '@uce/shared'
import { apiClient } from '../../api/client'
import { careUnitLimits, tariffCurrency } from '../../config/careUnits'
import { minorToDollars, parseDollarsToMinor } from '../../utils/tariff-amount'
import { describeCareUnitSaveError } from './care-unit-errors'

interface CareUnitEditDialogProps {
  unit: AdminCareUnit
  onClose: () => void
  onSaved: () => void
}

interface FormValues {
  name: string
  description: string
  type: string
  active: boolean
  tariffMinor: number | null
}

/** Only the fields that differ from the stored unit, so the backend keeps everything else as it is. */
function changesOf(unit: AdminCareUnit, form: FormValues): UpdateCareUnitRequest {
  const changes: UpdateCareUnitRequest = {}
  if (form.name.trim() !== unit.name) changes.name = form.name.trim()
  if (form.description.trim() !== unit.description) changes.description = form.description.trim()
  if (form.type.trim() !== unit.type) changes.type = form.type.trim()
  if (form.active !== unit.active) changes.active = form.active
  if (form.tariffMinor !== (unit.tariff?.amountMinor ?? null)) {
    changes.tariff = form.tariffMinor === null ? null : { amountMinor: form.tariffMinor, currency: tariffCurrency }
  }
  return changes
}

function tariffHelperText(missing: boolean, invalid: boolean): string {
  if (invalid) return 'Escribe un monto en dólares mayor que 0, con hasta 2 decimales.'
  if (missing) {
    return 'Sin tarifa: los pacientes que deben pagar no podrán reservar esta unidad. Los estudiantes con exención sí.'
  }
  return 'Tarifa sintética de prueba: no es un precio oficial.'
}

export default function CareUnitEditDialog({ unit, onClose, onSaved }: CareUnitEditDialogProps) {
  const titleId = useId()
  const [name, setName] = useState(unit.name)
  const [description, setDescription] = useState(unit.description)
  const [type, setType] = useState(unit.type)
  const [active, setActive] = useState(unit.active)
  const [tariffText, setTariffText] = useState(unit.tariff ? minorToDollars(unit.tariff.amountMinor) : '')
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const tariffMinor = parseDollarsToMinor(tariffText)
  const tariffMissing = tariffText.trim() === ''
  const tariffInvalid = !tariffMissing && tariffMinor === null
  const nameMissing = name.trim() === ''
  const typeMissing = type.trim() === ''
  const changes = changesOf(unit, { name, description, type, active, tariffMinor })
  const canSave =
    !submitting && !nameMissing && !typeMissing && !tariffInvalid && Object.keys(changes).length > 0

  function close() {
    if (!submitting) onClose()
  }

  async function save() {
    if (!canSave) return
    setSubmitting(true)
    setError(null)
    try {
      await apiClient.updateCareUnit(unit.id, changes)
      onClose()
      onSaved()
    } catch (failure) {
      setError(describeCareUnitSaveError(failure))
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <Dialog open onClose={close} fullWidth maxWidth="sm" aria-labelledby={titleId}>
      <DialogTitle id={titleId}>Editar unidad</DialogTitle>
      <DialogContent>
        <Stack spacing={2.5} sx={{ pt: 1 }}>
          <TextField
            label="Nombre"
            value={name}
            onChange={(event) => setName(event.target.value)}
            required
            error={nameMissing}
            helperText={nameMissing ? 'Escribe el nombre de la unidad.' : undefined}
            slotProps={{ htmlInput: { maxLength: careUnitLimits.name } }}
          />
          <TextField
            label="Descripción"
            value={description}
            onChange={(event) => setDescription(event.target.value)}
            multiline
            minRows={2}
            slotProps={{ htmlInput: { maxLength: careUnitLimits.description } }}
          />
          <TextField
            label="Tipo"
            value={type}
            onChange={(event) => setType(event.target.value)}
            required
            error={typeMissing}
            helperText={typeMissing ? 'Escribe el tipo de la unidad.' : 'Código del tipo, por ejemplo MEDICAL.'}
            slotProps={{ htmlInput: { maxLength: careUnitLimits.type } }}
          />
          <TextField
            label="Tarifa (USD)"
            value={tariffText}
            onChange={(event) => setTariffText(event.target.value)}
            error={tariffInvalid}
            helperText={tariffHelperText(tariffMissing, tariffInvalid)}
            slotProps={{
              input: { startAdornment: <InputAdornment position="start">$</InputAdornment> },
              htmlInput: { inputMode: 'decimal' },
            }}
          />
          <Stack>
            <FormControlLabel
              control={<Switch checked={active} onChange={(event) => setActive(event.target.checked)} />}
              label="Unidad activa"
            />
            <Typography variant="body2" color="text.secondary">
              Una unidad inactiva no recibe reservas nuevas. Desactivarla no borra nada: las citas y los pagos
              anteriores se conservan.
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
