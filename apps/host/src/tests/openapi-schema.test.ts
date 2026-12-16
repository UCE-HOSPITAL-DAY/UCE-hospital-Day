
import { describe, expectTypeOf, it } from 'vitest'
import type { CareUnit, Professional, UserProfile, components, paths } from '@uce/shared'

type Schemas = components['schemas']

/**
 * Drift check between the hand-written models in @uce/shared and the types generated
 * from the OpenAPI contract (DP-64). The assertions are checked by the type checker
 * (tsc -b / vite build), so a contract change that the models miss breaks the build.
 */
describe('OpenAPI generated types', () => {
  it('describe the catalog and identity endpoints', () => {
    expectTypeOf<paths>().toHaveProperty('/api/v1/units')
    expectTypeOf<paths>().toHaveProperty('/api/v1/units/{careUnitId}/professionals')
    expectTypeOf<paths>().toHaveProperty('/api/v1/auth/me')
  })

  it('have the same fields as the CareUnit model', () => {
    expectTypeOf<keyof Required<Schemas['CareUnitSummary']>>().toEqualTypeOf<keyof CareUnit>()
  })

  it('have the same fields as the Professional model', () => {
    expectTypeOf<keyof Required<Schemas['ProfessionalSummary']>>().toEqualTypeOf<keyof Professional>()
  })

  it('have the same fields as the UserProfile model', () => {
    expectTypeOf<keyof Required<Schemas['CurrentUserResponse']>>().toEqualTypeOf<keyof UserProfile>()
  })
  })
