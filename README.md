# PC Parts Store

An online store of computer components that takes its payments through the [payment orchestrator](https://github.com/GabiAntico/payment-orchestrator), as one of its merchants.

The orchestrator shows the provider's side of online payments; this store shows the merchant's side (D-001, D-011):

- the API key stays a server-side secret;
- a retried purchase is never charged twice;
- a webhook is trusted only after its signature is checked, and applied once;
- each order stays in step with its payment, from checkout to shipping, cancellation and refunds.

**Status:** being built. The plan and its progress are in the [plan issue](https://github.com/GabiAntico/pc-parts-store/issues/1).

## Run it locally

You need Docker and Git. Everything runs in containers: the store, and the payment orchestrator it pays through, built from its source at a release tag (D-016).

```bash
cp .env.example .env            # then set POSTGRES_PASSWORD
scripts/fetch-orchestrator.sh   # the orchestrator's source, at a release tag
docker compose up --build
scripts/setup-local-payments.sh # once, in another terminal: the store signs up as a merchant and gets its webhooks
```

The last step writes the store's API key and a password for the orchestrator's panel into `.env`, and prints none of them. Until it runs, the store works but its checkout answers `503`.

| What                 | Where                                   |
| -------------------- | --------------------------------------- |
| The store            | http://localhost:8070                   |
| The store's API docs | http://localhost:8090/swagger-ui.html   |
| The orchestrator API | http://localhost:8080/scalar            |
| Its merchant panel   | http://localhost:8081                   |

`scripts/e2e.sh` runs the end-to-end tests: a browser buys, ships, cancels and refunds against both applications, in an environment of its own that is deleted at the end (D-026).

## Stack

- **Backend:** Java 25, Spring Boot 4.2, Spring Data JPA, Flyway and PostgreSQL; tests with JUnit and Testcontainers.
- **Frontend:** Angular 22 with Tailwind CSS 4; tests with Vitest.
- **End to end:** Playwright, against the store and the orchestrator in Docker Compose.
- **Payments:** the payment orchestrator's REST API and its signed webhooks.
- **Workflow:** Git flow, Conventional Commits, CI on every PR, AI code review and releases with release-please.

The reasons for each choice are in [`docs/DECISIONS.md`](docs/DECISIONS.md), and the store's rules in [`docs/PRODUCT.md`](docs/PRODUCT.md).

## License

[MIT](LICENSE)
