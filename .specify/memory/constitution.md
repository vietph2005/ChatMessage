<!--
=============================================================
  SYNC IMPACT REPORT
  Version Change  : 1.4.0 -> 1.5.0
  Change Type     : MINOR — Added Configuration & Secrets
                    Management rules to Principle VII and Core
                    Technology Baseline: mandated .properties
                    format for backend, required environment
                    variable substitution in versioned configs,
                    and enforced .gitignore for local properties.
  Last Amended    : 2026-08-25
=============================================================
-->

# ChatMessage Constitution

## Core Principles

### I. Layered Architecture & Separation of Concerns (NON-NEGOTIABLE)

The system MUST strictly enforce a Layered Architecture to guarantee maintainability and separation of concerns:

- **Backend (Java Spring Framework)**:
  - **Presentation Layer**: REST Controllers, WebSocket/STOMP handlers, and DTOs.
  - **Application Layer**: Use cases, service orchestration, transaction boundaries.
  - **Domain Layer**: Business logic, core entities, domain events, value objects.
  - **Infrastructure Layer**: Database persistence (Spring Data MongoDB), external integrations, crypto/encryption providers.
  - *Dependency Rule*: Dependencies MUST strictly flow inward (Presentation → Application → Domain ← Infrastructure). Domain logic MUST NOT depend on presentation or infrastructure frameworks.
- **Frontend (React + Tailwind CSS)**:
  - Strict separation into API communication, state management, feature UI components, and shared Tailwind-styled design system elements.

### II. Clean Code & World-Class Standards (NON-NEGOTIABLE)

- Code is written for human clarity first. All code MUST adhere to clean code standards and SOLID principles.
- Naming MUST be intention-revealing. Methods/functions MUST have a Single Responsibility (SRP).
- Complexity MUST be justified: if a simpler design satisfies the requirements, it MUST be chosen.

### III. Privacy & End-to-End Encryption by Default (NON-NEGOTIABLE)

- User message content is strictly private and MUST be protected via end-to-end encryption.
- The backend server MUST NEVER have access to plaintext message content.
- Encryption is a foundational requirement from day one, not a deferred feature.

### IV. Honest APIs & Structured Error Handling

- Every exposed endpoint (REST API and WebSocket) MUST behave predictably and adhere to standard REST/STOMP conventions.
- Error handling MUST be structured and actionable across all boundaries. Every error response MUST provide a standard machine-readable format containing an HTTP status, domain error code, descriptive message, and trace identifier.
- Server stack traces MUST NEVER be leaked to clients.

### V. Real-Time First Communication

- As a real-time messaging platform, low latency, message ordering guarantees, and reliable delivery/acknowledgment are first-class architectural concerns.
- Reconnections MUST handle network disruptions gracefully with back-off mechanisms.

### VI. Comprehensive Automated Testing & Quality Gates (NON-NEGOTIABLE)

No code is considered complete or mergeable without automated verification. Tests MUST be organized by level, and within each level by feature area, following the rules below.

#### 1. Unit Testing

- Every unit of domain logic and application service MUST have unit tests.
- **Frontend scope**: Unit tests MUST cover logic-bearing units — custom hooks, state managers, encryption/decryption helpers, form validation logic, and non-trivial utility functions. Pure presentational components (layout wrappers, icon wrappers, typography primitives with no conditional rendering) are **excluded** from this requirement; prefer Interaction Testing (React Testing Library) for component-level verification.
- All external dependencies (database, network, broker) MUST be mocked or stubbed — no real infrastructure is permitted at this level.
- Business rules, invariants, and edge cases MUST be the primary focus.

#### 2. Integration Testing

- Every integration point between application layers and real infrastructure MUST be covered by integration tests.
- Tests MUST use containerized environments (e.g., Testcontainers) — no shared or persistent test databases are permitted.
- Each feature's persistence, security filter chain, and messaging pipeline MUST be verified as a whole at this level.

#### 3. API / Contract Testing

- Every externally exposed REST endpoint and WebSocket/STOMP message contract MUST have a corresponding contract test.
- Tests MUST verify request/response schemas, HTTP status codes, and error response formats.
- Business logic MUST NOT be re-tested at this level — only the contract boundary matters.

#### 4. E2EE & Cryptographic Testing

Because end-to-end encryption is a Non-Negotiable principle (Principle III), its correctness MUST be independently verified:

- **Crypto correctness**: Client-side encryption/decryption logic MUST be tested against known test vectors — given a fixed plaintext and key, the output MUST match the expected ciphertext exactly.
- **Key exchange & ratchet**: The full key exchange handshake and any forward-secrecy ratchet steps MUST have dedicated unit tests covering both happy path and out-of-order message delivery.
- **Key loss / compromise scenarios**: Tests MUST cover session recovery, stale-key rejection, and re-keying flows to prevent silent data corruption.
- **Zero-knowledge invariant**: Integration tests MUST assert that no test database snapshot, server log, or API response ever contains a decryptable plaintext message.

