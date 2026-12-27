# Synthetic Demo Scenarios

Status: Accepted
Date: 2026-12-10
Ticket: DP-67 (Parent: DP-29)
Sources: Business Rules BR-09, BR-19, BR-33, BR-34 and "Sandbox Demo Parameters" (Confluence UDH1).

All data in this document is fictional. Do not load real students, staff, patients or clinical records.
Emails use the reserved `.test` domain, so no message can reach a real person.

## 1. Fixture availability

| Scenario group | Tables | Loadable by DP-193 today |
| --- | --- | --- |
| Healthcare units and professionals | `catalog.care_units`, `catalog.professionals` (V4) | Yes |
| Users | `identity.users` (V2) | No: rows are created on first sign-in (DP-27) |
| Student roster and demo tariffs | Not created yet | No: load them when the eligibility and tariff stories add the tables |
| Appointments, holds and payments | Not created yet | No: these scenarios are run during the demo, not preloaded |
| Professional weekly schedules | Not created yet | No: DP-122 (DP-130) adds the table and loads the schedules from section 3 |

Fixed identifiers let the fixtures load idempotently: loading twice gives the same data.

## 2. Healthcare units

| ID | Name | Type | Active | Demo tariff |
| --- | --- | --- | --- | --- |
| `00000000-0000-4000-8000-000000000101` | Medicina General | MEDICAL | true | USD 5.00 (500) |
| `00000000-0000-4000-8000-000000000102` | Odontología | DENTAL | true | USD 5.00 (500) |
| `00000000-0000-4000-8000-000000000103` | Psicología | PSYCHOLOGY | true | None (missing tariff scenario) |
| `00000000-0000-4000-8000-000000000104` | Nutrición | NUTRITION | false | USD 5.00 (500) |

Expected: `GET /api/v1/units` returns three units. Nutrición is hidden (BR-09) but stays stored.

## 3. Professionals

| ID | Display name | Unit | User ID | Active |
| --- | --- | --- | --- | --- |
| `00000000-0000-4000-8000-000000000201` | Dra. Andrea Salazar | Medicina General | `00000000-0000-4000-8000-000000000301` | true |
| `00000000-0000-4000-8000-000000000202` | Dr. Bruno Paredes | Medicina General | `00000000-0000-4000-8000-000000000302` | true |
| `00000000-0000-4000-8000-000000000203` | Dra. Carla Mendoza | Odontología | `00000000-0000-4000-8000-000000000303` | true |
| `00000000-0000-4000-8000-000000000204` | Dr. Diego Vásquez | Odontología | `00000000-0000-4000-8000-000000000304` | false |
| `00000000-0000-4000-8000-000000000205` | Ps. Elena Torres | Psicología | `00000000-0000-4000-8000-000000000305` | true |
| `00000000-0000-4000-8000-000000000206` | Lic. Fabián Ríos | Nutrición | `00000000-0000-4000-8000-000000000306` | true |

The names are fictional and do not belong to real people (DP-313).

Expected: Medicina General lists two professionals, Odontología lists one (Dr. Diego Vásquez is inactive),
Psicología lists one, and Nutrición offers none because the unit is inactive.

Open point: the user IDs are fixed placeholders. The story that creates professional accounts links them to Keycloak.

### Professional weekly schedules

Decided by the Product Owner under DP-309 (DP-313). Times are America/Guayaquil and stay within the
institutional hours, Monday to Friday 07:30–16:00 (BR-01, BR-13). Each appointment lasts 15 minutes (BR-02),
so a schedule that ends at 16:00 offers its last slot at 15:45.

| Professional | Days | Hours | First slot | Last slot |
| --- | --- | --- | --- | --- |
| Dra. Andrea Salazar | Monday to Friday | 07:30–16:00 | 07:30 | 15:45 |
| Dr. Bruno Paredes | Monday, Wednesday, Friday | 07:30–12:00 | 07:30 | 11:45 |
| Dra. Carla Mendoza | Tuesday, Thursday | 12:00–16:00 | 12:00 | 15:45 |
| Ps. Elena Torres | Monday to Friday | 08:00–12:00 | 08:00 | 11:45 |

Dr. Diego Vásquez (inactive) and Lic. Fabián Ríos (inactive unit) have no schedule because they cannot
receive bookings (BR-09).

Expected: Dr. Bruno Paredes offers no slots on Tuesday and Thursday, and Dra. Carla Mendoza offers none in the morning.
## 4. Demo users

| Name | Email | Role | Student roster | Profile |
| --- | --- | --- | --- | --- |
| Sofía Estudiante | `sofia.student@uce-demo.test` | PATIENT | Active student | Verified active student |
| Mateo Empleado | `mateo.employee@uce-demo.test` | PATIENT | Not listed | Employee without exemption |
| Lucía Mixta | `lucia.student.employee@uce-demo.test` | PATIENT | Active student | Student who is also an employee |
| Andrea Salazar | `andrea.salazar@uce-demo.test` | PROFESSIONAL | Not applicable | Professional account; not linked yet to the record of Dra. Andrea Salazar (section 3) |
| Admin Demo | `admin.demo@uce-demo.test` | ADMIN | Not applicable | Runs the protected reset |


## 5. Billing scenarios

Run these during the demo after the booking and payment stories are merged. The backend decides the billing mode,
amount and currency; the client never sends them.

| # | Scenario | Patient | Unit | Expected result |
| --- | --- | --- | --- | --- |
| S1 | Verified active student (BR-33) | Sofía Estudiante | Medicina General | `FREE_STUDENT`; appointment `CONFIRMED`; no payment row and no checkout |
| S2 | Employee without exemption (BR-34) | Mateo Empleado | Medicina General | `SANDBOX_PAYMENT_REQUIRED`; appointment `PENDING`; payment of USD 5.00 that expires 30 minutes after booking |
| S3 | Student who is also an employee (BR-33) | Lucía Mixta | Odontología | Student status takes precedence: `FREE_STUDENT`, `CONFIRMED`, no payment |
| S4 | Uniform tariff (BR-34) | Mateo Empleado | Medicina General, Odontología | Every patient without the student exemption is charged the same USD 5.00 per service, regardless of age or employment |
| S5 | Missing tariff (BR-34) | Mateo Empleado | Psicología | Booking rejected with 422 before any slot is held; no appointment or payment is created |
| S6 | Paid hold (BR-19) | Mateo Empleado | Medicina General | Stripe Sandbox payment verified before the hold ends: appointment `CONFIRMED` |
| S7 | Hold expiry (BR-19) | Mateo Empleado | Odontología | No payment within 30 minutes: appointment `CANCELLED` with `PAYMENT_EXPIRED`, payment `EXPIRED`, slot and patient quota released. A late payment does not reopen it and is recorded for sandbox review |

## 6. Reset outcomes

The protected reset (DP-194) restores this dataset:

- It runs only for an ADMIN in an environment with the demo flag; otherwise it is rejected and no data changes (DP-195).
- After a reset, healthcare units and professionals match sections 2 and 3 exactly, including any unit or professional
  deactivated during the demo.
- Appointments and payments created during the demo are removed, so every scenario in section 5 can run again.
- Running the reset twice gives the same result.
- Each reset writes an audit record.