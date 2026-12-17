import { describe, expectTypeOf, it } from 'vitest'
import type { ApiError, CareUnit, Professional, UserProfile, components, paths } from '@uce/shared'

type Schemas = components['schemas']

/** The type checker fails the build when a shared model drifts from the OpenAPI contract. */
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

  it('have the same fields as the ApiError model', () => {
    expectTypeOf<keyof Required<Schemas['ApiErrorResponse']>>().toEqualTypeOf<keyof ApiError>()
  })
})