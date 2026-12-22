# Food Ordering System — Engineering Guidelines

## Tech Stack & Architecture
- **Runtime & Framework:** Java 21, Spring Boot 3.5.x, Maven multi-module.
- **Architecture Style:** Hexagonal Architecture (Ports & Adapters) + Domain-Driven Design (DDD), Saga pattern, and Transactional Outbox.
- **Strict Dependency Rule:** `*-domain-core` modules MUST remain pure Java. Never introduce Spring annotations (`@Service`, `@Component`, `@Transactional`), JPA `@Entity`, or Jackson annotations inside `domain-core`.

## Coding Conventions
- Java 21 Idioms: Prefer Java record for DTOs, value objects, commands, and domain events. Use compact constructors in domain value objects to enforce invariants.
  - Intentional exceptions: keep `BaseId` hierarchy, `Money`, and `StreetAddress` as `class` (records cannot extend classes; `Money` and `StreetAddress` override `equals`/`hashCode` with domain-specific semantics). Keep existing Lombok `@Builder` DTOs as immutable classes to avoid unnecessary refactoring churn (`getXxx()` → `xxx()`).
- Dependency Injection: Always use constructor injection with private final fields in production code (never field @Autowired).
- Transactions: Place @Transactional only at the application service / use-case boundary (*-application-service), never in controllers or repositories.
- Testing: Use JUnit 5 + Mockito for unit tests; use Testcontainers (real PostgreSQL/Kafka, never H2) for integration tests.
- Comments: Do NOT add comments inside code unless strictly necessary to explain a non-obvious invariant or workaround.

## Concurrency & Virtual Threads
- **Virtual threads are enabled:** Java 21 virtual threads are on (`spring.threads.virtual.enabled: true`) in all four `*-container` services (`order`, `payment`, `restaurant`, `customer`).
- **No blocking external calls inside transactions:** Never perform blocking external HTTP/LLM calls inside `@Transactional` methods. Request concurrency is no longer capped by a platform thread pool, so a transaction held open across a slow remote call exhausts the HikariCP connection pool. Run the remote call first, outside the transaction, then pass its result into a short `@Transactional` method (see `OrderCreateCommandHandler` → `OrderNotesInterpretationHelper` + `OrderCreateHelper.persistOrderAndPaymentOutbox`).
- **Kafka listeners stay on platform threads:** The custom `kafkaListenerContainerFactory` in `infrastructure/kafka/kafka-consumer` (`KafkaConsumerConfig`) is not auto-configured by Spring Boot, so `@KafkaListener` consumers keep running on platform threads (`concurrency-level` per container).

## Build & Verification Commands
- **Full build & unit tests:** `mvn test`
- **Full verification (including integration tests):** `mvn verify`
- **Single module unit tests (fast feedback):** `mvn test -pl order-service/order-domain/order-domain-core`
- **Compile without running tests:** `mvn test-compile`
- **Architecture fitness check:** Run `mvn test -pl architecture-tests -Dtest=HexagonalArchitectureTest` whenever adding or moving classes, changing cross-module imports/dependencies, modifying any `pom.xml`, or touching `*-domain-core` / `*-application-service` boundaries. Skip it for docs-only or YAML-only edits.

## Cost & Tooling Hygiene
- **Search before reading:** Always use targeted search (`rg` / `git grep`) before reading full files.
- **Minimal context:** Read only the files strictly relevant to the current task; do not scan unrelated modules.
- **No unsolicited builds:** Do NOT run `mvn test` or `mvn verify` unless explicitly requested. Prefer targeted single-module commands when verification is needed.
- **Audit first:** For exploratory or cleanup tasks, report findings in read-only mode before modifying any file.
- **Concise output:** Keep responses brief and do not repeat large diffs or full file contents unnecessarily.
- **Logging dependencies:** Root inherits only `slf4j-api` at compile scope; `logback-classic` is `test`-scoped only in the 4 `*-domain-core` modules, and runtime logging comes transitively from Spring Boot starters in container/app modules.

## Upcoming Feature Guidelines (OpenAPI 3.0 & Idempotency-Key)
- **Scope:** Apply ONLY to HTTP-facing services (`order-service` and `customer-service`). Never add OpenAPI or HTTP idempotency concerns to `payment-service` or `restaurant-service` (Kafka-only).
- **Hexagonal Boundaries:** Keep `*-domain-core` and `common-domain` 100% framework-free (no Spring, Jackson, Swagger/OpenAPI, or JPA annotations). Place OpenAPI contracts, DTOs, and `Idempotency-Key` handling strictly in REST/application adapter layers.
- **OpenAPI 3.0 Contract-First:**
  - Define versioned OpenAPI 3.0 specs covering both `POST` and `GET` endpoints for `order-service` and `customer-service`.
  - Document error responses (`400`, `404`, `409`/`422` for idempotency conflicts) and declare the optional `Idempotency-Key` header on mutating `POST` endpoints.
  - Keep generated API interfaces/DTOs decoupled from domain entities via explicit mappers.
- **HTTP Idempotency (`Idempotency-Key`):**
  - Activate only when the client sends the `Idempotency-Key` header on `POST`; if absent, preserve standard behavior.
  - Persist key, SHA-256 hash of the canonical request payload, cached HTTP status/body, and expiration timestamp in PostgreSQL (no in-memory maps).
  - **Same key + same payload hash:** replay cached status and body without re-executing domain logic or publishing duplicate outbox events.
  - **Same key + different payload hash:** return `409 Conflict` (or `422 Unprocessable Entity`) without mutating state.
  - **Concurrency:** Guard in-flight duplicate requests with a unique DB constraint / atomic insert (no pinning `synchronized` blocks on virtual threads).
  - Add scheduled cleanup for expired keys.
- **Workflow (ATDD/TDD):**
  - Write failing Cucumber `.feature` scenarios (happy path, replay, mismatched payload conflict, missing header) *before* production code.
  - Do NOT run full `mvn verify` (handled manually or by GitHub Actions CI); stick to targeted single-module unit tests and `HexagonalArchitectureTest` only when asked.