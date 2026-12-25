# Decisions

Architecture, technology and process decisions, with the reasoning behind them. Referenced across the repository as `D-XXX`. New decisions are appended; superseded ones stay, marked as such.

## D-001 — Product: a computer components store that pays through the payment orchestrator

- **Status:** Accepted · 2026-12-24
- **Decision:** the project is a small online **store of computer components** (processors, graphics cards, memory, storage…) that takes its payments through [GabiAntico/payment-orchestrator](https://github.com/GabiAntico/payment-orchestrator), as one of its merchants. The rules are in [`PRODUCT.md`](PRODUCT.md).
- **Reason:** the orchestrator shows the provider's side of payments; this store shows the merchant's side, which is what a payments company must make easy for its merchants:
  - keeping the API key a server-side secret;
  - never charging twice when a purchase is retried;
  - trusting a webhook only after checking its signature, and applying each one once;
  - keeping an order in step with its payment.
- **Rejected alternatives:**
  - **A store inside the orchestrator's repository:** it would hide the boundary between the two systems, which is the point.
  - **A generic store (clothes, books):** computer components have specifications, stock and prices high enough to make partial refunds and failed payments believable.

## D-002 — Technology stack

- **Status:** Accepted · 2026-12-24

| Area              | Choice                                                                                              | Why                                                                                                                     |
| ----------------- | --------------------------------------------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------------------- |
| Backend runtime   | Java 25 (LTS), Spring Boot 4.2, Maven with the Maven wrapper                                         | Current LTS and Spring Boot release. Maven: the most common build tool in Java teams; the wrapper pins its version.     |
| API               | Spring Web MVC controllers under `/api/v1`, Bean Validation, errors as `ProblemDetail` (RFC 9457)    | The most common style in enterprise Spring codebases.                                                                   |
| Architecture      | Package by feature (`catalog`, `cart`, `orders`, `payments`…), each with `domain`, `application`, `infrastructure` and `web` | Business rules testable without Spring or a database; ArchUnit tests keep `domain` free of framework code.              |
| Data access       | Spring Data JPA (Hibernate) with Flyway migrations; optimistic locking with `@Version`               | Versioned, reviewable schema changes; `@Version` keeps stock and orders safe from concurrent updates.                   |
| Database          | PostgreSQL 18 everywhere: Docker for development, Testcontainers for tests, Neon for the public demo | One engine, one set of migrations: the orchestrator needed one per provider because its hosting had no SQL Server.      |
| Orchestrator      | Spring `RestClient` with typed requests and answers; API key and webhook secret from the environment | Synchronous and simple; the key never reaches the browser (D-011).                                                      |
| Frontend          | Angular 22: standalone components, signals, the built-in control flow, strict TypeScript             | The owner's frontend framework; current release.                                                                        |
| Styles            | Tailwind CSS 4, through PostCSS                                                                      | Utility classes keep the design consistent without a component library; light and dark themes from the same tokens.     |
| Backend quality   | Spotless (palantir-java-format); JUnit, AssertJ and Mockito; Testcontainers (PostgreSQL); ArchUnit   | Formatting is checked, not discussed. A real database in tests instead of H2.                                           |
| Frontend quality  | angular-eslint, Prettier (with the Tailwind class-sorting plugin); unit tests with Vitest            | Vitest is the Angular CLI's default test runner.                                                                        |
| API docs          | springdoc-openapi (OpenAPI 3 and Swagger UI)                                                         | Generated from the controllers, so it cannot drift.                                                                     |
| Local environment | Docker Compose: PostgreSQL, the backend, the frontend and the payment orchestrator built from its repository | The whole integration, webhooks included, runs on one machine.                                                          |
| Deploy            | Render: the backend as a Docker web service, the frontend as a static site; Neon for PostgreSQL      | Free tiers; a static site never sleeps, only the backend does.                                                          |

## D-003 — Branching: Git flow with release-please

- **Status:** Accepted · 2026-12-24
- **Decision:** the same workflow as the payment orchestrator.
  - **Long-lived branches:** `main` (released code) and `develop` (integration, the default branch).
  - **Work branches** from `develop`, **squash-merged** back through a PR: `feature/**`, `fix/**`, `refactor/**`, `docs/**`.
  - **Release:** PR `develop` → `main` with a **merge commit**; release-please then opens its release PR (D-006); after the release, a back-merge PR `main` → `develop` (merge commit) is opened automatically.
  - **Hotfix:** `hotfix/**` from `main`, PR into `main` (merge commit), then the same back-merge.
  - No direct commits to `main` or `develop`: rulesets require a PR, passing checks and resolved conversations.
- **Reason:** shows a team workflow on a solo project. release-please's release PR replaces Git flow's `release/**` branches, which would mean two PRs per release.
- **Bootstrap exception:** the very first commit was pushed directly to `main` and `develop`, before the rulesets existed.

## D-004 — Conventional Commits

- **Status:** Accepted · 2026-12-24
- **Decision:** commit messages and PR titles follow [Conventional Commits](https://www.conventionalcommits.org/). Because work PRs are squash-merged, the **PR title** becomes the commit on `develop`, so CI lints the PR title.
- **Types:** `feat`, `fix`, `refactor`, `docs`, `test`, `style`, `perf`, `build`, `ci`, `chore`, `revert`.

## D-005 — Continuous integration

- **Status:** Accepted · 2026-12-24
- **Decision:** GitHub Actions runs on every PR into `develop` and `main`. Two checks, both required by the rulesets:
  - **PR title follows Conventional Commits.**
  - **Build, format and test**, one job for both applications:
    - backend: Spotless check, build and all tests (`./mvnw spotless:check verify`; integration tests use Testcontainers, and GitHub's Ubuntu runners have Docker);
    - frontend: `npm ci`, Prettier check, ESLint, Vitest and the production build;
    - both Docker images must keep building.
- **One job, not one per application:** the check names stay the same as in the payment orchestrator, and a PR that touches only one side still proves the other one builds.
- **No local git hooks for now:** CI is the gate.

## D-006 — Releases with release-please

- **Status:** Accepted · 2026-12-24
- **Decision:** on every push to `main`, release-please opens or updates a `chore(main): release X.Y.Z` PR with the SemVer bump and `CHANGELOG.md` computed from Conventional Commits. Merging it creates the `vX.Y.Z` tag and the GitHub Release.
- **Configuration:** release type `simple` (`version.txt`). The backend's `pom.xml` and the frontend's `package.json` join as extra files when they exist, so both applications carry the release version. `bump-minor-pre-major`: while below 1.0.0, a breaking change bumps the minor version. The first release is 0.1.0 (`initial-version`), and release-please works on `main` (`target-branch`), not on the default branch, `develop`.
- **Rule:** never bump versions, edit `CHANGELOG.md` or create tags by hand.
- **Token:** PRs opened with the default `GITHUB_TOKEN` do not trigger other workflows, so CI would not run on the release and back-merge PRs. A fine-grained PAT stored as `RELEASE_TOKEN` solves it; the workflow falls back to `GITHUB_TOKEN` without it.

## D-007 — AI review of pull requests

- **Status:** Accepted · 2026-12-24
- **Decision:** every PR is reviewed by Claude (`anthropics/claude-code-action`), posting as the owner's GitHub App **`gabrielantico-reviewer`**, the same setup as the payment orchestrator.
- **How it works** (`.github/workflows/ai-review.yml`): runs when a PR is opened, reopened or marked ready for review; the `ai-review` label requests a new review. It skips drafts, forks, release-please PRs and back-merges. It can only read the repository and comment.
- **Rules:** the review is advisory, not a required check (an expired token never blocks merging). Its comments are conversations that must be resolved, and each one gets a reply before it is resolved: `Fixed in <sha>`, or why the code stays as is.
- **Configuration:** variable `REVIEW_APP_CLIENT_ID`; secrets `REVIEW_APP_PRIVATE_KEY` and `CLAUDE_CODE_OAUTH_TOKEN`. The App must be installed on this repository.

## D-008 — English everywhere

- **Status:** Accepted · 2026-12-24
- **Decision:** code, comments, commits, branches, PRs, issues and documentation are written in English. What a person reads in the store is in English and in Spanish since D-029; until then it was in English only, like the orchestrator's panel.

## D-009 — Public repository, no secrets

- **Status:** Accepted · 2026-12-24
- **Decision:** the repository is public on the owner's personal account (`GabiAntico`), because the code is part of the portfolio. Commits use the GitHub noreply email.
- **Consequences:** never commit secrets. Local secrets live in `.env` (never committed; `.env.example` lists the names); deployed ones in environment variables; CI ones in GitHub Secrets.

## D-010 — Small PRs in verified increments, with a handoff on GitHub

- **Status:** Accepted · 2026-12-24
- **Decision:** work is split into small PRs with one purpose each, following [`.agents/skills/incremental-handoff/SKILL.md`](../.agents/skills/incremental-handoff/SKILL.md). The plan lives in a GitHub issue labelled `plan`; the state of each PR in a `<!-- handoff -->` comment on it.
- **Reason:** small PRs are easy to review and explain, and any agent or person can resume the work after an interruption.

## D-011 — The store integrates the orchestrator as a real merchant would

- **Status:** Accepted · 2026-12-24
- **Decision:**
  - **The API key and the webhook secret live only in the backend's environment.** The browser talks to the store's backend, never to the orchestrator.
  - **Every payment request carries an `Idempotency-Key` derived from the order**, so a retried purchase (a timeout, a double click, a reload) is the same payment, never a second charge.
  - **The orchestrator is the source of truth for a payment.** The store keeps the order's state, and moves it only forward. When it is unsure (an event out of order, an `Unknown` payment), it asks the orchestrator.
  - **Webhooks are trusted only after their Standard Webhooks signature and timestamp are checked.** Each event's `webhook-id` is stored in an inbox table, so a delivery that arrives twice is applied once. This is the receiving side of the orchestrator's outbox.
  - **No card data, ever.** Checkout offers the orchestrator's test cards (the `tok_*` tokens) by name, and says so.
  - **Each order is sent as the payment's `reference`**, so a person can find "order 1234" in the orchestrator's panel. The orchestrator adds that field first, in its own repository.
- **Reason:** these are the rules a payments company asks its merchants to follow, and the ones that go wrong in real integrations.

## D-012 — The checks run in containers where the host cannot run them

- **Status:** Accepted · 2026-12-24
- **Decision:** `scripts/check-in-docker.sh` runs the same checks as CI inside the official images (`eclipse-temurin` for the backend), on a copy of the working tree. It gets the host's Docker socket, so Testcontainers can start PostgreSQL, and keeps the Maven repository in a volume between runs.
- **Reason:** the owner's Windows machine enforces Smart App Control, which can block tools and binaries that are not signed. The same happened in the payment orchestrator. Containers also reproduce CI exactly.

## D-013 — Backend conventions

- **Status:** Accepted · 2026-12-24
- **Decision:**
  - **Feature packages with layers inside:** `io.github.gabiantico.pcpartsstore.<feature>.{domain, application, infrastructure, web}`, plus `shared` for what every feature uses. ArchUnit tests enforce the boundaries:
    - `domain` depends only on Java and itself;
    - `application` never depends on `infrastructure` or `web`;
    - controllers live in `web`;
    - features never depend on each other in a cycle.
  - **Errors are RFC 9457 problem details** (`application/problem+json`), Spring's own (`spring.mvc.problemdetails.enabled`), so every error has the same shape. Business errors add a stable `code`, as in the orchestrator.
  - **No open session in view:** each use case loads what it needs inside its transaction, so no query runs while the response is written.
  - **Flyway owns the schema;** Hibernate only validates it (`ddl-auto: validate`).
  - **Health:** `/actuator/health/liveness` and `/actuator/health/readiness`, which includes the database. Only `health` and `info` are exposed.
  - **The API describes itself** at `/v3/api-docs` and `/swagger-ui.html` (springdoc).
  - **Virtual threads** serve the requests: the store waits mostly on the database and the orchestrator.
  - **Settings with secrets or connection details come from the environment** (`SPRING_DATASOURCE_URL`…), never from `application.yml` (D-009).
- **Rejected alternatives:**
  - **Package by layer** (`controllers`, `services`, `repositories` at the top): a change to one feature touches every package, and nothing keeps features apart.
  - **Spring Modulith:** it does the same job as the ArchUnit rules, but adds a framework to learn before the first feature exists.

## D-014 — No AI attribution in the history

- **Status:** Accepted · 2026-12-24
- **Decision:** commits, PRs, issues, comments and docs never carry a `Co-Authored-By` trailer for an AI tool, or a "Generated with" line naming one (golden rule 11). The owner is the only author of the repository. Lines that tools such as release-please or Spring Initializr write about their own output are not AI attribution, and may stay.
- **Reason:** the owner answers for every change, and the history shows one author. This rule does not hide the AI review: the reviewer posts in the open, as the owner's own GitHub App, and its workflow is in the repository (D-007).

## D-015 — Frontend conventions

- **Status:** Accepted · 2026-12-24
- **Decision:**
  - **Folders by feature:** `src/app/features/<feature>/` holds the pages and parts of one flow (home, catalog, cart…). `layout/` holds the header and the footer, and `shared/` what every feature uses. Every page is lazy-loaded from `app.routes.ts`.
  - **Components:** standalone, `OnPush`, signals for state and the built-in control flow (`@if`, `@for`, `@switch`). Templates are styled with Tailwind classes only, so no component has a stylesheet.
  - **Themes:** dark mode follows the operating system through CSS alone (`prefers-color-scheme`), so it works before JavaScript runs. A visitor who picks a theme gets the `light` or `dark` class on `<html>`, which overrides the system, and the choice is kept in `localStorage`. The `dark:` variant in `styles.css` covers both cases.
  - **One origin:** the browser calls the API at `/api` on the frontend's own origin. The dev server forwards it to the backend (`proxy.conf.json`), and so does the container's nginx (`API_UPSTREAM`); the deploy does the same with a rewrite. The API needs no CORS, and no API address is built into the bundle.
  - **A strict Content Security Policy:** `script-src 'self'`, with no inline scripts. That is why the build does not inline critical CSS: Angular would add an inline script to load the rest of the stylesheet. Inline styles stay allowed, because Angular adds `<style>` elements for components.
  - **The container** serves the build with the unprivileged nginx image (it runs as a non-root user). The security headers sit in one file that every `location` includes. File names with a content hash are cached for a year, and `index.html` is never cached.
  - **Page titles:** each route's `title`, followed by the store's name (`StoreTitleStrategy`).
- **Rejected alternatives:**
  - **A component library** (Angular Material, PrimeNG): Tailwind is the chosen framework (D-002), and the store needs few components.
  - **The API's address in an environment file:** it would be fixed at build time, and the API would then need CORS.
  - **A hash for Angular's inline script in the CSP:** it changes with every build, and a stale one would leave the page without styles.

## D-016 — The local environment: the store and the orchestrator in Docker Compose

- **Status:** Accepted · 2026-12-24
- **Decision:**
  - **`compose.yaml` runs the whole integration on one machine:**
    - PostgreSQL 18;
    - the store's backend and frontend, built from this repository;
    - the payment orchestrator's API and merchant panel.

    The browser reaches the store at `http://localhost:8070`, and the store's API through it at `/api` (D-015). The backend is also published on 8090 for its Swagger UI.
  - **One PostgreSQL server, one database per application:** `store` (`POSTGRES_DB`) and `orchestrator` (an init script). Each application owns its schema, as in a deployment, and the machine runs one database server instead of two. The orchestrator runs on its PostgreSQL provider, the one its demo deploys.
  - **The orchestrator is built from its source at a release tag.** `scripts/fetch-orchestrator.sh` clones `ORCHESTRATOR_REF` (default: the release the store needs, now `v1.3.0`) into `.orchestrator/`, which Git ignores, and Compose builds the images from there. The store is therefore always tested against a version that exists. `ORCHESTRATOR_SOURCE` can point to another checkout instead: that is how a change to both repositories (plan PR 6) is tried before the orchestrator releases it.
  - **The orchestrator runs as `Development`,** which lets its webhooks go to plain http and to hosts inside the Compose network, such as `http://backend:8080`. Its own D-029 keeps that out of any deployment.
  - **Ports are published on 127.0.0.1 only,** because the orchestrator runs as `Development`: nothing is reachable from the network. PostgreSQL is not published at all; only the containers use it, and `docker compose exec postgres psql` reaches it.
  - **Secrets stay in `.env`,** which Git ignores. `.env.example` lists the settings: only `POSTGRES_PASSWORD` is required.
  - **The backend's health check** asks readiness over bash's `/dev/tcp`, because the JRE image has no curl or wget.
  - **CI checks that `compose.yaml` stays valid** (`docker compose config`).
- **Rejected alternatives:**
  - **A Git URL as the build context** (`https://github.com/…git#v1.2.0`): BuildKit supports it, but Docker Compose 5 on Windows reads it as a local path and fails. The owner works on Windows.
  - **SQL Server for the orchestrator,** as in its own `compose.yaml`: a second database server, heavier, and not the engine its demo runs on.
  - **Images of the orchestrator published to a registry:** the orchestrator does not publish any yet, and building from a tag gives the same guarantee.

## D-017 — The catalog API

- **Status:** Accepted · 2026-12-24
- **Decision:**
  - **Endpoints:**
    - `GET /api/v1/categories`;
    - `GET /api/v1/products?category=&sort=&page=&size=`, where `sort` is `brand` (the default), `price-asc` or `price-desc`, `page` counts from 0 and `size` goes from 1 to 48 (12 by default);
    - `GET /api/v1/products/{slug}`.

    Products are addressed by their **slug**, which is readable and stable.
  - **Money is minor units plus the currency** (`{"amount": 89999900, "currency": "ARS"}`), as the orchestrator writes it. The frontend formats it with `Intl` as the store's language writes it (D-029), and the currency says how many minor units make one unit.
  - **Errors:**
    - an unknown category or product is a `404` problem detail with a stable `code` (`catalog.category_not_found`, `catalog.product_not_found`), mapped from the `NotFoundException`s of `shared`;
    - a bad `page`, `size` or `sort` is Spring's own `400` problem detail.
  - **Lists never repeat or skip a product between pages:** every order ends with the unique slug. Brands and names sort ignoring case, with the `"C"` collation fixed on their columns, so Testcontainers, Docker Compose and Neon sort them the same way.
  - **No N+1 queries:** a page loads its categories in the same query (an entity graph) and its specifications in one batch (`hibernate.default_batch_fetch_size`). A test counts the statements: at most 3 per page.
  - **The catalog is seeded by a Flyway migration** (V2): 8 categories and 32 real components, with prices and stock made up for the demo. Every environment starts from the same catalog, and changes to it are versioned like the schema.
  - **The frontend keeps the list's state in the address** (`?category=&sort=&page=`, with `page` counting from 1). A link, a reload or the back button shows the same list. The data comes through Angular's `httpResource`, which exposes the loading, error and value states as signals.
- **Rejected alternatives:**
  - **Numeric IDs in addresses:** they leak the catalog's size and mean nothing to a person.
  - **A data loader in Java:** it would run on every start and need its own guard against loading twice. A migration runs once, and Flyway records it.
  - **Offset-free (keyset) paging:** the catalog is small, and numbered pages are what a store shows.

## D-018 — The cart lives in the browser; the backend prices it

- **Status:** Accepted · 2026-12-24
- **Decision:**
  - **The cart is kept in the browser's `localStorage`**, as product slugs and quantities only, and never as prices. There are no accounts (docs/PRODUCT.md), so a server-side cart would need an anonymous session and a table that nobody comes back to. The browser's copy survives reloads and stays in step across tabs through the `storage` event. Anything in storage that is not a valid cart line is dropped when read.
  - **`POST /api/v1/cart/quote` prices a cart** with the catalog's current prices and stock. It is read-only and keeps nothing. Each line comes back with its status:
    - `available`;
    - `not_enough_stock`, with the stock, so the page can say how many are left;
    - `out_of_stock`;
    - `not_found`, for a slug that is no longer sold.

    The total adds up only the available lines, and `ready` is true when every line is available. The browser never computes a price, and the checkout (PR 7) prices the order again in the same way when it creates it. A quote only informs, it never reserves stock.
  - **Limits**, on both sides: 1 to 10 units of a product and 50 lines at most. Two lines for the same product are a `400` with `cart.duplicate_product`, a store rule mapped from `InvalidRequestException`, the `400` counterpart of `NotFoundException`.
  - **`Money` gained `plus` and `times`,** with overflow checks (`Math.addExact`, `Math.multiplyExact`). Adding two currencies is an error. Prices are in ARS (`Store.CURRENCY`), so an empty cart costs ARS 0.
  - **The cart page keeps the last quote on screen** while the next one loads (a `linkedSignal` over the `httpResource`), and dims it, so changing a quantity does not blank the page.
- **Rejected alternatives:**
  - **A cart table keyed by an anonymous cookie:** more state, more endpoints and rows to clean up, for a demo with no accounts.
  - **Trusting the prices kept in the browser:** a visitor could edit them, and a price change would go unnoticed until checkout.
  - **A `GET` with the lines in the query string:** the body of a cart has no natural URL form, and a `POST` without side effects is the usual shape for a calculation.

## D-019 — Checkout: one order, one payment, and a key that makes retries safe

- **Status:** Accepted · 2026-12-24
- **Decision:**
  - **The browser chooses the order's id** (a UUID) when the checkout page opens, and places the order with `PUT /api/v1/orders/{id}`. Sending it again (a double click, a retry after a lost answer) returns the same order with `200` instead of `201`, and never charges twice. The same id with other products, customer, address or card is a `409` with `checkout.order_exists`. Nothing else is needed to make placing an order idempotent.
  - **The order's id is its key**, as in a secret link: there are no accounts, so whoever has it can read the order, with the customer's name, email and address. It must be a random UUID (version 4, 122 random bits, from `crypto.randomUUID()`); any other is a `400` with `checkout.invalid_order_id`. A browser that chose a guessable one anyway only exposes the order it placed itself. Order responses carry `Cache-Control: no-store`, the store never logs the id (its logs name orders by number), and the order page (PR 7b) sends no referrer, so the id does not leave the store through a link.
  - **One payment per order.** The store asks the orchestrator to authorize it with `Idempotency-Key: order-<id>` and `reference: PCPS-NNNNNN`, the order's number for people, from a sequence (`order_numbers`). An order that failed is final; the customer tries another card with a new order.
  - **Stock is taken in the transaction that saves the order**, with one conditional update per product (`stock = stock - n where stock >= n`), in a fixed order so two checkouts never wait on each other. If one product is short, nothing is taken and the answer is `409` with `checkout.cart_not_ready`; two checkouts for the last units sell them once.
  - **The orchestrator is called outside any transaction**, after the order is saved, so a slow answer holds no database connection or lock. Then a second, short transaction applies its answer:
    - `Authorized` → `PAID`;
    - `Declined` or `Failed` → `PAYMENT_FAILED`, and the stock goes back in that transaction;
    - `Unknown` → `PAYMENT_PENDING`, with the stock kept: the money may be held.

    - **Refused** (`400`, `404`, or a `422` for a broken rule) → `PAYMENT_FAILED`, with the stock back. The orchestrator refuses before it creates a payment, and every try of an order sends the same body, so there is no payment and never will be. The order's payment shows as `refused`, with the reason.

    With no answer to rely on, the order stays `AWAITING_PAYMENT`: the orchestrator was down or too slow, or it answered `409` (the key in use), `408`, `429` or `5xx`. A rejected API key (`401`, `403`) is here too, because it is checked before the key is looked up, so it says nothing about a payment an earlier try may have created. So is a `422` for a key already used (`idempotency.key_reused`), whose payment may hold money. Placing the order again asks again with the same key, which either creates the payment or returns the one already created. PR 8 adds the webhook receiver and a job that does that without the browser, so no order holds its stock for long.
  - **An order only moves forward** (`OrderStatus.canMoveTo`), and it is saved with optimistic locking (`version`). An older answer that arrives late changes nothing, and two answers about one payment are never both applied.
  - **Test cards are chosen by id** (`approved`, `insufficient-funds`, `timeout`…), listed by `GET /api/v1/test-cards`. The browser never sends a `tok_*` token, so it cannot ask for anything the list does not offer, and the store keeps only the token in the order (D-011).
  - **The orchestrator's API key comes from the environment** (`ORCHESTRATOR_API_KEY`), and its settings never print it. Without one the store still runs, and checkout answers `503` with `checkout.payments_unavailable`. Locally, `scripts/setup-local-payments.sh` signs the store up and writes the key into `.env`; PR 8 adds the webhook endpoint to it, with the receiver.
- **Rejected alternatives:**
  - **`POST /api/v1/orders` with an `Idempotency-Key` header:** the store would keep a second table to map keys to orders. The order's own id already is the key.
  - **Reserving stock when the payment is answered:** two customers could pay for the last unit.
  - **Calling the orchestrator inside the order's transaction:** a timeout would hold a connection and the stock's row locks for up to 30 seconds.
  - **A new payment for each attempt of one order:** each attempt would need its own key, and an unknown payment could be followed by a second charge.
  - **A separate access token returned when the order is placed:** the browser would have to keep it next to the id, which it already keeps, and it would be no harder to guess than 122 random bits.

## D-020 — The checkout and order pages

- **Status:** Accepted · 2026-12-24
- **Decision:**
  - **The checkout page chooses the order's id when it opens** (`crypto.randomUUID()`), and keeps it for every try from that page. A retry after "the store could not be reached" is the same order, never a second charge (D-019). Opening the page again, as "Try another card" does, chooses a new one.
  - **The cart is emptied once the order is placed**, unless its payment failed. A failed payment leaves the cart as it was, so the customer can try another card. "Try another card" passes the failed order in the navigation's state, and the checkout fills in its customer and address from it, never from storage.
  - **The order page can send the order again** (replaced by D-030). For an order awaiting its payment, or with an unknown one, it rebuilds the request from the order (its lines, customer, address and test card) and sends the same `PUT`. The store then asks the orchestrator again with the same key. Until PR 8's webhooks and job, that is how a customer finds out how an unknown payment ended.
  - **The address of an order is its key** (D-019), so no page sends it to another as a referrer. nginx answers with `Referrer-Policy: no-referrer`, and `index.html` says so too, for hosts without this nginx, such as a static site.
  - **Reactive forms**, validated as the backend validates: a postal code is four digits or a CPA, and the province is one of the 24 jurisdictions. A submit with errors marks every field, says what each needs, and moves the focus to the first one. An answer the store refused moves the focus to its message.
- **Rejected alternatives:**
  - **An id chosen when "Place order" is pressed:** a retry after a lost answer would be a new order and a second charge.
  - **Emptying the cart before the answer:** a failed payment would leave the customer with nothing to try again with.
  - **Keeping the customer's details in `localStorage` for next time:** personal data kept on a shared computer, for a store with no accounts.

## D-021 — Webhooks: verified, applied once, in any order; and a job that asks again

- **Status:** Accepted · 2026-12-24
- **Decision:**
  - **`POST /api/v1/webhooks/payments`** receives the orchestrator's events. The signature is checked as Standard Webhooks says:
    - HMAC-SHA256 of `{webhook-id}.{webhook-timestamp}.{body}`, keyed with the bytes after `whsec_` of `ORCHESTRATOR_WEBHOOK_SECRET`;
    - any of the `v1,` signatures in the header may match;
    - compared as base64 text in constant time, so each signature has one spelling;
    - the timestamp must be within five minutes of now, either way.

    A delivery that fails these is `401` with `webhook.invalid_signature`; an event the store cannot read, `400` with `webhook.malformed`; without the secret, `503` with `webhook.not_configured`. A valid one is `204`.
  - **Each event is applied once.** Its id goes into `received_payment_events`, in the transaction that applies it, with what it did: `applied`, `already_known`, `asked`, `conflict` or `not_ours`. A repeat finds it there and is acknowledged.
  - **The order an event is about:**
    - by its payment;
    - or, while the order has not heard from the orchestrator (its answer was lost), by the reference, the order number, when the amount is the order's total.

    Anything else is `not_ours`: kept, acknowledged, and logged.
  - **Events in any order.** The order keeps the number of the last event it applied. An older event, or one whose status the order is at or past, changes nothing. A newer one moves the order forward to it, even past a step whose event has not arrived: the orchestrator's payment is the truth, and the order still never moves back (`OrderStatus.canReach`). An event the order can neither follow nor has passed is a **conflict**, such as an authorized payment for an order whose payment failed. The store then asks the orchestrator for the payment (`GET /api/v1/payments/{id}`):
    - if the orchestrator cannot answer, the event is not kept and the webhook answers `503 webhook.try_later`, so it is delivered again;
    - if the order can follow the answer (or is there already), it does, and the event is kept as `asked`;
    - if not, the event is kept as `conflict` and an error is logged for a person: money may be held for a failed order. The back office releases it (D-024).
  - **Events of one order that arrive together** (the orchestrator sends in parallel whatever is due) collide on the order's version. The one that comes second is applied again on top of the first, up to 5 tries, and only then answers `503 webhook.try_later`. Answering `503` at once would lose nothing, but the store would hear of the change a retry later.
  - **Stock goes back** when an order fails or is cancelled, whoever learned of it: the checkout, a webhook or the job (`OrderPayments`).
  - **A job asks again.** Every minute (`store.payments.ask-again.every`), it picks up to 20 orders awaiting an answer, or with an unknown payment, that have not changed for a minute, the least recently asked about first (`payment_asked_at`, bumped on every question). An order that stays unanswered is not saved, so without it the same oldest orders would be picked on every run. For each one it sends the same authorization with the same key, which creates the payment or returns it as it is now. One order's trouble is logged and never stops the others. The tests turn the schedule off and call it themselves.
  - **The order page follows a waiting order** by itself: a `GET` every 5 seconds, one at a time, for up to 10 minutes, none while the tab is hidden; a check that answers after a manual retry began is dropped, so it never undoes the retry's newer answer. It is announced politely to screen readers when the status changes.
  - **`scripts/setup-local-payments.sh`** now also sends the orchestrator's webhooks to `http://backend:8080/api/v1/webhooks/payments`, and writes the secret into `.env`. The secret is shown only when the endpoint is created, so a lost one means starting over.
- **Rejected alternatives:**
  - **Applying only the next event in sequence, holding the others:** an event lost for good (dead after its retries) would hold the order forever.
  - **Asking the orchestrator on every event:** one more call per event, when the event already says what the call would.
  - **Only webhooks, no job:** an order whose checkout got no answer, and whose payment was never created, would never hear anything.

## D-022 — The back office's sign-in: one admin, a session cookie

- **Status:** Accepted · 2026-12-24
- **Decision:** Spring Security, with two filter chains: `/api/v1/admin/**` needs the admin's session, and everything else is the public store, stateless and open as before.
  - **One admin, from the environment:** `ADMIN_USERNAME` (by default `admin`) and `ADMIN_PASSWORD`, of at least 12 characters: a shorter one stops the store from starting. Without a password the back office is off: signing in answers `503 admin.not_configured`.
  - **`/api/v1/admin/session`:** `POST` signs in, `GET` says who is signed in, `DELETE` signs out. Without a session, any path of the back office is `401 admin.sign_in_required`.
  - **The session lives in the backend's memory,** for an hour without use. Its cookie is `HttpOnly`, `SameSite=Strict`, `Secure` and sent only to `/api/v1/admin`. `SESSION_COOKIE_SECURE=false` is only for the local Compose, which has no HTTPS. The session's id changes at sign-in.
  - **CSRF:** the `XSRF-TOKEN` cookie comes back as the `X-XSRF-TOKEN` header on every change, signing in included; Angular does it by itself. Without it, `403 admin.csrf`. The token changes at sign-in and sign-out.
  - **Guessing:** 5 failures in 5 minutes from one address, then `429 admin.too_many_attempts` with `Retry-After`. The address is the client's, from `X-Forwarded-For`, which Tomcat believes only from a proxy with a private address (nginx, Render).
- **Rejected alternatives:**
  - **An accounts table, with roles and password resets:** the store has one person behind it. It can come later without changing the API.
  - **A JWT kept by the page:** any script in the page could read it, and it could not be ended before it expires. The panel of the orchestrator keeps its token out of the page for the same reason.
  - **HTTP Basic:** the browser would keep the password and send it on every request, with no way to sign out.
  - **Sessions in PostgreSQL (Spring Session):** they would survive a restart, for two more tables and a dependency. Signing in again is cheap for one admin.
  - **Hashing the password (BCrypt):** it protects a stored password that leaks; this one is in the environment as it is, so the hash would sit next to it.

## D-023 — The back office's orders: the payment first, then the order

- **Status:** Accepted · 2026-12-24
- **Decision:** `/api/v1/admin/orders` lists the orders (newest first, by status, a page at a time), shows one with what can be done with it, and does it:

  | Action                                              | Payment | Allowed on            | Already done  |
  | --------------------------------------------------- | ------- | --------------------- | ------------- |
  | `POST /{id}/ship`                                   | capture | a paid order          | the order, 200 |
  | `POST /{id}/cancel`                                 | void    | a paid order          | the order, 200 |
  | `PUT /{id}/refunds/{refundId}` with `amount`        | refund  | a shipped order       | the order, 200 |

  - **The orchestrator acts first, and the order follows its payment** through the same code as the checkout and the webhooks (`OrderPayments`). The webhook of the same change finds it done and changes nothing.
  - **Sending an action again never does it twice.** Capturing and voiding can only happen once. A refund has an id its caller chooses, like an order's (D-019), and its idempotency key is `refund-{orderId}-{refundId}`; the same id with another amount is `409 order.refund_exists`.
  - **When the orchestrator refuses** (`409 order.payment_rejected`), the store reads the payment and follows it before answering. So an action whose answer was lost is found done on the next try, and an order whose authorization expired ends cancelled.
  - **When nobody confirms** (a timeout, a processor down, a rejected API key), it is `503 order.payment_unavailable`, and nothing is assumed: the admin sends it again.
  - **The orchestrator decides how much can be refunded** (`409 order.refund_too_large`). The order keeps what was given back so far (`refunded_amount`), which comes with every answer and webhook about its payment, and only grows.
- **Rejected alternatives:**
  - **Changing the order first and capturing in the background:** the order would say "shipped" while the capture can still be refused.
  - **A table of refunds in the store:** a copy of what the orchestrator keeps and lists. The total is all the store's pages need.
  - **Checking the amount in the store too:** repeating the last refund would find nothing left and fail, though that refund is the one that was done.

## D-024 — Money held for a failed order is released from the back office

- **Status:** Accepted · 2026-12-24
- **Context:** an event is kept as a `conflict` when the order cannot follow its payment (D-021): the order failed or was cancelled, yet the orchestrator says the payment holds money.
- **Decision:**
  - **A conflict belongs to its order.** `received_payment_events` keeps the `order_id`. `GET /api/v1/admin/orders?conflict=true` lists the orders with one, and each order says which payment it is.
  - **`POST /api/v1/admin/orders/{id}/release` gives the money back:** it reads the payment, voids it if it is authorized, or refunds what is left if it was captured. The order stays as it is, and its conflicts become `resolved`.
  - **It is resolved only when the payment ends with no money held or taken.** One that has not settled stays in conflict (`409 order.payment_rejected`), and no confirmation is a `503`. Releasing again answers with the order as it is.
  - **A conflict also ends by itself:** when an event leads the store to read a payment that holds nothing, for an order that ended with nothing sold, the two agree. So the webhook of the release opens no new conflict.
- **Rejected alternatives:**
  - **Releasing by itself when the event arrives:** the disagreement means something unexpected happened. A person looks before money moves.
  - **Reviving the failed order:** its stock went back and may be sold, and the customer was told that it failed.

## D-025 — The back office's pages

- **Status:** Accepted · 2026-12-24
- **Decision:**
  - **They are part of the store's frontend**, under `/admin`: the sign-in, the order list and one order. Every page is lazy-loaded (D-015), so a customer's browser downloads none of them, only the guards and the interceptor below.
  - **The backend decides, the pages follow.** A guard asks `GET /api/v1/admin/session` before opening a page, and sends whoever is not signed in to the sign-in page and back. That is for convenience: every request is checked by the backend (D-022). When the session ends with a page open, the next `401` leads to the sign-in page too.
  - **Only a `/admin/…` address is followed after signing in.** `returnUrl` is in the address, so anyone could write it.
  - **An order offers the `actions` the backend lists,** so the rules of D-023 and D-024 are written once.
  - **Every action moves money, so none is done in one click:** the page says what will happen and asks first.
  - **The page chooses each refund's id, and keeps it until the refund is known to be done** (D-023). Trying again after a lost answer is the same refund, even after closing the form.
- **Rejected alternatives:**
  - **A separate application:** a second build, image and deployment for three pages.
  - **Keeping the session's state in `localStorage`:** it could say "signed in" after the session ended. The cookie is the session, and the backend knows.

## D-026 — End-to-end tests with Playwright, in Docker Compose

- **Status:** Accepted · 2026-12-24
- **Context:** the backend is tested against a fake orchestrator, and the frontend against a fake backend. Both fakes can be wrong, and neither shows what happens between the real applications.
- **Decision:**
  - **`e2e/` holds a few flows, not every rule:** a purchase shipped and refunded, a cancellation, a payment voided in the orchestrator, a failover, a timeout and a declined card. They go through the pages, and check the payment in the orchestrator too.
  - **The webhooks are proved by what only they can tell:** the test voids a paid order's payment in the orchestrator, and the store, which never asks about paid orders, cancels it.
  - **`scripts/e2e.sh` runs them the same way in CI and locally**, on the local environment of D-016 with a Compose project, ports, passwords and data of its own, deleted at the end. The developer's environment is not touched.
  - **Playwright runs in its official image,** which has the browsers of its version, and shares the frontend container's network. So the store is at `localhost`, where browsers allow `crypto.randomUUID` (D-019) without HTTPS.
  - **No retries.** A test that passes only the second time hides a race between the applications. The first run found one: events of the same order delivered together (D-021).
  - **In CI it is a job of its own,** next to the checks, so a failure says which kind it is.
- **Rejected alternatives:**
  - **Tests against the API only:** quicker, but the order page that updates itself, the session cookie and the CSRF token would stay untested together.
  - **Starting the applications from the tests with Testcontainers:** a second description of the environment that Compose already describes.

## D-027 — The public demo on Render and Neon

- **Status:** Accepted · 2026-12-24
- **Decision:**
  - **Render Blueprint (`render.yaml`):** the API and the frontend as two free Docker web services in the Virginia region, built from the Dockerfiles that CI and the end-to-end tests use, and deployed from `main`. The database is on Neon's free plan, next to them. The payments go to the orchestrator's own demo, where the store is one more merchant.
  - **The frontend's nginx forwards `/api` to the API's public address** (`API_UPSTREAM`), as it does locally (D-015), so the browser still talks to one origin. Over https it checks the certificate, and it sends the API's own name as `Host`, because Render finds the service by it.
  - **The owner enters the secrets in Render's dashboard;** Render makes up the admin's password. The webhook secret is not in the Blueprint: it exists only once the API has an address, and the store refuses to start with one that is not a secret.
  - **The API's image carries an AOT cache** (Java 25): the classes loaded and linked by one start at build time, without a database. On the free plan's tenth of a CPU, the start goes from 95 to 54 seconds, which is what a visitor waits when the demo sleeps. It needs the same JVM and collector at build time and at run time, so both are fixed in the Dockerfile.
- **Rejected alternatives:**
  - **The frontend as a Render static site,** as the plan first said: it would not sleep, but Render does not document that a rewrite to another service forwards every method, the body and the cookies, which the checkout and the back office need. The address would also have to be written in the repository. nginx is what the tests cover.
  - **The browser calling the API at its own address:** it needs CORS and cookies across sites, against D-015 and D-022.
  - **A GraalVM native image:** it starts in a moment, but the build is slow and needs hints for reflection. The cache is one command.

## D-028 — Navigation: the catalog is always one click away

- **Status:** Accepted · 2026-12-24
- **Context:** from the cart, the checkout or an order, the only way back to the catalog was the store's name, which does not look like a link. A new page opened as far down as the last one had been scrolled.
- **Decision:**
  - **The header stays on screen** and has a "Catalog" link, marked as the current page there.
  - **Every page but the catalog starts with "Back to the catalog".** It is part of the application's shell, not of each page, so a new page has it too. It returns to the last list the customer saw, with its category, order and page, because all of that is in the list's address (D-017). The address is kept in memory only: another visit starts from the whole catalog.
  - **A new page starts at its top, and the browser's back button returns to where the list was** (the router's `scrollPositionRestoration`). The router scrolls before the products arrive, when the list is still short, so the catalog scrolls there again once they do.
  - **The skip link moves the focus itself.** With `<base href="/">`, its `#main` is an address of the home page, so following it left any other page.
- **Rejected alternatives:**
  - **`history.back()` in the button:** it returns to the page before, which is not always the catalog, and leaves the store for whoever arrived from another site.
  - **Breadcrumbs on every page:** the cart, the checkout and an order are not inside a category. A product's page keeps its own.

## D-029 — The store in English and Spanish

- **Status:** Accepted · 2026-12-24
- **Context:** the store sells in Argentina, and the people who look at the project read English or Spanish. Its texts come from two places: the pages, and the API's catalog and test cards.
- **Decision:**
  - **The API answers in the first language of `Accept-Language` that the store speaks,** or in English. That is what the header is for, and the addresses stay the same. An endpoint with texts takes a `Language` parameter, resolved in one place that also adds `Vary: Accept-Language`, so a cache never mixes both.
  - **A text is a `LocalizedText`,** which cannot be built with a language missing. The domain carries both texts and the web layer picks one, so the use cases know nothing about languages.
  - **The catalog keeps each language in a column** (`name` and `name_es`), both `NOT NULL`: the database itself refuses a product without its Spanish text, and a page of products runs the same three queries.
  - **Problem details stay in English,** because they are for developers. The pages explain an error from its `code`.
  - **The pages' texts are typed dictionaries,** one per feature, next to its pages (`cart-texts.ts`). `defineTexts` takes the English and the Spanish ones, and the build fails when a text is missing in either. A text with a number or a name is a function, so each language orders and counts its own way. A page reads them through a signal (`injectTexts`), so changing the language changes the page on screen, with whatever was typed in it, and each dictionary travels with its lazy page.
  - **The requests whose answer has texts carry `Language.headers()`.** In an `httpResource` that is also what makes it ask again when the language changes. A cart's prices have no texts, and are not asked for again.
  - **A route's `title` is a key** of the titles both languages have. A page whose title comes from data has none there and sets its own, always, so the two never write over each other.
  - **The store starts in the browser's language:** the first of `navigator.languages` that it speaks, or English. The switch in the header changes it on every page, back office included, and only that choice is kept (`localStorage`), never the guess.
  - **Each language writes amounts and dates its own way,** with `Intl`: "$ 899.999,00" in Spanish and "ARS 899,999.00" in English, where a "$" alone would be read as dollars. English dates are written as in "24 Dec 2026", which nobody reads as another day. The two pipes are not pure, so what is on the screen changes with the language.
  - **Technical values keep their decimal point** ("4.7 GHz"), as the makers write them; only words are translated.
- **Rejected alternatives:**
  - **A translations table, with a row per text and language:** a new language would need no new columns, but nothing would refuse a missing row, and every list would need another join. Two languages are what the store needs.
  - **`?lang=es` or addresses under `/es`:** each page would have two addresses, and an order's address, which is its key (D-019), would have to be the same order in both.
  - **Angular's own i18n (`@angular/localize`):** it builds one application per language, so changing it loads the store again at another address, and loses what was typed in the checkout.
  - **ngx-translate or Transloco:** the texts are looked up by strings, so a missing or misspelled one shows only when someone opens that page. Two languages and typed objects need no library.
  - **Translating the catalog in the browser:** its texts would live away from the products, and a new product would show in English until the next deploy of the frontend.

## D-030 — Trying a payment again needs only the order

- **Status:** Accepted · 2026-12-25 · replaces that part of D-020
- **Context:** the order page rebuilt the whole order and sent its `PUT` again to try a payment that was not answered. That needs the card, which works for a test card's name. A card from Mercado Pago's form comes as a one-use token (plan #1, item 10d), which the browser would have to keep, or the API give back.
- **Decision:** `POST /api/v1/orders/{id}/payment`, with no body, asks the orchestrator again with the card and the key saved with the order, as the job of D-021 does. An order that does not wait for its payment is returned as it is, so a repeat does nothing. The `PUT` still completes a payment when the checkout page sends it again after a lost answer (D-019).
- **Rejected alternative:** returning the token in the order, for the page to send it back: the browser has no use for it, and the store already has it.

## D-031 — Mercado Pago's cards at the checkout, in test mode

- **Status:** Accepted · 2026-12-25 · refines D-011 and D-019
- **Context:** the owner chose to show a real processor in its test mode. The orchestrator has it since its D-058, and takes `mp:<brand>:<token>` as the payment method. The token comes from Mercado Pago's form in the customer's browser.
- **Decision (the API):**
  - **An order is paid with one card:** a `testCard`, by its id, or a `mercadoPago` one, with its brand and its one-use token. Both or none is a `400` with `checkout.one_card`.
  - **The browser sends the brand and the token apart, and the backend builds the orchestrator's token.** Each is checked by its exact shape, so the browser still cannot ask for a `tok_*` (D-019).
  - **The order keeps the token,** because every try of its payment must send the same card (D-019). It works once, only with the store's own credentials, and is no card data. It is never given back or logged: an order shows only the brand.
  - **`GET /api/v1/payment-options` says whether the store offers it,** with the public key the form needs. So it is turned on by the backend's environment alone, and the frontend stays one build for every environment.
  - **The access token is only the orchestrator's.** Compose passes it there, and the backend never sees it.
- **Decision (the form):**
  - **Mercado Pago's "secure fields":** the number, the date and the code are three frames of its site, and its script changes them for the token. The store keeps its own layout, texts, languages and button. The holder's name and DNI are the store's fields, sent only to Mercado Pago.
  - **Its script is loaded only when a customer chooses to pay with it.** Nobody else's browser contacts Mercado Pago. Its fraud prevention, which profiles the browser, and its metrics are off: test cards need neither.
  - **The content security policy allows three addresses** and nothing else: `sdk.mercadopago.com` for the script, `secure-fields.mercadopago.com` for the frames, and `api.mercadopago.com` for its answers. The script runs in the store's page, so it could read what that page shows, as on every site that uses it.
  - **The brand comes from the number's first digits.** Only a credit card is taken, because that is what the orchestrator sends.
  - **The token is asked for when the order is placed, and kept while nothing changes.** Sending the order again after a lost answer sends the same card, so it is the same order (D-019), even after a look at a test card or a change of language.
  - **The frames are made again when the language or the theme changes:** their texts and colors are fixed when they are made. What was typed in them is lost, but a card already changed for its token is kept, and the form says so.
- **Rejected alternatives:**
  - **The public key in the frontend's build or in nginx's environment:** a build per environment, or a second place that must agree with the backend.
  - **Mercado Pago's ready-made form (Card Payment Brick):** it has its own button, which would sit next to the store's, asks for the email again, and needs more addresses in the policy.
  - **Its `@mercadopago/sdk-js` package:** it only adds the same script to the page, always from Mercado Pago's site.
  - **Paying Mercado Pago from the store:** the orchestrator exists so that a merchant does not integrate each processor.
- **Not confirmed yet:** the form was checked in a browser against Mercado Pago's own frames, with its API's answers imitated. The last step of item 10d checks it with the owner's test credentials.
