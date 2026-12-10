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
| `00000000-0000-4000-8000-000000000201` | Dr. Andrea Demo | Medicina General | `00000000-0000-4000-8000-000000000301` | true |
| `00000000-0000-4000-8000-000000000202` | Dr. Bruno Demo | Medicina General | `00000000-0000-4000-8000-000000000302` | true |
| `00000000-0000-4000-8000-000000000203` | Dr. Carla Demo | Odontología | `00000000-0000-4000-8000-000000000303` | true |
| `00000000-0000-4000-8000-000000000204` | Dr. Diego Demo | Odontología | `00000000-0000-4000-8000-000000000304` | false |
| `00000000-0000-4000-8000-000000000205` | Ps. Elena Demo | Psicología | `00000000-0000-4000-8000-000000000305` | true |
| `00000000-0000-4000-8000-000000000206` | Lic. Fabián Demo | Nutrición | `00000000-0000-4000-8000-000000000306` | true |

Expected: Medicina General lists two professionals, Odontología lists one (Dr. Diego Demo is inactive),
Psicología lists one, and Nutrición offers none because the unit is inactive.

Open point: the user IDs are fixed placeholders. The story that creates professional accounts links them to Keycloak.

## 4. Demo users

| Name | Email | Role | Student roster | Profile |
| --- | --- | --- | --- | --- |
| Sofía Estudiante | `sofia.student@uce-demo.test` | PATIENT | Active student | Verified active student |
| Mateo Empleado | `mateo.employee@uce-demo.test` | PATIENT | Not listed | Employee without exemption |
| Lucía Mixta | `lucia.student.employee@uce-demo.test` | PATIENT | Active student | Student who is also an employee |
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