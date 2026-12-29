/** Care units on each page of the administration list. */
export const careUnitPageSize = 10

/** The synthetic tariffs are always in US dollars. */
export const tariffCurrency = 'USD'

/** Same limits as the columns of the backend (catalog.care_units). */
export const careUnitLimits = { name: 150, description: 500, type: 50 } as const
