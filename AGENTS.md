# AGENTS.md

Instructions for AI agents and contributors working on this repository.
What the store does is in [`docs/PRODUCT.md`](docs/PRODUCT.md); the reasoning behind every rule is in [`docs/DECISIONS.md`](docs/DECISIONS.md) (referenced as `D-XXX`).

## Project

A small **online store of computer components** that takes its payments through the [payment orchestrator](https://github.com/GabiAntico/payment-orchestrator), as one of its merchants (D-001). Backend in Java with Spring Boot, frontend in Angular with Tailwind CSS (D-002). It is a portfolio project: the code must look like professional, production-minded work, and every design choice must be explainable.

## Golden rules

1. **English everywhere** (code, comments, commits, branches, PRs, docs), **except what a person reads in the store**, which is written in English and in Spanish, side by side (D-008, D-029). A new text comes in both.
2. **Never commit or push directly to `main` or `develop`**. Work on a branch and open a PR (D-003).
3. **Money is `long` minor units plus an ISO 4217 currency**. Never `double`, `float` or `BigDecimal` amounts in the domain (see `docs/PRODUCT.md`).
4. **No card data, no secrets** in code, logs, fixtures, issues or PRs. The repository is public (D-009). Test values must not look like real secrets either: GitHub push protection rejects them.
5. **The orchestrator's API key and webhook secret live only in the backend's environment**: never in the frontend, a response or a log (D-011).
6. **Every purchase carries an `Idempotency-Key` derived from the order, and every webhook is verified and applied once** (D-011).
7. **Business rules live in each feature's `domain` package** and are covered by unit tests. Controllers stay thin.
8. **Every schema change ships with a Flyway migration**. Never edit an applied migration; add a new one.
9. **Never bump versions, edit `CHANGELOG.md` or create tags by hand**: release-please owns them (D-006).
10. **Use the owner's personal GitHub identity** (`GabiAntico`, noreply email). Check `git config user.email` and `gh auth status` before committing or using `gh`.
11. **No AI attribution**: commits, PRs, issues, comments and docs never carry a `Co-Authored-By` trailer for an AI tool or a line such as "Generated with" an AI tool. The owner is the only author. The AI review posts as the owner's own GitHub App, by design (D-007, D-014).
12. **Record new architecture or technology decisions** in `docs/DECISIONS.md`, and product rule changes in `docs/PRODUCT.md`, in the same PR.

## Repository layout

```
.
├── backend/                  # Spring Boot API (Java 25, Maven wrapper)
│   ├── src/main/java/io/github/gabiantico/pcpartsstore/
│   │   ├── <feature>/        # catalog, cart, order, payment, admin: domain, application, infrastructure, web (D-013)
│   │   └── shared/           # what every feature uses (OpenAPI, errors)
│   ├── src/main/resources/db/migration/  # Flyway migrations: V<n>__<description>.sql
│   ├── src/test/java/…       # unit, integration (Testcontainers) and ArchUnit tests
│   ├── .java-version         # the JDK CI uses
│   └── Dockerfile
├── frontend/                 # Angular 22 + Tailwind CSS 4: the store and the back office
│   ├── src/app/
│   │   ├── features/<feature>/  # one folder per page or flow: home, catalog, cart… (D-015)
│   │   ├── layout/           # the header and the footer
│   │   └── shared/           # what every feature uses (language, theme, page titles, money)
│   ├── src/styles.css        # Tailwind, the brand colors and the dark variant
│   ├── nginx/                # the container's web server: /api forwarded to the backend, security headers
│   ├── .nvmrc                # the Node version CI uses
│   └── Dockerfile
├── compose.yaml              # the local environment: PostgreSQL, the store and the orchestrator (D-016)
├── compose/                  # files the local environment mounts (the database init script)
├── e2e/                      # end-to-end tests (Playwright) of the store with the orchestrator (D-026)
├── render.yaml               # the public demo on Render: two Docker web services (D-027)
├── scripts/
│   ├── check-in-docker.sh    # CI checks inside containers (D-012)
│   ├── e2e.sh                # end-to-end tests in an environment of their own (D-026)
│   ├── fetch-orchestrator.sh # the orchestrator's source for Docker Compose
│   └── setup-local-payments.sh # connects the store to the local orchestrator: merchant and webhooks
├── docs/
│   ├── PRODUCT.md            # what the store does: catalog, checkout, order lifecycle, webhooks
│   └── DECISIONS.md          # decision log
├── .agents/skills/           # agent skills shared by every tool (incremental-handoff)
└── .github/workflows/        # ci.yml (PR checks), ai-review.yml, release.yml (release-please)
```

## Commands

**Backend**, from `backend/` (JDK 25; the wrapper downloads Maven):

| Command                                     | Purpose                                                                 |
| ------------------------------------------- | ----------------------------------------------------------------------- |
| `./mvnw spotless:apply`                     | Format the code                                                         |
| `./mvnw spotless:check verify`              | Check formatting, build and run every test, as CI does (needs Docker)  |
| `./mvnw spring-boot:test-run`               | Run the API at `http://localhost:8080` against a PostgreSQL started by Testcontainers |
| `./mvnw spring-boot:run`                    | Run the API against the database in `SPRING_DATASOURCE_URL`, `_USERNAME` and `_PASSWORD` |

The API serves its health at `/actuator/health/liveness` and `/actuator/health/readiness`, and its docs at `/swagger-ui.html` (D-013).

**Frontend**, from `frontend/` (Node 26):

| Command                 | Purpose                                                                       |
| ----------------------- | ----------------------------------------------------------------------------- |
| `npm ci`                | Install the exact dependencies in `package-lock.json`                         |
| `npm start`             | Serve the app at `http://localhost:4200`; `/api` goes to the backend on 8080 |
| `npm run format`        | Format the code with Prettier (Tailwind classes sorted)                       |
| `npm run format:check`, `npm run lint`, `npm test`, `npm run build` | The frontend checks CI runs           |

**Local environment**, from the repository root (Docker and Git; D-016):

| Command                                  | Purpose                                                                    |
| ---------------------------------------- | -------------------------------------------------------------------------- |
| `cp .env.example .env`                   | Once: then set `POSTGRES_PASSWORD`                                         |
| `scripts/fetch-orchestrator.sh`          | Put the orchestrator's source at `ORCHESTRATOR_REF` in `.orchestrator/`    |
| `docker compose up --build`              | Start PostgreSQL, the store (8070, API on 8090) and the orchestrator (API 8080, panel 8081) |
| `docker compose down`                    | Stop everything; add `--volumes` to delete the data too                    |
| `scripts/setup-local-payments.sh`        | Once, with Compose running: sign the store up in the local orchestrator and send its webhooks to the backend; writes the keys and the webhook secret into `.env` |

**Everything**, from the repository root: `scripts/check-in-docker.sh` runs the CI checks inside containers, for hosts that cannot run them (D-012).

**End to end**, from the repository root: `scripts/e2e.sh` starts the store and the orchestrator in a Compose project of its own, tests them in a browser and deletes everything (D-026). `KEEP=1` leaves it running, and other arguments go to `playwright test`, such as `-g webhook`. Run it when a change touches the checkout, the payments, the webhooks or the back office.

**Before opening a PR**, the checks that CI runs must pass (D-005).

## Working in small increments (D-010)

Any work that takes more than one step or one PR follows [`.agents/skills/incremental-handoff/SKILL.md`](.agents/skills/incremental-handoff/SKILL.md). Read it before starting. In short:

- Split the work into small PRs with one purpose each, and each PR into small verified commits, pushed as you go.
- The handoff lives on GitHub, never in the repository: a `plan` issue when the work needs two or more PRs, and a `<!-- handoff -->` comment on the draft PR, edited in place.
- **Before starting any work, check for open handoffs**: `gh issue list --label plan --state open` and `gh pr list --state open --draft`.
- PRs stay in draft while work is in progress (the AI review skips drafts) and are marked ready for review once complete.

## Git workflow (D-003, D-004)

### Branches

| Branch                              | Created from | PR into   | Merge method |
| ----------------------------------- | ------------ | --------- | ------------ |
| `feature/<kebab-name>`              | `develop`    | `develop` | Squash       |
| `fix/<kebab-name>`                  | `develop`    | `develop` | Squash       |
| `refactor/<kebab-name>`             | `develop`    | `develop` | Squash       |
| `docs/<kebab-name>`                 | `develop`    | `develop` | Squash       |
| `hotfix/<kebab-name>`               | `main`       | `main`    | Merge commit |
| `develop` (release promotion)       | —            | `main`    | Merge commit |
| `main` (back-merge after a release) | —            | `develop` | Merge commit |

- `develop` is the default branch. Rulesets on `main` and `develop` require a PR, passing CI checks and resolved conversations, and enforce the merge methods above.
- Names: lowercase kebab-case after the prefix (`feature/order-lifecycle`).
- Delete work branches after merging; never reuse a squash-merged branch.
- **Never squash** anything that goes into `main` or back into `develop`.

### Commits and PR titles

[Conventional Commits](https://www.conventionalcommits.org/): `type(scope): description`, imperative mood, lowercase, no trailing period.

- Types: `feat`, `fix`, `refactor`, `docs`, `test`, `style`, `perf`, `build`, `ci`, `chore`, `revert`.
- Branch ↔ type: `feature/` → `feat`, `fix/` and `hotfix/` → `fix`, `refactor/` → `refactor`, `docs/` → `docs`. Tooling changes (`ci`, `build`, `chore`, `test`) go on a `feature/` branch with the matching type.
- Breaking changes: `feat!: …` or a `BREAKING CHANGE:` footer.
- Common scopes: `api`, `catalog`, `cart`, `orders`, `payments`, `webhooks`, `admin`, `web`, `db`, `ci`, `deps`.
- **The PR title must also be a Conventional Commit**: it becomes the squashed commit message and feeds the CHANGELOG. CI checks it.

### AI review (D-007)

- Every PR is reviewed by Claude, posting as `gabrielantico-reviewer[bot]`. It runs when the PR is opened, reopened or marked ready for review.
- To request a new review after pushing changes, add the `ai-review` label.
- The review is advisory, but its comments are conversations that must be resolved before merging. **Reply to each one before resolving it**: `Fixed in <sha>`, or why the code stays as is.

### Releases (D-006)

1. PR `develop` → `main` (merge commit).
2. release-please opens a `chore(main): release X.Y.Z` PR. Review it and merge it: that creates the tag and the GitHub Release.
3. Merge the automatic back-merge PR `main` → `develop` with a merge commit.
