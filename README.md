# Outbox Webhook Dispatcher

Current milestone: **bootstrap + outbox schema + ingest API**.

## Prerequisites

- Java 21
- Docker + Docker Compose

## Start dependencies (Docker Compose)

```bash
docker compose up -d
```

Services started by `compose.yaml`:
- PostgreSQL (`localhost:5433`)
- RabbitMQ (`localhost:5672`, management UI `localhost:15672`)
- Kafka (`localhost:9092`)

PostgreSQL is intentionally exposed on **5433** (not 5432) to avoid conflicts with local Postgres installations.

## Run the app (local profile)

```bash
./gradlew bootRun --args='--spring.profiles.active=local'
```

Windows PowerShell:

```powershell
.\gradlew.bat bootRun --args="--spring.profiles.active=local"
```

Default app URL: `http://localhost:8080`

## Ingest API examples

### POST `/subscriptions`

Request body:

```json
{
  "eventType": "order.created",
  "callbackUrl": "https://example.com/webhooks/orders",
  "secret": "supersecret123"
}
```

`curl`:

```bash
curl -i -X POST http://localhost:8080/subscriptions \
  -H "Content-Type: application/json" \
  -d '{"eventType":"order.created","callbackUrl":"https://example.com/webhooks/orders","secret":"supersecret123"}'
```

Behavior:
- `201 Created`: new subscription inserted
- `200 OK`: subscription already exists for `(eventType, callbackUrl)`; existing record returned

### POST `/events`

Request body:

```json
{
  "eventId": "9f1fb000-ae8f-44b2-a275-6f631f2d8d31",
  "eventType": "order.created",
  "payload": {
    "orderId": "ORD-1001",
    "amount": 129.99
  }
}
```

`curl`:

```bash
curl -i -X POST http://localhost:8080/events \
  -H "Content-Type: application/json" \
  -d '{"eventId":"9f1fb000-ae8f-44b2-a275-6f631f2d8d31","eventType":"order.created","payload":{"orderId":"ORD-1001","amount":129.99}}'
```

Behavior:
- `201 Created`: new outbox event inserted
- `200 OK`: event with same `eventId` already exists; existing outbox record returned

## Postman quick setup

- Method: `POST`
- URL: `http://localhost:8080/subscriptions` or `http://localhost:8080/events`
- Header: `Content-Type: application/json`
- Body: raw JSON (examples above)
