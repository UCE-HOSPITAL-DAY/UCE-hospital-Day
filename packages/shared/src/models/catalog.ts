/** Active healthcare unit returned by GET /api/v1/units (DP-104). */
export interface CareUnit {
  id: string
  name: string
  description: string
  type: string
}

/** Active professional returned by GET /api/v1/units/{careUnitId}/professionals (DP-104). */
export interface Professional {
  id: string
  careUnitId: string
  displayName: string
}
