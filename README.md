# Order Service

A REST API for managing customer orders, built with Spring Boot 3.

---

## Table of Contents

- [Project Overview](#project-overview)
- [Architecture](#architecture)
- [Domain Model & Order Lifecycle](#domain-model--order-lifecycle)
- [API Endpoints](#api-endpoints)
- [Assumptions & Trade-offs](#assumptions--trade-offs)
- [How to Run](#how-to-run)
- [API Examples (curl)](#api-examples-curl)
- [Testing](#testing)
- [What Would Be Improved with More Time](#what-would-be-improved-with-more-time)

---

## Project Overview

Order Service exposes a lean REST API that allows customers to **create**, **retrieve**, **list**, and **process** orders. Each order follows a defined lifecycle enforced at the service layer.

**Tech stack:** Java 17, Spring Boot 3.2, Spring Data JPA, H2 (in-memory), Flyway, Lombok, JUnit 5, Mockito, SpringDoc OpenAPI

---

## Architecture

```
src/main/java/com/orderservice/
├── config/          # OpenAPI / Spring configuration beans
├── controller/      # HTTP layer – request mapping, response codes
├── service/         # Business logic and state machine
├── repository/      # JPA repositories (Spring Data)
├── domain/          # JPA entities and enums (pure domain model)
├── dto/             # Request / response records (API contract)
└── exception/       # Custom exceptions + global @ControllerAdvice handler
```

### Layer responsibilities

| Layer | Responsibility |
|---|---|
| **Controller** | Parse HTTP input, delegate to service, map HTTP status codes |
| **Service** | All business logic, state-machine transitions, DTO ↔ entity mapping |
| **Repository** | JPA persistence, no business logic |
| **Domain** | JPA entities – just data and JPA lifecycle hooks |
| **DTO** | Immutable Java records used as API contract, validated with Bean Validation |
| **Exception** | Typed exceptions + a single `@RestControllerAdvice` for structured error responses |

---

## Domain Model & Order Lifecycle

### Order

| Field | Type | Notes |
|---|---|---|
| `orderNumber` | String | Required, non-blank |
| `userId` | BIGINT | Required, non-blank |
| `items` | List\<OrderItem\> | At least one item required |
| `totalAmount` | BigDecimal | Computed from items on create |
| `status` | OrderStatus | Managed by state machine |
| `createdAt` | LocalDateTime | Set on first persist |
| `updatedAt` | LocalDateTime | Updated on every save |

### OrderItem

| Field | Type | Notes |
|---|---|---|
| `productName` | String | Required, non-blank |
| `quantity` | int | Minimum 1 |
| `price` | BigDecimal | Minimum 0.01 |

### State machine

```
           ┌──────────┐
  create   │          │
 ────────► │ PENDING  │
           │          │
           └────┬─────┘
                │ process
                ▼
           ┌──────────────┐
           │  PROCESSING  │
           └──────┬───────┘
          process │
         ┌────────┴────────┐
         │ (default/COMPLETE)│ (outcome: FAIL)
         ▼                 ▼
    ┌─────────┐       ┌────────┐
    │COMPLETED│       │ FAILED │
    └─────────┘       └────────┘
```

Attempting to process a `COMPLETED` or `FAILED` order returns **409 Conflict**.

---

## API Endpoints

| Method | Path | Description |
|---|---|---|
| `POST` | `/orders` | Create a new order |
| `GET` | `/orders/{id}` | Retrieve an order by ID |
| `GET` | `/orders` | List all orders |
| `POST` | `/orders/{id}/process` | Advance order through lifecycle |

Full interactive documentation available at **`/swagger-ui.html`** when the service is running.

---

## Assumptions & Trade-offs

| Area | Decision | Reasoning |
|---|---|---|
| **Database** | H2 in-memory | Simplicity for local/test runs; Flyway migrations make it trivial to swap for Postgres |
| **Total amount** | Computed on create, stored | Avoids re-computation on every read; consistent snapshot of pricing at order time |
| **Process outcome** | Optional body `{"outcome":"FAIL"}` | Allows explicit failure simulation without a separate endpoint; body is optional to keep the happy-path call simple |
| **Item IDs** | Auto-increment `Long` | Items have no identity outside their parent order |
| **Fetch strategy** | `LAZY` for items |
| **Validation** | Bean Validation on DTOs | Fails fast at the HTTP boundary; business-rule validation stays in the service |
| **Error format** | Single `ErrorResponse` record | Consistent, predictable structure for all error responses |
| **Auth** | None | Out of scope ; would add Spring Security + JWT in production |

---

## How to Run

### Prerequisites

- Java 17+
- Gradle 8+

### Local (Gradle)

```bash
cd order-service

gradle clean build

# Run the application
gradle bootRun
```

The service starts on **http://localhost:8080**.

| URL | Description |
|---|---|
| `http://localhost:8080/swagger-ui.html` | Swagger UI |
| `http://localhost:8080/api-docs` | OpenAPI JSON |
| `http://localhost:8080/h2-console` | H2 web console (JDBC URL: `jdbc:h2:mem:orderdb`) |

### Docker

```bash

# Clone the repository
git clone https://github.com/Umesh-Pai/order-service.git

cd order-service 

# Build the image
docker build -t order-service .

# Run the container
docker run -d -p 8080:8080 --name order-service order-service

# Alternatively pull from Docker Hub
docker pull umesh0166/order-service:1.0

# Run the container
docker run -d -p 8080:8080 umesh0166/order-service:1.0

```

---

## API Examples (curl)

### Create an order

```bash
curl -s -X POST http://localhost:8080/orders \
  -H "X-User-Id: 1" \
  -H "Content-Type: application/json" \
  -d '{
    "items": [
      { "productName": "Widget A", "quantity": 2, "price": 10.00 }
    ]
  }' | jq .
```

Response `201 Created`:
```json
{
  "orderNumber": "ORD-20260315-0001",
  "items": [
    { "productName": "Widget A", "quantity": 2, "price": 10.00 }
  ],
  "totalAmount": 20.00,
  "status": "PENDING",
  "createdAt": "2024-01-01T12:00:00",
  "updatedAt": "2024-01-01T12:00:00"
}
```

### Retrieve an order

```bash
curl -s http://localhost:8080/orders/{id} | jq .
```

### List all orders

```bash
curl -s http://localhost:8080/orders | jq .
```

### Process an order (PENDING → PROCESSING)

```bash
curl -s -X POST http://localhost:8080/orders/{id}/process | jq .
```

### Process an order (PROCESSING → COMPLETED)

```bash
curl -s -X POST http://localhost:8080/orders/{id}/process | jq .
```

### Process an order (PROCESSING → FAILED)

```bash
curl -s -X POST http://localhost:8080/orders/{id}/process \
  -H "Content-Type: application/json" \
  -d '{"outcome": "FAIL"}' | jq .
```

### Validation error (400)

```bash
curl -s -X POST http://localhost:8080/orders \
  -H "Content-Type: application/json" \
  -d '{"items": []}' | jq .
```

Response `400 Bad Request`:
```json
{
  "timestamp": "2024-01-01T12:00:00",
  "status": 400,
  "error": "Bad Request",
  "message": "Items cannot be blank",
  "path": "/orders"
}
```

### Invalid state transition (409)

```bash
# After order reaches COMPLETED, calling process again returns:
curl -s -X POST http://localhost:8080/orders/{id}/process | jq .
```

Response `409 Conflict`:
```json
{
  "timestamp": "2024-01-01T12:00:00",
  "status": 409,
  "error": "Conflict",
  "message": "Cannot process an order in 'COMPLETED' state. The order has reached a terminal state.",
  "path": "/orders/{id}/process"
}
```

---

## Testing

```bash
# Run all tests
gradle test

# Run with test report
gradle test jacocoTestReport
```

### Test coverage

| Layer | What is tested |
|---|---|
| **Service** | Total calculation, state-machine transitions, not-found errors |
| **Controller** | HTTP status codes, request validation, error response shape |

Tests are structured with JUnit 5 `@Nested` classes for readability.

---

## What Would Be Improved with More Time

| Area | Improvement |
|---|---|
| **Database** | Replace H2 with PostgreSQL |
| **Observability** | Add Micrometer metrics + Spring Boot Actuator health endpoints |
| **Pagination** | Add `Pageable` support to `GET /orders` for large datasets |
| **Auth** | JWT-based authentication |
| **Event-driven** | Publish domain events (e.g., `OrderProcessed`) via Kafka |
| **Audit log** | Track who changed what and when using an order history table |
| **CI/CD** | build → test → Docker push |
| **Config** | Externalize sensitive config via environment variables for each environment like SIT, Production etc|