#### 5. End-to-End (E2E) Testing

- E2E tests MUST cover only critical user journeys — feature-level happy paths and the most impactful failure modes.
- Tests MUST run against the fully deployed system stack.
- Coverage at this level MUST NOT duplicate what is already verified at unit or integration level.

---

#### Async & Real-Time Testing Standards

Because the system uses WebSocket/STOMP event-driven communication, asynchronous assertions MUST follow these rules to eliminate race conditions:

- **Backend**: All async assertions (e.g., waiting for a domain event, message delivery acknowledgment) MUST use `Awaitility` with an explicit timeout and polling interval. Raw `Thread.sleep()` is prohibited.
- **Frontend**: WebSocket transport MUST be replaced with a deterministic in-memory stub/mock when testing components or hooks that consume real-time messages. No test may depend on a live WebSocket connection.
- A test that exhibits non-deterministic (flaky) behavior due to timing MUST be fixed before merge — masking it with increased timeouts is not acceptable.

---

#### Quality Gates (All Levels)

- **Coverage Threshold**: Automated test suites MUST achieve a minimum of **80% overall line and branch coverage** (Domain logic MUST achieve at least **90% coverage**).
- **Coverage Exclusions**: The following categories are explicitly excluded from coverage measurement and MUST be configured as such in JaCoCo / Vitest coverage settings:
  - Backend: DTOs, MongoDB `@Document` entities (getter/setter only), `@Configuration` classes, Spring Security config beans, constants, and auto-generated code.
  - Frontend: TypeScript type definition files (`.d.ts`), Tailwind config, static asset imports, and pure presentational components (as defined in §1).
- **100% Pass Rate**: 100% of test suites across all active levels MUST pass with zero failures and zero flaky tests before merge approval.
- **CI Pipeline Stages** (two-stage model to balance speed and depth):
  - **PR Fast Gate** *(target: < 7 minutes)*: Runs Unit Tests + Integration Tests + Contract Tests. A Pull Request MUST NOT be merged if this gate fails or if coverage drops below 80%.
  - **Deployment Gate** *(nightly or pre-release)*: Runs the full E2E suite (Playwright) and Cryptographic integration tests against the fully deployed stack. Failures MUST block the release and be triaged before the next deployment.

### VII. Security & Configuration Integrity (NON-NEGOTIABLE)

- Authentication, role-based authorization (RBAC), and strict input validation (backend and frontend) are mandatory foundations.
- No secrets, tokens, or private keys may ever be hardcoded or committed to version control.
- **Configuration & Secrets Separation**:
  - Backend configuration MUST use the `.properties` format (`application.properties`, `application-local.properties`).
  - Main configuration files committed to version control (`application.properties`) MUST ONLY reference environment variables (`${VAR_NAME}`) or safe fallback defaults; they MUST NEVER contain real secrets, API keys, or credentials.
  - Local development overrides and live local keys MUST reside in local configuration files (`application-local.properties`), which MUST be strictly excluded from version control via `.gitignore`.
- Security dependencies and vulnerabilities MUST be actively monitored and resolved promptly.

### VIII. Simplicity Over Complexity

- Every added library, layer, or architectural abstraction MUST have a clear, justified purpose.
- Avoid over-engineering; build for current requirements with clean extension points.

---

## Core Technology Baseline

To ensure consistency across the entire project lifecycle, the standard technology stack is ratified as:

| Domain | Technology Baseline |
|---|---|
| **Backend** | Java Spring Framework / Spring Boot (Spring Security, Spring Data MongoDB, Spring WebSocket), `.properties` configuration |
| **Frontend** | React, TypeScript, Tailwind CSS |
| **Database & Cache** | Document Database (MongoDB) + In-Memory Store/Cache (Redis) |
| **Testing Tools** | JUnit 5, Mockito, Awaitility, Testcontainers (MongoDB, Redis) / Vitest, React Testing Library, Playwright (Frontend) |

---

## Governance

### Amendment Procedure

1. Any team member may propose an amendment by opening a pull request modifying this file.
2. The proposal MUST include a clear technical or architectural rationale for the change.
3. At least **two team members** MUST review and approve before merging.
4. Amendments that remove or weaken a principle require a MAJOR version bump. New principles or stack requirements require a MINOR bump. Clarifications require a PATCH bump.

### Compliance

- Every code review and CI check MUST verify adherence to these principles, the layered architecture, and the testing gates.
- No exceptions may be granted without an approved, time-bounded technical waiver.
- Repeated violations MUST be escalated in team retrospectives.

### Versioning Policy

Follows Semantic Versioning (MAJOR.MINOR.PATCH):
- `MAJOR`: A principle is removed, weakened, or fundamentally redefined.
- `MINOR`: A new principle, tech baseline, or governance rule is added.
- `PATCH`: Wording clarifications, typo fixes, non-semantic refinements.

---

**Version**: 1.5.0 | **Ratified**: TODO(RATIFICATION_DATE) | **Last Amended**: 2026-08-25
