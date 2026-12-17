export type UserRole = 'PATIENT' | 'PROFESSIONAL' | 'ADMIN'

/** Profile returned by GET /api/v1/auth/me (contract proposed in DP-288). */
export interface UserProfile {
  id: string
  email: string
  fullName: string
  roles: UserRole[]
  verifiedActiveStudent?: boolean
}