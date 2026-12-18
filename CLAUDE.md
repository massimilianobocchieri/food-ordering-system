# Food Ordering System — Engineering Guidelines

## Tech Stack & Architecture
- **Runtime & Framework:** Java 21, Spring Boot 3.5.x, Maven multi-module.
- **Architecture Style:** Hexagonal Architecture (Ports & Adapters) + Domain-Driven Design (DDD), Saga pattern, and Transactional Outbox.
- **Strict Dependency Rule:** `*-domain-core` modules MUST remain pure Java. Never introduce Spring annotations (`@Service`, `@Component`, `@Transactional`), JPA `@Entity`, or Jackson annotations inside `domain-core`.

## Coding Conventions
- **Java 21 Idioms:** Prefer Java `record` for DTOs, value objects, commands, and domain events. Use compact constructors in domain value objects to enforce invariants.
- **Dependency Injection:** Always use constructor injection with `private final` fields in production code (never field `@Autowired`).
- **Transactions:** Place `@Transactional` only at the application service / use-case boundary (`*-application-service`), never in controllers or repositories.
- **Testing:** Use JUnit 5 + Mockito for unit tests; use Testcontainers (real PostgreSQL/Kafka, never H2) for integration tests.

## Build & Verification Commands
- **Full build & unit tests:** `mvn test`
- **Full verification (including integration tests):** `mvn verify`
- **Single module unit tests (fast feedback):** `mvn test -pl order-service/order-domain/order-domain-core`
- **Compile without running tests:** `mvn test-compile`