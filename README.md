# PC Parts Store

An online store of computer components that takes its payments through the [payment orchestrator](https://github.com/GabiAntico/payment-orchestrator), as one of its merchants.

The orchestrator shows the provider's side of online payments; this store shows the merchant's side (D-001, D-011):

- the API key stays a server-side secret;
- a retried purchase is never charged twice;
- a webhook is trusted only after its signature is checked, and applied once;
- each order stays in step with its payment, from checkout to shipping, cancellation and refunds.

**Status:** being built. The plan and its progress are in the [plan issue](https://github.com/GabiAntico/pc-parts-store/issues/1).

## Stack

- **Backend:** Java 25, Spring Boot 4.2, Spring Data JPA, Flyway and PostgreSQL; tests with JUnit and Testcontainers.
- **Frontend:** Angular 22 with Tailwind CSS 4; tests with Vitest.
- **Payments:** the payment orchestrator's REST API and its signed webhooks.
- **Workflow:** Git flow, Conventional Commits, CI on every PR, AI code review and releases with release-please.

The reasons for each choice are in [`docs/DECISIONS.md`](docs/DECISIONS.md), and the store's rules in [`docs/PRODUCT.md`](docs/PRODUCT.md).

## License

[MIT](LICENSE)
