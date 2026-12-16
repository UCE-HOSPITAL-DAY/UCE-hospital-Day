# ADR-0002: Verified Active Student Eligibility Contract

Status: Proposed
Date: 2026-12-14
Ticket: DP-97 (Parent: DP-72)

## Context
BR-33 makes every in-scope service free for active UCE students, and BR-34 makes everyone else pay the same tariff. The backend, not the client, must decide who is a student. Scheduling needs that decision at booking time, but Identity owns the profile and the approved student roster. The decision must not depend on the PATIENT role, on the email domain, or on anything the client claims.

## Decision
Identity publishes one query, `StudentEligibilityQuery.isVerifiedActiveStudent(VerifiedEmail)` in `identity.application`, which answers with a boolean.

- **Input:** a `VerifiedEmail` (`identity.domain`). It can only be created from an address that the identity provider reports as verified (`email_verified` in the access token), so unverified input cannot reach the query. The address is normalized to trimmed lower case.
- **Output:** only the decision. No roster record and no reason for a refusal leave Identity.
- **Rule:** true only when the verified email matches an entry of the approved active-student roster. The domain alone or a self-declaration never qualifies. A student who is also an employee is eligible; the roster is the only source, so employment never removes or grants the exemption.
- **Roster access:** hidden behind an outbound port inside Identity (DP-98). Callers never see roster tables or repositories.

## Consequences
- Billing and payment stories consume a single yes/no and stay free of roster details.
- Replacing the synthetic roster with an institutional source (tracked in N03) only changes the adapter behind the port.
- Open point: `HexagonalArchitectureTest` currently forbids any class of one bounded context from depending on a class of another. The booking story must decide how Scheduling calls this query (for example by relaxing the rule for public contracts) before it can use it.
