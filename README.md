# acme-logistic

Logistics for **Acme**, a demo tenant of
[identity-provider](https://github.com/ffetih/identity-provider): the orders that dealers place
in [acme-ecommerce](https://github.com/ffetih/acme-ecommerce) become shipments to those dealers.

Built as **microservices**: one Maven module per service, each its own Spring Boot app with its
own database and image, talking to the others only through Kafka.

```
acme-ecommerce ──ecommerce.orders──► shipment-service ──► (planned) planning, tracking
  (modulith)        (Kafka, JSON)      own Postgres            │
                                                               └──► acme-reporting

Kafka itself is shared by every Acme app and lives in [acme-platform](https://github.com/ffetih/acme-platform).
```

## Services

| Service | Reads | Owns | API |
|---|---|---|---|
| `shipment-service` (:8086) | `ecommerce.orders` | one shipment per order, its delivery date; dead letters in `shipment-service.dlt` | `GET /v1/shipments`, `GET /v1/shipments/{id}`: the caller's own shipments |

The dealer always comes from the access token (`preferred_username` plus the tenant role
`logistic.<customer>`), as in acme-ecommerce.

## How shipment-service reads orders

- **Its own type.** The JSON is bound to `OrderPlacedMessage`, which has only what a shipment
  needs. acme-ecommerce's `__TypeId__` header (its Java class name) is ignored.
- **At least once, so idempotent.** An order that already has a shipment is skipped, and
  `order_id` is unique in the database.
- **Poison messages don't block.** A message that can't be parsed goes straight to
  `shipment-service.dlt`; other failures are retried twice and then go there too.

## Run

```bash
(cd ../acme-platform && docker compose up -d)   # the shared Kafka
docker compose up -d                            # shipment-service's Postgres on :5435
./mvnw verify                                   # Spotless, unit tests, Testcontainers ITs (Docker needed)
./mvnw -pl shipment-service spring-boot:run     # :8086
# or as a container, from the jar verify just tested:
docker compose --profile app up -d --build
```

## Guides

1. [Sprint 1 – Orders become shipments: a Kafka consumer done properly](docs/sprint-1.adoc)
