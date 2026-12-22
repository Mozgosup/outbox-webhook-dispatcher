# Project

Outbox Webhook Dispatcher — a Spring Boot service
for reliable, asynchronous webhook delivery.

The project demonstrates event-driven architecture,
transactional outbox, idempotency, and fault tolerance.

## Tech stack

- Java 21
- Spring Boot
- Gradle
- PostgreSQL
- Spring Data JPA
- Flyway
- Kafka
- RabbitMQ
- Docker Compose
- JUnit 5 and Testcontainers

## Engineering principles

- Follow existing package structure and conventions.
- Prefer simple, explicit, maintainable implementations.
- Avoid premature abstractions and overengineering.
- Do not introduce dependencies without justification.
- Use Flyway for database schema changes.
- Pay attention to transaction boundaries, concurrency,
  idempotency, and failure scenarios.
- Do not expose secrets in API responses or logs.

## Workflow

- Keep changes focused on the requested task.
- Inspect relevant files before making changes.
- Do not refactor unrelated code.
- Ask before making significant architectural changes.
- Add or update tests for changed behavior.
- Run relevant tests after implementation.
- Do not commit or push without explicit permission.
- Do not modify AGENTS.md without permission.

## Communication

- Keep responses concise.
- Do not reproduce entire files in the response.
- Summarize changes, test results, and remaining issues.
- Explain non-obvious technical decisions.
- Report uncertainties instead of making assumptions.

## Learning goals

This is both a portfolio and a learning project.

Help the developer understand important engineering
decisions rather than hiding complexity behind
generated implementations.