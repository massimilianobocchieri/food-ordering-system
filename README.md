# Food Ordering System — Event-Driven Microservices & DDD

[![Java CI with Maven](https://github.com/massimilianobocchieri/food-ordering-system/actions/workflows/ci.yml/badge.svg)](https://github.com/massimilianobocchieri/food-ordering-system/actions/workflows/ci.yml)
[![Quality Gate Status](https://sonarcloud.io/api/project_badges/measure?project=massimilianobocchieri_food-ordering-system&metric=alert_status)](https://sonarcloud.io/summary/new_code?id=massimilianobocchieri_food-ordering-system)
[![Coverage](https://sonarcloud.io/api/project_badges/measure?project=massimilianobocchieri_food-ordering-system&metric=coverage)](https://sonarcloud.io/summary/new_code?id=massimilianobocchieri_food-ordering-system)

A distributed, event-driven microservices architecture built with **Java 21** and **Spring Boot 3.5**, implementing **Domain-Driven Design (DDD)**, **Clean / Hexagonal Architecture**, **SAGA Orchestration**, **CQRS**, and the **Transactional Outbox Pattern** with **Debezium CDC**.

> **Context & Attribution:** Built upon the reference implementation from Ali Gelenler's Udemy course (*"Microservices: Clean Architecture, DDD, SAGA, Outbox & Kafka"*) — see [agelenler/food-ordering-system](https://github.com/agelenler/food-ordering-system).
>
> - **Original baseline:** Core domain model, hexagonal structure, SAGA orchestration, Transactional Outbox, and Kafka/Debezium topology.
> - **Extensions in this repository:** Java 21 / Spring Boot 3.5 upgrade, bundled Maven Wrapper (`./mvnw`), ArchUnit fitness functions, Testcontainers integration tests, Cucumber ATDD specifications, JaCoCo / SonarQube quality gates, OpenTelemetry LGTM observability, and C4 Architecture-as-Code diagrams.

> **Architectural Trade-off Note:** This repository is intentionally designed as an **architectural reference sandbox** to demonstrate distributed systems patterns (Hexagonal/DDD, SAGA, Outbox/CDC, Observability, CI/CD) in a familiar domain. For a real-world greenfield MVP with modest traffic and a single team, a **modular monolith** (e.g., **Spring Modulith**) backed by a single PostgreSQL instance with **isolated schemas per module** would be the pragmatic default—preserving clear domain boundaries without paying the operational complexity of Kafka, Debezium, and distributed transactions upfront.
---

## Architecture & Core Patterns

- **Hexagonal & Clean Architecture:** Strict separation between `domain-core` (pure business logic and domain invariants), `application-service` (use cases, ports, and outbox orchestration), `dataaccess` (JPA/PostgreSQL adapters), `messaging` (Kafka producers/consumers with Avro schemas), and `container` (Spring Boot wiring).
- **Domain-Driven Design (DDD):** Bounded contexts modeled around core aggregates (`Order`, `Payment`, `Restaurant`, `Customer`), rich domain entities, value objects, and domain events.
- **Distributed Transactions via SAGA Pattern:** Coordinates multi-service order processing (`Order -> Payment -> Restaurant`) with compensating transactions to guarantee eventual consistency across services.
- **CQRS & Event-Carried State Transfer:** Decouples query/validation paths from write ownership — `customer-service` publishes customer lifecycle events while `order-service` maintains a local read-optimized replica to validate orders asynchronously without synchronous cross-service calls.
- **Transactional Outbox & Debezium CDC:** Atomic persistence of domain state and outbox events within the same local PostgreSQL transaction, capturing WAL changes via **Debezium** and streaming them reliably to **Apache Kafka** (with Confluent Schema Registry & Avro).
- **Concurrency Control & Idempotency:** Built-in protection against duplicate processing and race conditions using **Optimistic Locking (`@Version`)**, composite database constraints (`saga_id` + `outbox_status`), and state-machine guards in event listeners.
- **Swappable LLM / AI Integration:** Dedicated AI module built on **Spring AI 1.1** supporting externalized provider configuration — seamlessly switching between **OpenAI** cloud endpoints and self-hosted local models via **Ollama** behind clean architectural boundaries.
- **End-to-End Observability (OpenTelemetry LGTM):** Distributed tracing, metrics, and centralized logs exported via **OTLP** (`4317` gRPC / `4318` HTTP) to an all-in-one **Grafana + Prometheus + Tempo + Loki** stack (`grafana/otel-lgtm`) with automatic `traceId` propagation across REST and direct Kafka boundaries, complemented by business correlation IDs (`sagaId`, `orderId`, `customerId`) across Debezium CDC hops.

---

## Services Overview

| Service | Responsibility |
| :--- | :--- |
| **`order-service`** | Entry point REST API; manages order lifecycle, SAGA orchestration steps, local customer read-model (CQRS), and payment/restaurant outbox state. |
| **`payment-service`** | Handles customer credit validation, debit/credit ledger entries, and compensating refunds. |
| **`restaurant-service`** | Validates product availability, restaurant status, and order approval/rejection events. |
| **`customer-service`** | Manages customer creation and propagates customer events to downstream bounded contexts. |
| **`common`** | Shared base domain abstractions (aggregates, entities, value objects, domain events, and shared outbox/saga contracts). |
| **`infrastructure`** | Reusable Kafka producer/consumer wrappers, Avro models, swappable Spring AI (OpenAI / Ollama) module, and Docker Compose setup. |
| **`architecture-tests`** | ArchUnit executable fitness functions enforcing Clean/Hexagonal boundaries, shared kernel purity, and strict bounded-context isolation across all services. |

---

## Tech Stack

- **Language & Framework:** Java 21, Spring Boot 3.5.8, Spring Data JPA, Spring Kafka 3.3, Spring AI 1.1.7 (OpenAI & Ollama)
- **Messaging & CDC:** Apache Kafka (KRaft mode & ZooKeeper setups), Confluent Schema Registry, Apache Avro 1.12, Debezium Connector
- **Database:** PostgreSQL 16
- **Testing & Quality Gates:** JUnit 5, Mockito 5, Testcontainers (PostgreSQL), Cucumber BDD/ATDD, ArchUnit 1.4, JaCoCo 0.8.12, SonarQube, Maven Surefire & Failsafe
- **Observability:** Spring Boot Actuator, Micrometer Tracing (OpenTelemetry OTLP), Grafana LGTM (`grafana/otel-lgtm`: Grafana, Prometheus, Tempo, Loki)
- **Build & Containerization:** Bundled **Maven Wrapper (`./mvnw` / `mvnw.cmd`)** across a 44-module hierarchy, Docker & Docker Compose (multi-broker Kafka cluster, Schema Registry, Kafka Connect/Debezium, PostgreSQL, Kafka UI, Grafana LGTM, local Ollama runtime)
- **Cloud & Orchestration:** Tested locally and on **Google Cloud Platform (GKE)** with **Kubernetes & Helm Charts** (manifests planned for consolidation in this repository)

---

## Getting Started (Local Infrastructure & Observability)

This repository bundles the **Maven Wrapper (`./mvnw` / `mvnw.cmd`)**, so no pre-installed global Maven binary is required — only **JDK 21** and a running **Docker** daemon.

1. **Configure LLM provider settings (OpenAI or local Ollama):**
   When running services with the AI integration module enabled, either export your OpenAI API key or point the application properties to a local Ollama instance (`infrastructure/docker-compose/local_llm_ollama.yml`):
   ```bash
   export OPENAI_API_KEY=your_openai_api_key
   ```

2. **Build the 44-module project (including unit, ArchUnit, Testcontainers & Cucumber tests):**
   Requires a running Docker daemon for Testcontainers-backed integration tests (append `-DskipITs` to build with unit and architecture tests only):
   ```bash
   ./mvnw clean verify
   ```

3. **Start the Docker infrastructure (Kafka KRaft cluster, Schema Registry, PostgreSQL, Debezium):**
   ```bash
   cd infrastructure/docker-compose
   ./start-up.sh
   ```

4. **Start the OpenTelemetry LGTM Observability Stack (Grafana, Prometheus, Tempo, Loki):**
   ```bash
   docker compose -f infrastructure/docker-compose/docker-compose.observability.yml up -d
   ```
   - **Grafana UI:** `http://localhost:3000` (default credentials: `admin` / `admin`)
   - **OTLP Endpoints:** `localhost:4317` (gRPC) and `localhost:4318` (HTTP)

5. **Run the Spring Boot microservices:**
   Start `customer-service`, `order-service`, `payment-service`, and `restaurant-service` from their respective `*-container` modules via your IDE or packaged Docker images.

6. **Tear down the local infrastructure when finished:**
   ```bash
   docker compose -f infrastructure/docker-compose/docker-compose.observability.yml down
   cd infrastructure/docker-compose
   ./shutdown.sh
   ```

---

## Architecture Diagrams (C4 & Sequence)

The architectural topology, hexagonal module boundaries, CQRS projections, and runtime SAGA/Outbox flows are versioned alongside the codebase in [`docs/architecture/`](docs/architecture/) using **PlantUML** and the **C4 Model**:

- **[`01-system-landscape-c4.puml`](docs/architecture/01-system-landscape-c4.puml)** *(C4 Level 2 — Container)*: End-to-end event-driven microservices topology (`Order`, `Payment`, `Restaurant`, `Customer`), isolated PostgreSQL 16 databases, Debezium CDC, Apache Kafka (Avro), and Spring AI integration.
- **[`02-hexagonal-order-service-c4.puml`](docs/architecture/02-hexagonal-order-service-c4.puml)** *(C4 Level 3 — Component)*: Internal hexagonal layout of `order-service` illustrating strict dependency inversion (`adapters -> ports -> pure domain core`) and the `common-domain` shared kernel.
- **[`03-saga-outbox-sequence.puml`](docs/architecture/03-saga-outbox-sequence.puml)** *(UML Sequence)*: Runtime SAGA orchestration and Transactional Outbox flow via Debezium CDC across happy path (`APPROVED`), post-payment compensation (`CANCELLING -> CANCELLED`), and fast-fail payment rejection (`PENDING -> CANCELLED`).
- **[`04-customer-service-cqrs-c4.puml`](docs/architecture/04-customer-service-cqrs-c4.puml)** *(C4 Level 3 — Component)*: Hexagonal command side of `customer-service` and event-driven CQRS read-model projection into `order-service` for zero-latency local customer validation.

### Live Maven Module Dependency Graph

To inspect the real-time compile-time module dependency tree directly from the Maven POM hierarchy (requires Graphviz `dot` installed locally, or omit `-DcreateImage=true` to generate `.dot`/`.puml` sources):

```bash
./mvnw com.github.ferstl:depgraph-maven-plugin:aggregate -DcreateImage=true -DclasspathScope=compile "-Dincludes=com.food.ordering.system*:*"
```

---

## Testing Strategy, Quality Gates & Engineering Workflow

### Multi-Layer Verification Pyramid

The build separates fast, isolated unit and architectural tests from container-backed integration and acceptance tests using **Maven Surefire** and **Maven Failsafe**:

- **Unit Tests (`maven-surefire-plugin`)**: Execute during the `test` phase, validating domain invariants, business rules, and application service use cases with zero external infrastructure dependencies.
- **Architecture Fitness Functions (`architecture-tests` / ArchUnit)**: Execute during the `test` phase via Surefire, enforcing Clean/Hexagonal layer boundaries, framework-free domain and shared-kernel purity, and strict isolation across bounded contexts (`order`, `payment`, `restaurant`, `customer`).
- **Integration Tests (`maven-failsafe-plugin` + Testcontainers)**: Execute during the `integration-test` and `verify` phases against ephemeral **PostgreSQL 16** containers (`@ActiveProfiles("test")`). They verify SAGA concurrency, optimistic locking (`@Version`), and Transactional Outbox persistence against real PostgreSQL `JSONB` and enum types.
- **Acceptance Test-Driven Development (`Cucumber BDD/ATDD`)**: Executable Gherkin feature specifications (`OrderApprovalSaga.feature` via `OrderSpecIT`) exercising end-to-end SAGA orchestration flows against Spring Boot contexts and real PostgreSQL Testcontainers.
- **Code Coverage & Static Analysis (`JaCoCo` + `SonarQube`)**: `jacoco-maven-plugin` instruments unit and integration execution during `verify`, feeding coverage reports and static quality checks into SonarQube.

| Goal | Command | Requirements |
| :--- | :--- | :--- |
| **Unit & architecture tests** (fast feedback) | `./mvnw test` | JDK 21 |
| **Architecture fitness functions only** | `./mvnw test -pl architecture-tests` | JDK 21 |
| **Full build, integration & Cucumber ATDD tests** | `./mvnw clean verify` (or `./mvnw clean install`) | JDK 21, **Docker running** |
| **Full build skipping integration tests** | `./mvnw clean install -DskipITs` | JDK 21 (no Docker required) |
| **Single service integration & ATDD tests** | `./mvnw verify -pl order-service/order-container -am` | JDK 21, **Docker running** |
| **Full build with JaCoCo & SonarQube analysis** | `./mvnw clean verify org.sonarsource.scanner.maven:sonar-maven-plugin:sonar -Dsonar.projectKey=food-ordering-system -Dsonar.projectName='food-ordering-system' -Dsonar.host.url=http://localhost:9090 -Dsonar.token=$SONAR_TOKEN` | JDK 21, **Docker & SonarQube running** |

### Methodology: TDD, ATDD & AI-Augmented Engineering

This codebase evolves through a disciplined **Test-Driven & Architecture-First workflow**:

1. **Specification First (ATDD / TDD):** Business scenarios and SAGA state transitions are captured first as failing Cucumber scenarios or JUnit 5 domain/application tests before modifying production code.
2. **Domain & Boundary Protection:** Pure domain logic remains strictly isolated from Spring, JPA, and Kafka annotations—continuously guarded on every build by ArchUnit fitness functions.
3. **AI-Augmented Engineering Loop:** AI tooling is used intentionally as a *pair-architect and test-adversary*—accelerating edge-case discovery (e.g., concurrent SAGA threads, duplicate outbox delivery, compensating transactions), verifying C4 architectural documentation against actual Maven POM dependencies, and keeping refactoring cycles small, deterministic, and green.

---

## Concurrency: Java 21 Virtual Threads

All four Spring Boot services (`order`, `payment`, `restaurant`, `customer`) run HTTP request handling and `@Scheduled` tasks on **Java 21 virtual threads** (`spring.threads.virtual.enabled: true` in each `*-container` `application.yml`). Enablement followed a read-only audit:

- **No pinning in our code:** No `synchronized` blocks/methods, explicit locks, `ThreadLocal`, custom `ExecutorService`/`ThreadPoolTaskExecutor`, or `@Async` in production code. Concurrency control relies on database-level optimistic/pessimistic locking (`@Version`, `LockModeType`).
- **Library compatibility (all managed by Spring Boot 3.5.8):** PostgreSQL JDBC **42.7.8** and HikariCP **6.3.3** both replaced pinning `synchronized` sections with `ReentrantLock`. **spring-kafka 3.3.11** (with `kafka-clients` 3.9.1) is now resolved from the Boot BOM after removing a stale `3.2.2` override.
- **Architectural fix: no LLM calls inside transactions:** With virtual threads, request concurrency is no longer capped by Tomcat's platform thread pool, so a slow LLM call inside a transaction would hold a HikariCP connection and could exhaust the pool. AI order-note interpretation (`OrderNotesInterpretationHelper`) now runs **before** the transaction, and only the order + payment outbox writes run in a short `@Transactional` method (`OrderCreateHelper.persistOrderAndPaymentOutbox`). An integration test asserts that no transaction is active during the AI call.
- **Kafka consumers:** The custom `kafkaListenerContainerFactory` keeps `@KafkaListener` consumers on platform threads (`concurrency-level` per container).

---

## Architectural Reflections & Roadmap

Architectural improvements identified and progressively addressed beyond the baseline implementation:

- [x] **Clean Exception Boundaries:** Decoupled `infrastructure/kafka/kafka-producer` from `order-domain-core` by replacing `OrderDomainException` in `KafkaMessageHelper` with `KafkaProducerException` (preserving root causes) and isolating `OutboxDataAccessException` per service data-access module.
- [x] **Outbox Payload & Serialization Isolation:** Eliminated shared Jackson-annotated DTOs (`com.food.ordering.system.outbox.payload`) from `infrastructure/outbox` and `*-application-service` modules; moved JSON serialization/deserialization (`snake_case` records) exclusively into `*-dataaccess` and `*-messaging` adapters with unit test coverage.
- [x] **Full Dependency Inversion on Outbox Contracts:** Moved `OutboxStatus` and `OutboxScheduler` into `common-domain` (Shared Kernel), relocated all `@Scheduled` `*OutboxCleanerScheduler` driving adapters into their respective `*-container` modules with local `@EnableScheduling`, and removed the obsolete `infrastructure/outbox` module entirely.
- [x] **Full Dependency Inversion on Saga Contracts:** Moved `SagaStatus`, `SagaStep`, and `SagaConstants` into `common-domain` (Shared Kernel) and removed the empty `infrastructure/saga` module, eliminating all remaining infrastructure dependencies from `*-application-service` layers.
- [x] **Automated Architecture Governance (ArchUnit):** Added a dedicated `architecture-tests` module running executable fitness functions in `./mvnw test` to enforce hexagonal layer isolation, framework-free domain/shared-kernel boundaries, and zero cross-bounded-context coupling.
- [x] **Architecture-as-Code Documentation (C4 & UML Sequence):** Versioned C4 Level 2 (Container), C4 Level 3 (Component), and runtime SAGA/CDC sequence diagrams in [`docs/architecture/`](docs/architecture/) using PlantUML.
- [x] **Expanded Domain, Integration & Cucumber ATDD Coverage:** Added comprehensive unit test suites across domain and application layers, Testcontainers-backed repository/SAGA integration tests, and executable Cucumber BDD/ATDD specifications (`OrderSpecIT`) backed by JaCoCo coverage reporting and SonarQube static analysis.
- [x] **End-to-End Observability & Centralized Logging (OpenTelemetry LGTM):** Integrated Spring Boot Actuator, Micrometer Tracing (OTLP), and an all-in-one Grafana LGTM stack (`Grafana + Prometheus + Tempo + Loki`) with cross-service `traceId` correlation across HTTP and Kafka flows.
- [x] **Lean Logging Dependencies:** Domain and application-service modules depend only on `slf4j-api` at compile scope (no Spring Boot starter logging or Logback leaked from the root POM).
- [ ] **Dedicated Consumer Inbox Pattern:** Complement the existing optimistic locking and `saga_id` outbox guards with an explicit `processed_events` (Inbox) table on receiving services keyed by `eventId` for uniform deduplication across all consumers.
- [ ] **Outbox Consistency in `customer-service`:** Extend the Transactional Outbox + Debezium CDC flow to `customer-service` for uniform reliability across all bounded contexts.
- [ ] **Outbox Archiving Strategy:** Add a cold archive table strategy prior to scheduled outbox cleanup for long-term auditability and replay diagnostics.
- [ ] **Kubernetes & Helm Consolidation:** Bring the local and GKE Kubernetes manifests and Helm charts directly into this repository alongside CI/CD automation.
- [ ] **API & Event Security (OAuth2 / OIDC & Broker Hardening):** Introduce Spring Security Resource Server with JWT/OIDC authentication and role-based access control (RBAC) on REST endpoints, enforce ownership checks between authenticated principals and domain aggregates, and enable SASL/TLS encryption on Apache Kafka and Schema Registry.
- [ ] **W3C Trace Context Propagation Across Debezium CDC:** Persist the active OpenTelemetry `traceparent` header into outbox records and enable Debezium's OpenTelemetry tracing SMT (`io.debezium.tracing.Tracing`) to bridge distributed traces seamlessly across PostgreSQL WAL capture into downstream Kafka consumers.
- [ ] **HTTP API Idempotency (`Idempotency-Key`) on Edge Services:** Protect mutating `POST` endpoints on the two HTTP entry points (`order-service` and `customer-service`) with optional `Idempotency-Key` support backed by request payload hashing, cached response replay, conflict detection (`409`/`422`) on mismatched payloads, and scheduled cleanup—developed via **Cucumber ATDD / TDD** inside the REST adapter layer without leaking HTTP concerns into the domain core.
- [ ] **OpenAPI 3.0 Contract-First Specifications:** Publish versioned OpenAPI 3.0 specs covering `POST` and `GET` endpoints for `order-service` and `customer-service` (the sole HTTP-facing bounded contexts; `payment-service` and `restaurant-service` remain Kafka-only) to enable automated client/DTO generation, living API documentation, and contract validation.