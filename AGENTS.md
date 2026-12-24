# AGENTS.md

Instructions for AI agents and contributors working on this repository.
What the store does is in [`docs/PRODUCT.md`](docs/PRODUCT.md); the reasoning behind every rule is in [`docs/DECISIONS.md`](docs/DECISIONS.md) (referenced as `D-XXX`).

## Project

A small **online store of computer components** that takes its payments through the [payment orchestrator](https://github.com/GabiAntico/payment-orchestrator), as one of its merchants (D-001). Backend in Java with Spring Boot, frontend in Angular with Tailwind CSS (D-002). It is a portfolio project: the code must look like professional, production-minded work, and every design choice must be explainable.

## Golden rules

1. **English everywhere**: code, comments, commits, branches, PRs, docs, and the store's pages (D-008).
2. **Never commit or push directly to `main` or `develop`**. Work on a branch and open a PR (D-003).
3. **Money is `long` minor units plus an ISO 4217 currency**. Never `double`, `float` or `BigDecimal` amounts in the domain (see `docs/PRODUCT.md`).
4. **No card data, no secrets** in code, logs, fixtures, issues or PRs. The repository is public (D-009). Test values must not look like real secrets either: GitHub push protection rejects them.
5. **The orchestrator's API key and webhook secret live only in the backend's environment**: never in the frontend, a response or a log (D-011).
6. **Every purchase carries an `Idempotency-Key` derived from the order, and every webhook is verified and applied once** (D-011).
7. **Business rules live in each feature's `domain` package** and are covered by unit tests. Controllers stay thin.
8. **Every schema change ships with a Flyway migration**. Never edit an applied migration; add a new one.
9. **Never bump versions, edit `CHANGELOG.md` or create tags by hand**: release-please owns them (D-006).
10. **Use the owner's personal GitHub identity** (`GabiAntico`, noreply email). Check `git config user.email` and `gh auth status` before committing or using `gh`.
11. **Record new architecture or technology decisions** in `docs/DECISIONS.md`, and product rule changes in `docs/PRODUCT.md`, in the same PR.

## Repository layout

```
.
├── backend/                  # Spring Boot API (Java, Maven wrapper)          — added by its skeleton PR
├── frontend/                 # Angular + Tailwind CSS store and back office   — added by its skeleton PR
├── docs/
│   ├── PRODUCT.md            # what the store does: catalog, checkout, order lifecycle, webhooks
│   └── DECISIONS.md          # decision log
├── .agents/skills/           # agent skills shared by every tool (incremental-handoff)
└── .github/workflows/        # ci.yml (PR checks), ai-review.yml, release.yml (release-please)
```

## Commands

Each application's commands are added here by the PR that creates it. **Before opening a PR**, the checks that CI runs must pass (D-005).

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
