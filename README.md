# Food Ordering System — Event-Driven Microservices & DDD

A distributed, event-driven microservices architecture built with **Java 21** and **Spring Boot**, implementing **Domain-Driven Design (DDD)**, **Clean / Hexagonal Architecture**, **SAGA Orchestration**, **CQRS**, and the **Transactional Outbox Pattern** with **Debezium CDC**.

> **Context & Attribution:** This repository is based on the original implementation from Ali Gelenler's Udemy course (*"Microservices: Clean Architecture, DDD, SAGA, Outbox & Kafka"*) — original repository: [agelenler/food-ordering-system](https://github.com/agelenler/food-ordering-system). Upgraded to Java 21, refined for public reference, and accompanied by critical architectural assessments.

---

## Architecture & Core Patterns

- **Hexagonal & Clean Architecture:** Strict separation between `domain-core` (pure business logic and domain invariants), `application-service` (use cases, ports, and outbox orchestration), `dataaccess` (JPA/PostgreSQL adapters), `messaging` (Kafka producers/consumers with Avro schemas), and `container` (Spring Boot wiring).
- **Domain-Driven Design (DDD):** Bounded contexts modeled around core aggregates (`Order`, `Payment`, `Restaurant`, `Customer`), rich domain entities, value objects, and domain events.
- **Distributed Transactions via SAGA Pattern:** Coordinates multi-service order processing (`Order -> Payment -> Restaurant`) with compensating transactions to guarantee eventual consistency across services.
- **CQRS & Event-Carried State Transfer:** Decouples query/validation paths from write ownership — `customer-service` publishes customer lifecycle events while `order-service` maintains a local read-optimized replica to validate orders asynchronously without synchronous cross-service calls.
- **Transactional Outbox & Debezium CDC:** Atomic persistence of domain state and outbox events within the same local PostgreSQL transaction, capturing WAL changes via **Debezium** and streaming them reliably to **Apache Kafka** (with Confluent Schema Registry & Avro).
- **Concurrency Control & Idempotency:** Built-in protection against duplicate processing and race conditions using **Optimistic Locking (`@Version`)**, composite database constraints (`saga_id` + `outbox_status`), and state-machine guards in event listeners.
- **Swappable LLM / AI Integration:** Dedicated AI module built on **Spring AI** supporting externalized provider configuration — seamlessly switching between **OpenAI** cloud endpoints and self-hosted local models via **Ollama** (through OpenAI-compatible APIs or native Ollama bindings) behind clean architectural boundaries.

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

- **Language & Framework:** Java 21, Spring Boot, Spring Data JPA, Spring Kafka, Spring AI (OpenAI & Ollama)
- **Messaging & CDC:** Apache Kafka (KRaft mode & ZooKeeper setups), Confluent Schema Registry, Apache Avro, Debezium Connector
- **Database & Testing:** PostgreSQL 16, Testcontainers (PostgreSQL), JUnit 5, Maven Surefire & Failsafe
- **Build & Containerization:** Maven (multi-module, including microservice Docker image packaging), Docker & Docker Compose (multi-broker Kafka cluster, Schema Registry, Kafka Connect/Debezium, PostgreSQL, Kafka UI, local Ollama runtime)
- **Cloud & Orchestration:** Tested locally and on **Google Cloud Platform (GKE)** with **Kubernetes & Helm Charts** (manifests planned for consolidation in this repository)

---

## Getting Started (Local Infrastructure)

1. **Configure LLM provider settings (OpenAI or local Ollama):**
   When running services with the AI integration module enabled, either export your OpenAI API key or point the application properties to a local Ollama instance (`infrastructure/docker-compose/local_llm_ollama.yml`):
   ```bash
   export OPENAI_API_KEY=your_openai_api_key
   ```

2. **Build the Maven multi-module project (including unit and integration tests):**
   Requires a running Docker daemon for Testcontainers-backed integration tests (append `-DskipITs` to build with unit tests only):
   ```bash
   mvn clean install
   ```

3. **Start the Docker infrastructure (Kafka KRaft cluster, Schema Registry, PostgreSQL, Debezium):**
   ```bash
   cd infrastructure/docker-compose
   ./start-up.sh
   ```

4. **Run the Spring Boot microservices:**
   Start `customer-service`, `order-service`, `payment-service`, and `restaurant-service` from their respective `*-container` modules via your IDE or packaged Docker images.

5. **Tear down the local infrastructure when finished:**
   ```bash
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
mvn com.github.ferstl:depgraph-maven-plugin:aggregate -DcreateImage=true -DclasspathScope=compile "-Dincludes=com.food.ordering.system*:*"
```

