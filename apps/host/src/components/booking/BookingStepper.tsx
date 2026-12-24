import { Step, StepLabel, Stepper } from '@mui/material'

const steps = ['Unidad y profesional', 'Día y hora', 'Resumen']

export interface BookingStepperProps {
  /** Zero-based index of the current step. */
  activeStep: number
}

/** Shows the progress of the booking; it is not interactive. */
export default function BookingStepper({ activeStep }: BookingStepperProps) {
  return (
    <Stepper
      activeStep={activeStep}
      alternativeLabel
      aria-label="Pasos para agendar la cita"
      sx={{
        '& .MuiStepIcon-root:not(.Mui-active):not(.Mui-completed)': { color: 'text.secondary' },
      }}
    >
      {steps.map((label, index) => (
        <Step key={label} aria-current={index === activeStep ? 'step' : undefined}>
          <StepLabel>{label}</StepLabel>
        </Step>
      ))}
    </Stepper>
  )
}
