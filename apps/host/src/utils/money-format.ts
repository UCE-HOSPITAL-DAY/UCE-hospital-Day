export function formatMinorAmount(amountMinor: number, currency: string): string {
  return new Intl.NumberFormat('es-EC', { style: 'currency', currency }).format(amountMinor / 100)
}