---

## Testing Strategy & Execution

The build separates fast, isolated unit and architectural tests from container-backed integration tests using **Maven Surefire** and **Maven Failsafe**:

- **Unit Tests (`maven-surefire-plugin`)**: Execute during the `test` phase, validating domain invariants, business rules, and application service use cases with zero external infrastructure dependencies.
- **Architecture Fitness Functions (`architecture-tests` / ArchUnit)**: Execute during the `test` phase via Surefire, enforcing Clean/Hexagonal layer boundaries, framework-free domain and shared-kernel purity, and strict isolation across bounded contexts (`order`, `payment`, `restaurant`, `customer`).
- **Integration Tests (`maven-failsafe-plugin`)**: Execute during the `integration-test` and `verify` phases against an ephemeral **PostgreSQL 16** container managed via **Testcontainers** (`@ActiveProfiles("test")`). They verify SAGA concurrency, optimistic locking (`@Version`), and Transactional Outbox persistence against real PostgreSQL `JSONB` and enum types, while keeping Kafka listener auto-startup disabled in `application-test.yml` so database integration tests remain self-contained.

| Goal | Command | Requirements |
| :--- | :--- | :--- |
| **Unit & architecture tests** (fast feedback) | `mvn test` | JDK 21, Maven |
| **Architecture fitness functions only** | `mvn test -pl architecture-tests` | JDK 21, Maven |
| **Full build & integration tests** | `mvn clean verify` (or `mvn clean install`) | JDK 21, Maven, **Docker running** |
| **Full build skipping integration tests** | `mvn clean install -DskipITs` | JDK 21, Maven (no Docker required) |
| **Single service integration tests** | `mvn verify -pl order-service/order-container -am` | JDK 21, Maven, **Docker running** |
---

## Architectural Reflections & Roadmap

Architectural improvements identified and progressively addressed beyond the baseline implementation:

- [x] **Clean Exception Boundaries:** Decoupled `infrastructure/kafka/kafka-producer` from `order-domain-core` by replacing `OrderDomainException` in `KafkaMessageHelper` with `KafkaProducerException` (preserving root causes) and isolating `OutboxDataAccessException` per service data-access module.
- [x] **Outbox Payload & Serialization Isolation:** Eliminated shared Jackson-annotated DTOs (`com.food.ordering.system.outbox.payload`) from `infrastructure/outbox` and `*-application-service` modules; moved JSON serialization/deserialization (`snake_case` records) exclusively into `*-dataaccess` and `*-messaging` adapters with unit test coverage.
- [x] **Full Dependency Inversion on Outbox Contracts:** Moved `OutboxStatus` and `OutboxScheduler` into `common-domain` (Shared Kernel), relocated all `@Scheduled` `*OutboxCleanerScheduler` driving adapters into their respective `*-container` modules with local `@EnableScheduling`, and removed the obsolete `infrastructure/outbox` module entirely.
- [x] **Full Dependency Inversion on Saga Contracts:** Moved `SagaStatus`, `SagaStep`, and `SagaConstants` into `common-domain` (Shared Kernel) and removed the empty `infrastructure/saga` module, eliminating all remaining infrastructure dependencies from `*-application-service` layers.
- [x] **Automated Architecture Governance (ArchUnit):** Added a dedicated `architecture-tests` module running executable fitness functions in `mvn test` to enforce hexagonal layer isolation, framework-free domain/shared-kernel boundaries, and zero cross-bounded-context coupling.
- [x] **Architecture-as-Code Documentation (C4 & UML Sequence):** Versioned C4 Level 2 (Container), C4 Level 3 (Component), and runtime SAGA/CDC sequence diagrams in [`docs/architecture/`](docs/architecture/) using PlantUML.
- [ ] **Dedicated Consumer Inbox Pattern:** Complement the existing optimistic locking and `saga_id` outbox guards with an explicit `processed_events` (Inbox) table on receiving services keyed by `eventId` for uniform deduplication across all consumers.
- [ ] **Outbox Consistency in `customer-service`:** Extend the Transactional Outbox + Debezium CDC flow to `customer-service` for uniform reliability across all bounded contexts.
- [ ] **Outbox Archiving & Observability:** Add an archive table strategy prior to outbox cleanup and integrate distributed tracing (OpenTelemetry / Micrometer), structured correlation IDs, and metrics.
- [ ] **Expanded Domain Test Coverage:** Increase unit and slice test coverage across `application-service` layers to explicitly document and enforce domain invariants.
- [ ] **Kubernetes & Helm Consolidation:** Bring the local and GKE Kubernetes manifests and Helm charts directly into this repository alongside CI/CD automation.