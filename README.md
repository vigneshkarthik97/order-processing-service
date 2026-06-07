# Order Processing Service

A production-quality Spring Boot 3.x REST API that manages the full lifecycle of customer orders — creation, status transitions, cancellation, and background promotion of stale orders. Built with Java 17, JPA/H2, and full OpenAPI documentation; runs with a single command and zero external dependencies.

---

## How to Run

### Start the application
```bash
mvn spring-boot:run
```
The server starts on **http://localhost:8080**.

### Run all tests
```bash
mvn test
```

### Build and verify (clean compile + test)
```bash
mvn clean verify
```

---

## API Reference

All endpoints are under `/api/v1/orders`. Full interactive docs at **http://localhost:8080/swagger-ui.html**.

### 1. Create an order
```bash
curl -s -X POST http://localhost:8080/api/v1/orders \
  -H "Content-Type: application/json" \
  -d '{
    "customerId": "cust-001",
    "items": [
      { "productName": "Widget", "quantity": 2, "unitPrice": 10.00 },
      { "productName": "Gadget", "quantity": 1, "unitPrice": 25.00 }
    ]
  }'
# → 201 Created  { id, customerId, status: "PENDING", totalAmount: 45.00, items: [...] }
```

### 2. Get order by ID
```bash
curl -s http://localhost:8080/api/v1/orders/{id}
# → 200 OK  full order object
# → 404 Not Found if id does not exist
```

### 3. List orders (paginated, optional status filter)
```bash
# All orders, page 0, 20 per page
curl -s "http://localhost:8080/api/v1/orders?page=0&size=20"

# Filter by status
curl -s "http://localhost:8080/api/v1/orders?status=PENDING"
# → 200 OK  Spring Page wrapper: { content: [...], totalElements, totalPages, ... }
```

### 4. Update order status
```bash
curl -s -X PATCH http://localhost:8080/api/v1/orders/{id}/status \
  -H "Content-Type: application/json" \
  -d '{ "status": "PROCESSING" }'
# → 200 OK  updated order
# → 409 Conflict if transition is illegal (e.g. DELIVERED → PENDING)
```

Valid forward transitions:
- `PENDING` → `PROCESSING` or `CANCELLED`
- `PROCESSING` → `SHIPPED`
- `SHIPPED` → `DELIVERED`
- `DELIVERED` and `CANCELLED` are terminal states.

### 5. Cancel an order
```bash
curl -s -X POST http://localhost:8080/api/v1/orders/{id}/cancel
# → 200 OK  { ..., status: "CANCELLED" }
# → 409 Conflict if order is not PENDING
```

### Error shape (all 4xx / 5xx)
```json
{
  "timestamp": "2024-05-01T12:00:00",
  "status": 400,
  "error": "Bad Request",
  "message": "customerId: must not be blank",
  "path": "/api/v1/orders"
}
```

---

## Architecture Overview

```
HTTP Request
     │
     ▼
┌─────────────────────┐
│   OrderController   │  REST layer — validates input, delegates, maps HTTP codes
└────────┬────────────┘
         │
         ▼
┌─────────────────────┐
│    OrderService     │  Business logic — state machine, computation, invariants
└────────┬────────────┘
         │
         ▼
┌─────────────────────┐
│  OrderRepository    │  Spring Data JPA — DB access, bulk queries
└────────┬────────────┘
         │
         ▼
      H2 / JPA (Order, OrderItem entities)
```

**Why layered?** Each layer has a single axis of change. Controller changes when the HTTP contract changes; Service changes when business rules change; Repository changes when the data model changes. This separation makes each layer independently testable and the codebase easy to navigate.

**Supporting components:**
- `OrderMapper` — entity↔DTO conversion, isolated from both controller and service.
- `OrderStatusScheduler` — background promotion of PENDING → PROCESSING via a single bulk UPDATE.
- `GlobalExceptionHandler` — converts domain exceptions to a consistent error envelope; no stack traces leak.

---

## Design Decisions

| Decision | Rationale |
|---|---|
| **H2 in-memory** | Zero external dependencies — `mvn spring-boot:run` works anywhere. JPA abstracts the dialect, so swapping to PostgreSQL in production requires only a dependency and a `spring.datasource.url` change. |
| **Layered architecture** | Controller → Service → Repository follows the single-responsibility principle. Each layer is independently unit-testable (MockMvc for controllers, Mockito for services). |
| **DTOs over entities** | Exposing JPA entities couples the API contract to the persistence model. DTOs let each evolve independently and prevent accidental serialisation of Hibernate proxies. |
| **`@Scheduled` over a job framework** | For a single periodic task, Spring's built-in scheduling is sufficient and adds no dependencies. A framework like Quartz adds clustering/persistence of job state — worth it only when you need distributed scheduling. |
| **Optimistic locking (`@Version`)** | Prevents concurrent status updates from silently overwriting each other. Under contention the second writer gets an `OptimisticLockException` (HTTP 409), which is honest and recoverable. |
| **Bulk `@Modifying` query in scheduler** | Avoids N+1 DB round-trips; a single `UPDATE … WHERE status = 'PENDING'` is O(1) in DB round-trips regardless of order count. |

---

## Trade-offs and Future Improvements

| Area | Current state | Production recommendation |
|---|---|---|
| **Database** | H2 in-memory; state is lost on restart | PostgreSQL + Flyway migrations for schema versioning and durability |
| **Containerisation** | None | Multi-stage `Dockerfile` + `docker-compose.yml` with the DB service |
| **Authentication** | None | Spring Security + JWT or OAuth2 for API consumers |
| **Idempotency** | Create is not idempotent | Accept an `Idempotency-Key` header on POST; store key→orderId in a dedup table |
| **Scheduler failures** | Exceptions swallowed by scheduler thread | Wrap in try/catch, emit metrics, alert on consecutive failures; consider a dead-letter strategy |
| **Observability** | SLF4J logs only | Micrometer + Prometheus/Grafana for metrics; distributed tracing with OpenTelemetry |
| **Pagination** | Offset-based | Keyset/cursor pagination for large datasets to avoid deep-offset performance degradation |
| **Test coverage** | >80% on service + controller | Add contract tests (Spring Cloud Contract) and load tests (Gatling/k6) |

---

## Useful URLs (while running)

| URL | Purpose |
|---|---|
| http://localhost:8080/swagger-ui.html | Interactive API documentation |
| http://localhost:8080/api-docs | Raw OpenAPI 3 JSON |
| http://localhost:8080/h2-console | H2 database console (JDBC URL: `jdbc:h2:mem:orderdb`) |
