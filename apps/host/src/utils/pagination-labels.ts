/** Spanish names of the pagination buttons, read by screen readers. */
export function pageButtonLabel(type: string, page: number | null, selected: boolean): string {
  if (type === 'previous') return 'Página anterior'
  if (type === 'next') return 'Página siguiente'
  return selected ? `Página ${page}, actual` : `Ir a la página ${page}`
}
