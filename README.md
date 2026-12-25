# PC Parts Store

An online store of computer components that takes its payments through the [payment orchestrator](https://github.com/GabiAntico/payment-orchestrator), as one of its merchants.

The orchestrator shows the provider's side of online payments; this store shows the merchant's side (D-001, D-011):

- the API key stays a server-side secret;
- a retried purchase is never charged twice;
- a webhook is trusted only after its signature is checked, and applied once;
- each order stays in step with its payment, from checkout to shipping, cancellation and refunds.

The store, its catalog and its back office are in English and Spanish (D-029).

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

**Mercado Pago, in test mode (optional, D-031):** put the *test* credentials of a Mercado Pago application in `.env`, as `MERCADOPAGO_PUBLIC_KEY` and `MERCADOPAGO_ACCESS_TOKEN`, and the checkout also takes its [test cards](https://www.mercadopago.com.ar/developers/es/docs/checkout-api-orders/resources/test-cards), in its own form. No money moves. It needs the orchestrator from v1.4.0 on.

`scripts/e2e.sh` runs the end-to-end tests: a browser buys, ships, cancels and refunds against both applications, in an environment of its own that is deleted at the end (D-026).

## Stack

- **Backend:** Java 25, Spring Boot 4.2, Spring Data JPA, Flyway and PostgreSQL; tests with JUnit and Testcontainers.
- **Frontend:** Angular 22 with Tailwind CSS 4; tests with Vitest.
- **End to end:** Playwright, against the store and the orchestrator in Docker Compose.
- **Payments:** the payment orchestrator's REST API and its signed webhooks.
- **Workflow:** Git flow, Conventional Commits, CI on every PR, AI code review and releases with release-please.

The reasons for each choice are in [`docs/DECISIONS.md`](docs/DECISIONS.md), and the store's rules in [`docs/PRODUCT.md`](docs/PRODUCT.md).

## Deploy (Render + Neon)

The public demo runs on Render's free plan, as two Docker web services described in [`render.yaml`](render.yaml), with the database on Neon's free plan (D-027). It is a merchant of the orchestrator's own public demo. Render deploys `main`, so each release goes live.

1. **The merchant:** sign up in the [orchestrator's panel](https://payment-orchestrator-panel.onrender.com) as the store, and keep the API key it shows, once.
2. **Neon:** create a project in AWS US East (N. Virginia), next to Render's Virginia region. In *Connect*, turn connection pooling off, and note the host, the database, the user and the password.
3. **Render:** *New* → *Blueprint*, connect this repository, branch `main`. Render asks for:
   - `SPRING_DATASOURCE_URL`: `jdbc:postgresql://<host>/<database>?sslmode=require`, without the user or the password;
   - `SPRING_DATASOURCE_USERNAME` and `SPRING_DATASOURCE_PASSWORD`: Neon's;
   - `ORCHESTRATOR_API_KEY`: the one of step 1;
   - `API_UPSTREAM`: `https://example.invalid` for now. The API's address does not exist yet, and guessing it is unsafe: when a name is taken Render adds a suffix, and the plain name may be someone else's service.
4. **The API's address:** when both are deployed, copy it from the page of `pc-parts-store-api` in Render and check it is yours: `/actuator/health/readiness` answers `UP`. Set it, without a trailing slash, as `API_UPSTREAM` in the *Environment* of `pc-parts-store`.
5. **The webhooks:** in the orchestrator's panel, *Webhooks*, set the endpoint to `<the API's address>/api/v1/webhooks/payments`. Add the secret it shows, once, as `ORCHESTRATOR_WEBHOOK_SECRET` in the *Environment* of `pc-parts-store-api`.
6. **The back office** is at `/admin`, with the user `admin` and the `ADMIN_PASSWORD` that Render made up: it is in the *Environment* of `pc-parts-store-api`.

On the free plan a service sleeps after 15 minutes without traffic, and the first request after that takes a minute or two. The orchestrator tries its webhooks again, and the store asks again about the payments that wait, so orders catch up when both are awake. A restart signs the admin out (D-022).

## License

[MIT](LICENSE)
