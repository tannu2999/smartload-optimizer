# SmartLoad Optimization API

A stateless REST service that selects the revenue-maximizing subset of freight orders for a single
truck, subject to weight, volume, route, hazmat, and delivery-window constraints.

## How to run

```bash
git clone <your-repo>
cd <folder>
docker compose up --build
# Service will be available at http://localhost:8080
```

## Health check

```bash
curl http://localhost:8080/actuator/health
```

## Example request

```bash
curl -X POST http://localhost:8080/api/v1/load-optimizer/optimize \
  -H "Content-Type: application/json" \
  -d @sample-request.json
```

Expected response:

```json
{
  "truck_id": "truck-123",
  "selected_order_ids": ["ord-001", "ord-002"],
  "total_payout_cents": 430000,
  "total_weight_lbs": 30000,
  "total_volume_cuft": 2100,
  "utilization_weight_percent": 68.18,
  "utilization_volume_percent": 70.0
}
```

## API

`POST /api/v1/load-optimizer/optimize`

### Request

| Field                    | Type    | Notes                             |
|--------------------------|---------|-----------------------------------|
| `truck.id`               | string  | non-blank                         |
| `truck.max_weight_lbs`   | int     | ≥ 1                               |
| `truck.max_volume_cuft`  | int     | ≥ 1                               |
| `orders[].id`            | string  | non-blank                         |
| `orders[].payout_cents`  | long    | ≥ 0, integer cents (never float)  |
| `orders[].weight_lbs`    | int     | ≥ 1                               |
| `orders[].volume_cuft`   | int     | ≥ 1                               |
| `orders[].origin`        | string  | non-blank                         |
| `orders[].destination`   | string  | non-blank                         |
| `orders[].pickup_date`   | ISO date (`YYYY-MM-DD`) | ≤ `delivery_date` |
| `orders[].delivery_date` | ISO date (`YYYY-MM-DD`) |                   |
| `orders[].is_hazmat`     | boolean |                                   |

Maximum of 22 orders per request.

### HTTP status codes

| Code | Meaning                                                   |
|------|-----------------------------------------------------------|
| 200  | Success                                                   |
| 400  | Malformed JSON / validation failure / invalid field value |
| 413  | Payload too large (> 1 MB)                                |
| 500  | Internal error                                            |

## Constraints enforced

1. **Capacity** — sum of selected weights ≤ truck capacity; same for volume.
2. **Route** — all selected orders must share the same `(origin, destination)` headhaul lane
   (exact string match, leading/trailing whitespace trimmed).
3. **Hazmat isolation** — hazmat and non-hazmat orders cannot share a truck.
4. **Time window** — selected orders must admit a common window:
   `max(pickup_date) ≤ min(delivery_date)`.

## Algorithm

Orders are partitioned by lane key `(origin, destination, is_hazmat)` — only orders sharing a
lane can be combined on one trip. Each lane is then solved independently via recursive
backtracking with three layers of pruning:

1. **Capacity pruning** — reject any branch whose cumulative weight or volume exceeds the truck.
2. **Time-window pruning** — reject any branch where `max(pickup) > min(delivery)`.
3. **Optimistic upper-bound pruning** — skip the subtree when
   `current_payout + remaining_payout_sum ≤ best_so_far`. Orders are pre-sorted by descending
   payout so strong candidates are explored first, making this prune fire early.

Worst case `n = 22` orders in a single lane → 2²² = 4M leaves without pruning, completing in
well under the 800 ms budget in practice. Money is handled strictly in `long` cents; only the
final percentage display uses `BigDecimal` rounded to 2 decimals.

### Alternative approaches considered

- **2D knapsack DP** — would require a `[weight][volume]` table of ~132 M cells, and still
  doesn't naturally encode the time-window constraint (which isn't subset-decomposable).
- **Bitmask DP with incremental sums** — viable (O(2ⁿ) with O(1) per-subset updates), but for
  n ≤ 22 the backtracking approach with optimistic pruning is simpler, uses negligible memory,
  and empirically runs faster thanks to the heuristic branch ordering.

### Caching / memoization

The service is stateless by design. Spring's cache abstraction (Caffeine) is included and
could be wired onto the optimizer with a request-content hash key for idempotent repeat calls
(e.g., dispatcher retries), but is intentionally not enabled by default to keep memory bounded
and behavior deterministic. For production, add `@Cacheable` on `optimize(...)` and bound the
cache by size + TTL.

## Tech stack

- Java 21
- Spring Boot 3.3
- Maven (multi-stage Docker build)
- JUnit 5 + Spring MockMvc
- Listens on port `8080`

## Project layout

```
src/main/java/com/smartload/
├── OptimizerApplication.java     # Spring Boot entrypoint
├── api/
│   ├── LoadOptimizerController.java
│   ├── GlobalExceptionHandler.java
│   └── dto/                      # request / response records with validation
├── domain/                       # Truck, Order (immutable records)
└── service/
    ├── LoadOptimizerService.java # core optimizer
    └── OptimizationResult.java
```

## Run tests

```bash
./mvnw test          # from host, if you have Maven + Java 21
# or inside the build stage:
docker build --target build -t smartload-build .
docker run --rm smartload-build mvn test
```
