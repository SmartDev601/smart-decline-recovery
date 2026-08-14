# Smart Decline Recovery Engine

A sandbox backend for **Volta Electronics** (Brazil, Mexico, Colombia). It classifies payment declines, recommends deterministic retries, and quantifies recoverable revenue — the kind of authorization-optimization service Yuno’s Checkout team would put in front of a merchant.

Volta’s authorization rate fell from 87% to 79%. Roughly 35% of those declines are *soft*: temporary issuer/network failures that can succeed if retried with the right delay and acquirer. This service identifies those opportunities and tells Volta **whether**, **when**, and **how** to retry.

## Stack

| Layer | Choice |
| --- | --- |
| Language | Kotlin 2.1 / Java 21 |
| API | Spring Boot 3.4 (MVC REST) |
| Persistence | PostgreSQL 16, Spring Data JPA, Flyway |
| Docs | OpenAPI / Swagger UI |
| Run | Docker Compose |
| Tests | JUnit 5, MockMvc, Testcontainers |

Amounts are `BigDecimal` / `NUMERIC(12,2)`. No PANs or other PCI data are stored.

## Quick start

**Prerequisites:** Docker, or Java 21 + Docker (for Postgres / tests).

```bash
docker compose up --build
```

Wait until the app is healthy, then:

