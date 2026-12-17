# ADR-0001: Hexagonal Modular Monolith Package Structure for UCE Day Hospital

Status: Proposed
Date: 2026-12-02
Ticket: DP-170

## Context
The UCE Day Hospital backend (`backend/`, Spring Boot 4.2.0, Java 21, Maven) needs a base modular monolith package layout aligned with `UDH1 DDD` before implementing domain features. The domain defines 8 bounded contexts (`scheduling` as core, `catalog`, `audit`, `payment`, `notifications`, `knowledge`, and `reporting` as supporting, and `identity` as generic), each requiring clear separation across domain, application, API, and infrastructure concerns, while avoiding circular dependencies or treating shared code as a business context.

## Decision
Organize the backend source packages under `ec.edu.uce.hospitaldia` as a modular monolith with hexagonal (ports and adapters) layers inside each of the 8 bounded contexts:
- `scheduling` (Core): `domain`, `application`, `api`, `infrastructure`
- `catalog` (Supporting): `domain`, `application`, `api`, `infrastructure`
- `identity` (Generic): `domain`, `application`, `api`, `infrastructure`
- `audit` (Supporting): `domain`, `application`, `api`, `infrastructure`
- `payment` (Supporting): `domain`, `application`, `api`, `infrastructure`
- `notifications` (Supporting): `domain`, `application`, `api`, `infrastructure`
- `knowledge` (Supporting): `domain`, `application`, `api`, `infrastructure`
- `reporting` (Supporting): `domain`, `application`, `api`, `infrastructure`

Keep a `shared` package (`ec.edu.uce.hospitaldia.shared`) restricted strictly to essential shared abstractions rather than turning it into another business context. Cross-context synchronous communication uses public application contracts/ports rather than internal repositories or domain entities, while domain events decouple asynchronous side effects such as audit and notifications.

## Consequences
- Easier to enforce bounded context boundaries, ubiquitous language, and explicit dependency direction from the start of implementation.
- Harder if developers bypass application contracts or place business rules inside `shared` or infrastructure adapters, requiring discipline during code reviews.
