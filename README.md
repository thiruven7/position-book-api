# Position Book API

A REST API, built with Java 21 and Spring Boot 4.2, that keeps the quantity of each traded security held by each trading account **in memory**. It accepts trade events (`BUY`, `SELL`, `CANCEL`) and returns the current position for an account and security, together with the events behind it.

---

## Tech Stack

- **Language & Framework:** Java 21, Spring Boot 4.2
- **Build Tool:** Maven (wrapper included)
- **API Documentation:** Springdoc OpenAPI (Swagger UI)
- **Observability:** Spring Boot Actuator
- **Testing & Coverage:** JUnit 5, Mockito, MockMvc, SpringBootTest, JaCoCo
- **Utilities:** Lombok, Bean Validation (`jakarta.validation`)

---

## Running the Application

Requirements: JDK 21. Maven does not need to be installed; the wrapper is included.

```bash
./mvnw spring-boot:run       # starts the service on http://localhost:8092
```

Once running:

- **Swagger UI:** `http://localhost:8092/swagger-ui.html`
- **OpenAPI Spec (JSON):** `http://localhost:8092/v3/api-docs`
- **Actuator Health:** `http://localhost:8092/actuator/health`

To run the tests and generate the coverage report, see [Testing & Coverage](#testing--coverage).

---

## API

Base path: `/api/positionbook/v1`

| Method | Path | Purpose |
|---|---|---|
| `POST` | `/events` | Process one or more trade events, in the order given |
| `GET` | `/positions/{account}/{security}` | Get the current position and its events |

### `POST /events`

```bash
curl -X POST http://localhost:8092/api/positionbook/v1/events \
  -H "Content-Type: application/json" \
  -d '{
    "events": [
      { "id": 21, "type": "BUY",    "account": "ACC1", "security": "SEC1", "quantity": 100 },
      { "id": 21, "type": "CANCEL", "account": "ACC1", "security": "SEC1", "quantity": 0 },
      { "id": 22, "type": "BUY",    "account": "ACC1", "security": "SEC1", "quantity": 5 }
    ]
  }'
```

Response (`200 OK`):

```json
{
  "processed": 3,
  "message": "3 trade event(s) processed successfully"
}
```

### `GET /positions/{account}/{security}`

```bash
curl http://localhost:8092/api/positionbook/v1/positions/ACC1/SEC1
```

Response (`200 OK`):

```json
{
  "account": "ACC1",
  "security": "SEC1",
  "quantity": 5,
  "events": [
    { "id": 21, "type": "BUY",    "account": "ACC1", "security": "SEC1", "quantity": 100 },
    { "id": 21, "type": "CANCEL", "account": "ACC1", "security": "SEC1", "quantity": 0 },
    { "id": 22, "type": "BUY",    "account": "ACC1", "security": "SEC1", "quantity": 5 }
  ]
}
```

`quantity` is the net position. `events` is the drill-down, in the order the events were applied.

### Status Codes

| Status | When |
|---|---|
| `200` | Events processed, or position found |
| `400` | Invalid input (see [Batch Processing and Error Handling](#batch-processing-and-error-handling)) |
| `404` | No position for that account and security, or a `CANCEL` for an id that does not exist |
| `409` | Duplicate trade id, or a trade that was already cancelled |
| `500` | Unexpected error (generic message, no internal detail exposed) |

Error body (fields that do not apply are left out):

```json
{
  "timestamp": "2026-12-14T16:02:32",
  "status": 409,
  "message": "A trade event with id 1 already exists",
  "failedEventId": 1,
  "failedEventIndex": 1,
  "processed": 1
}
```

---

## Assumptions

The brief leaves some points open. Here are the choices I made:

1. **Event IDs are unique across all `BUY` and `SELL` events**, regardless of account or security. Re-sending an existing ID on a new `BUY` or `SELL` is rejected with `409 Conflict`, and a cancelled ID cannot be reused. A `CANCEL` reuses the ID of the trade it reverses.
2. **A `CANCEL` is matched by `id` only.** As the brief says, the quantity, account, and security on a cancel are meaningless, so their values are ignored (the request still has to include a non-blank account and security, because all events share one shape). The cancel recorded in the history uses the **original trade's** account and security with quantity `0`.
3. **A `CANCEL` reverses the original trade's effect** (a cancelled `BUY` removes the quantity; a cancelled `SELL` puts it back). The original `BUY`/`SELL` stays in the history, followed by the `CANCEL`, so the audit trail is complete.
4. **Cancel rules:** Cancelling an unknown id gives `404`, including a cancel that arrives before its trade (it is rejected, not held back for later). Cancelling the same trade twice gives `409`, so a trade can never be reversed twice.
5. **Quantity** must be a positive whole number for `BUY` and `SELL`, and is optional for `CANCEL`. Decimals such as `10.5` are rejected rather than rounded.
6. **Positions may go negative.** A `SELL` larger than the current holding is allowed (a short position). The brief does not forbid it, and a bank may well need it.
7. **Account and security are matched exactly.** They are case-sensitive and not trimmed, so `acc1` and `ACC1` are different positions. Blank values are rejected.
8. **Unknown vs. empty positions.** A position that has never had an event returns `404`. A position whose trades were all cancelled still exists and returns `200` with quantity `0` and its history.

---

## Batch Processing and Error Handling

`POST /events` takes a list so a whole event stream can be sent at once. Two kinds of failure are handled differently, on purpose:

**1. Input validation: the whole request is rejected (`400`), nothing is applied.**
These checks do not depend on the current state of the book, so it is cheap and safe to reject everything before touching it. Field checks use Bean Validation; the quantity rule depends on the event type, so the service checks it for the whole list before applying any event. Examples: missing or blank fields, non-positive id, unknown type, empty list, malformed JSON, and a missing, zero, negative, or decimal quantity on a `BUY`/`SELL`.

**2. State-dependent rules: processing stops at the failing event (`404`/`409`), earlier events stay applied.**
A duplicate id or an unknown/already cancelled trade can only be found by applying events in order against the current book. The response reports where it stopped:

- `failedEventId`: id of the event that failed
- `failedEventIndex`: its position in the request, starting at `0`
- `processed`: how many events were applied before it

This follows how an event log works: an accepted event has happened, and a later failure does not undo it. The client always knows where to resume. As a result, **a client should resume from `failedEventIndex` and not blindly resend the whole batch**, because the first event would now be a duplicate.

I chose not to make batches all-or-nothing. The brief does not ask for it, and it would add staging or rollback logic that is not needed here (see [Limitations and Next Steps](#limitations-and-next-steps)).

---

## Design Choices

- **Java `record`s for models and DTOs:** `Position`, `TradeEvent` and the DTOs are concise and immutable by default, which is what makes lock-free `GET` reads safe without defensive copying. The trade-off is that each write allocates a new `Position` and copies its event list (`O(n)`).
- **`ConcurrentHashMap` and concurrent sets over `HashMap` / `HashSet`:** They give safe memory visibility and concurrent reads while `POST /events` writes are in flight, at the cost of slightly higher memory overhead. Check-then-act sequences still span several collections (positions, trade index, cancelled ids), so writes stay serialised behind the service lock.

---

## Concurrency and Thread Safety

The service may be called by many request threads at once, so every update must be applied in a consistent order without losing updates.

- **Writes are serialised.** `PositionBookService.processEvents` is `synchronized`, so only one batch is applied at a time. This makes the multi-step operations safe: check-for-duplicate then save, find-position then update, check-cancelled then mark-cancelled. Two threads cannot both see "not present" and apply the same id, or both cancel the same trade.
- **Reads are lock-free.** `getPosition` does not take the lock. `Position` and `TradeEvent` are immutable records, and `Position.withChange` returns a new object with an unmodifiable event list (`List.copyOf`). A reader always sees a complete, consistent snapshot of a position and never a half-updated one. The `ConcurrentHashMap` guarantees that a published snapshot is visible to other threads.
- **Per-position consistency.** `quantity` always equals the net effect of the events in the list returned with it (cancelled trades reversed).

**Why one lock?** A batch can touch several positions, and a `CANCEL` finds its position through the original trade. A single lock keeps this easy to reason about and rules out deadlocks. I preferred correctness and simplicity over write throughput.

**Known limits**

- All writes are serialised, even for unrelated accounts, so write throughput is bounded by one thread. Reads are not affected.
- A reader can see the book part-way through a batch (after event 1 of 3, say). Each position is consistent, but a batch is not atomic to readers.

---

## Project Structure

```text
src/main/java/com/tradingplatform/positionbook/
├── controller/   PositionBookController          REST endpoints, request validation
├── service/      PositionBookService             business rules, write synchronisation
├── repository/   PositionRepository              storage contract (interface)
│                 InMemoryPositionRepository      ConcurrentHashMap implementation
├── model/        TradeEvent, Position, EventType immutable records and enum
├── dto/          TradeEventsRequest/Response,    API request/response payloads
│                 ErrorResponse
└── exception/    PositionBookException,          domain exceptions and HTTP error mapping
                  BatchProcessingException,
                  GlobalExceptionHandler
```

The repository sits behind an interface, so the in-memory store could be swapped out without changing the service logic.

---

## Testing & Coverage

```bash
./mvnw clean verify
# then open target/site/jacoco/index.html to inspect the coverage report
```

JaCoCo reports over 95% line and branch coverage across `com.tradingplatform.positionbook` (the application's `main` class is excluded). The build fails if line coverage drops below 80%.

| Test Class | What It Covers |
|---|---|
| `PositionTest` | `Position` record: empty position, `withChange`, immutability of the event list |
| `InMemoryPositionRepositoryTest` | Storage: save and find, positions kept separate per account and security, cancelled marker |
| `PositionBookServiceTest` | Business rules: `BUY`, `SELL`, negative position, cancel of `BUY` and `SELL`, duplicate id, unknown and repeated cancel, quantity validation, failure part-way through a batch |
| `PositionBookServiceConcurrencyTest` | 8 threads each post 500 events (one per request) to the same position at once; no update is lost and the history is complete |
| `PositionBookControllerTest` | HTTP layer: validation errors, status codes, error bodies, `404` for unknown URL, `405`, safe `500` |
| `PositionBookAcceptanceTest` | Full application, replaying the **four sample streams from the brief** through `POST` and `GET`, plus error flows across separate requests |

---

## Limitations and Next Steps

| Limitation today | What I would do for production |
|---|---|
| A batch that fails part-way leaves its earlier events applied | Apply the batch to a staged copy and swap it in only if every event succeeds, if clients need all-or-nothing |
| All writes go through one lock | Lock per account (lock striping), or a single-writer queue partitioned by account |
| The repository relies on the service lock for its multi-step operations | Use `putIfAbsent` and `compute` so the repository is safe on its own |
| Data is in memory only: lost on restart, and event history grows without limit | Back `PositionRepository` with a database or an event log, and add client-supplied idempotency keys so a batch can be retried safely |
| `GET` returns the full history, and each write copies the position's event list (`O(n)`) | Paginate the history; keep an append-only log instead of copying the list |
| Quantity sums (`long`) are not checked for overflow | Use `Math.addExact` |
| No authentication; Actuator endpoints are open | OAuth2/JWT, and restrict Actuator in production |

---

## AI Tools Used

I used **Claude** and **Copilot** as assistants during this exercise: to brainstorm edge cases and test my assumptions (such as cancel handling, batch failure behaviour and concurrency trade-offs), to speed up boilerplate and first drafts of code, tests and this documentation, and to review structure and coverage. The design decisions were mine, and I reviewed and tested the code before committing it.