- API: [http://localhost:8081/api/v1/metrics](http://localhost:8081/api/v1/metrics)
- Swagger UI: [http://localhost:8081/swagger-ui.html](http://localhost:8081/swagger-ui.html)

Docker Compose publishes the app on **8081** (the container still listens on 8080). `gradle bootRun` uses **8080** unless you set `SERVER_PORT`.

On startup the service seeds **~800–900 deterministic transactions** across 7 days (seed `42`), unless the database already has rows.

### Local JVM (optional)

Requires **JDK 21** and **Gradle 8.13+**. The Gradle Foojay toolchain plugin will download JDK 21 if needed.

```bash
docker compose up -d postgres
gradle bootRun
```

```bash
gradle test
```

## Demo flow (reviewer)

These three calls cover the acceptance criteria: **decline analysis**, **retry recommendations**, and **recovery metrics**.

### 1. Decline analysis and classification

```bash
curl -s http://localhost:8081/api/v1/analysis/classifications
curl -s http://localhost:8081/api/v1/analysis/decline-codes
curl -s http://localhost:8081/api/v1/analysis/recovery-opportunity
```

You should see Hard / Soft-High / Soft-Medium / Soft-Low counts with percentages, the most common decline codes, and soft-decline GMV by country and acquirer.

### 2. Retry recommendations

Submit a declined transaction and inspect the recommendation (timing, routing, priority):

```bash
curl -s -X POST http://localhost:8081/api/v1/transactions \
  -H "Content-Type: application/json" \
  -d "{\"amount\": 199.90, \"country\": \"MX\", \"acquirer\": \"ACQUIRER_A\", \"paymentMethod\": \"CREDIT\", \"status\": \"DECLINED\", \"declineCode\": \"ISSUER_TIMEOUT\", \"idempotencyKey\": \"demo-timeout-1\"}"
```

Compare strategies — same endpoint, different codes:

```bash
curl -s -X POST http://localhost:8081/api/v1/retries/recommend \
  -H "Content-Type: application/json" \
  -d "{\"amount\": 80.00, \"country\": \"BR\", \"acquirer\": \"ACQUIRER_B\", \"declineCode\": \"STOLEN_CARD\"}"

curl -s -X POST http://localhost:8081/api/v1/retries/recommend \
  -H "Content-Type: application/json" \
  -d "{\"amount\": 80.00, \"country\": \"BR\", \"acquirer\": \"ACQUIRER_B\", \"declineCode\": \"INSUFFICIENT_FUNDS\"}"

curl -s -X POST http://localhost:8081/api/v1/retries/recommend \
  -H "Content-Type: application/json" \
  -d "{\"amount\": 80.00, \"country\": \"CO\", \"acquirer\": \"ACQUIRER_C\", \"declineCode\": \"DO_NOT_HONOR\", \"retryAttempt\": 2}"
```

Expected:

| Code | shouldRetry | timing | routing |
| --- | --- | --- | --- |
| `STOLEN_CARD` | false | `DO_NOT_RETRY` | none |
| `INSUFFICIENT_FUNDS` | true | `SIX_HOURS` | same acquirer |
| `DO_NOT_HONOR` at attempt 2 | false | `DO_NOT_RETRY` | limit exceeded (max 2) |

List the retry queue by interval:

```bash
curl -s "http://localhost:8081/api/v1/retries/schedule?timing=ONE_HOUR"
curl -s "http://localhost:8081/api/v1/retries/schedule?timing=IMMEDIATE"
curl -s "http://localhost:8081/api/v1/retries/schedule?timing=SIX_HOURS"
curl -s "http://localhost:8081/api/v1/retries/schedule?timing=TWENTY_FOUR_HOURS"
```

### 3. Metrics and recovery opportunity

```bash
curl -s http://localhost:8081/api/v1/metrics
curl -s http://localhost:8081/api/v1/metrics/acquirers
curl -s http://localhost:8081/api/v1/simulation/retry-impact
```

`/metrics` reports authorization rate, soft-decline rate, and retry-eligible volume. `/simulation/retry-impact` estimates recovered GMV if the retry policy had been applied (stretch goal C). `/metrics/acquirers` ranks acquirers by country and payment method; alternate-acquirer retries use that ranking (stretch goal A).

## Decline classification and retry rules

Unknown or missing codes default to **hard / do not retry** — the safe default for payment retries.

| Decline code | Class | Retry? | Timing | Routing | Max attempts | Why |
| --- | --- | --- | --- | --- | --- | --- |
| `STOLEN_CARD` | Hard | No | — | — | 0 | Fraud / pickup; retrying can trigger alerts |
| `LOST_CARD` | Hard | No | — | — | 0 | Same as stolen |
| `CLOSED_ACCOUNT` | Hard | No | — | — | 0 | Permanent issuer state |
| `INVALID_CARD` | Hard | No | — | — | 0 | Credentials will not succeed |
| `SUSPECTED_FRAUD` | Hard | No | — | — | 0 | Do not retry a fraud block |
| `EXPIRED_CARD` | Hard | No | — | — | 0 | Customer must update the card |
| `ISSUER_TIMEOUT` | Soft High | Yes | Immediate | Alternate acquirer | 3 | Transient network; switch rails |
| `SYSTEM_MALFUNCTION` | Soft High | Yes | Immediate | Alternate acquirer | 3 | Processor error; switch rails |
| `ISSUER_UNAVAILABLE` | Soft High | Yes | 1 hour | Alternate acquirer | 3 | Host down / maintenance |
| `DO_NOT_HONOR` | Soft Medium | Yes | 1 hour | Alternate acquirer | 2 | Vague ISO 05; often routing-sensitive |
| `INSUFFICIENT_FUNDS` | Soft Medium | Yes | 6 hours | Same acquirer | 2 | Customer may fund the account |
| `VELOCITY_EXCEEDED` | Soft Medium | Yes | 24 hours | Same acquirer | 2 | Cool down; same rail |
| `EXCEEDS_WITHDRAWAL_LIMIT` | Soft Medium | Yes | 24 hours | Same acquirer | 2 | Period limit reset |
| `REFER_TO_ISSUER` | Soft Low | Optional | 24 hours | Alternate acquirer | 1 | Low probability |
| `RESTRICTED_CARD` | Soft Low | Optional | 24 hours | Same acquirer | 1 | Product restriction; do not thrash routing |

Logic lives in [`DeclineCodeCatalog.kt`](src/main/kotlin/com/yuno/recovery/domain/DeclineCodeCatalog.kt) and [`RetryOrchestrator.kt`](src/main/kotlin/com/yuno/recovery/domain/RetryOrchestrator.kt). Given the same transaction and decline code, the recommendation is deterministic.

**Alternate acquirer selection:** pick the other acquirer with the highest historical authorization rate in that country. If there is no history yet, fall back to A → B → C.

## API

Base path: `/api/v1`

| Method | Path | Purpose |
| --- | --- | --- |
| `POST` | `/transactions` | Ingest one event; classify and store a recommendation if declined |
| `POST` | `/transactions/bulk` | Batch ingest |
| `GET` | `/transactions/{id}` | Fetch one transaction |
| `GET` | `/transactions` | Filter (`country`, `acquirer`, `status`, `declineCode`) + pagination |
| `GET` | `/analysis/classifications` | Hard vs soft breakdown |
| `GET` | `/analysis/decline-codes` | Code frequency + classification |
| `GET` | `/analysis/recovery-opportunity` | Soft-decline GMV by country / acquirer |
| `POST` | `/retries/recommend` | Recommendation for a snapshot (not persisted) |
| `GET` | `/retries/transactions/{id}` | Stored recommendation |
| `GET` | `/retries/schedule?timing=` | Queue for `IMMEDIATE`, `ONE_HOUR`, `SIX_HOURS`, `TWENTY_FOUR_HOURS` |
| `GET` | `/metrics` | Auth rate, soft-decline rate, recovery volume |
| `GET` | `/metrics/acquirers` | Acquirer ranking |
| `GET` | `/simulation/retry-impact` | Estimated recovered revenue |
| `GET` | `/actuator/health` | Liveness |

Duplicate `idempotencyKey` values return **409**. Validation errors use RFC 7807 Problem Details.

### Metric definitions

- **Authorization rate** = approved attempts / all attempts (retries count as attempts)
- **Soft decline rate** = soft declines / all declines
- **Potential recovery volume** = sum of amounts on *retry-eligible* soft declines (`shouldRetry = true`)

## Test data

Generated on first boot (`Random(42)`):

- ~800 first attempts over 7 days starting 2026-08-07
- Country mix: **BR 50% / MX 30% / CO 20%**
- Acquirers A/B/C with uneven strength (e.g. B stronger in Mexico, C stronger in Colombia) so ranking is meaningful
- Target first-attempt auth rate ~79%
- 15 decline codes, weighted toward `DO_NOT_HONOR`, `INSUFFICIENT_FUNDS`, `ISSUER_TIMEOUT`
- Amounts $15.00–$800.00
- ~15% of soft declines have a follow-up attempt; a subset has a second attempt

## Tests

```bash
gradle test
```

- Unit tests for every catalogued decline code and for retry timing, routing, and attempt caps
- Metrics math on a fixture set
- One MockMvc + Testcontainers PostgreSQL flow: ingest → recommendation → metrics → duplicate 409

## Design decisions

- **Rules, not ML.** Reviewers can explain every recommendation from the catalog. Production could later add issuer-level models without changing the API.
- **Recommend, do not fire.** The engine does not call acquirers or sleep until `scheduledAt`. Volta (or a worker) executes the retry and posts the result as a new transaction with `retryAttempt` and `originalTransactionId`.
- **Snapshot recommendations.** Declined ingest persists the decision so `/retries/schedule` is a query, not a full-table recompute.
- **Safe default.** Unknown codes are hard declines.
- **Layered packages.** `domain` has no Spring. Classification and orchestration are unit-tested in isolation.

### What production would add

Event-driven ingest (Kafka / outbox) so authorization events are not lost, a scheduler to emit retry commands, Redis for hot acquirer stats, and Datadog/OpenTelemetry on the decision path. Those are omitted here so the prototype stays runnable in minutes.

## Assumptions

- Amounts are USD-equivalent, as specified in the challenge.
- Simulation success rates: Soft-High **35%**, Soft-Medium **22%**, Soft-Low **10%** (inside the 15–40% industry band cited in the brief). They are documented estimates, not measured conversion.
- Three synthetic acquirers stand in for local and international processors.
- No 3DS / SCA step-up; the prototype stops at authorization decline handling.
