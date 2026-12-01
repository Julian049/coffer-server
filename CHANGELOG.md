# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [2.6.0] - 2026-12-01

### Added
- RappiCuenta's monthly interest summary («Resumen de remuneración») is read as an income draft dated by the day the email arrives (#150).

### Changed
- Mail reader tests use invented data and cover more Bancolombia alerts: transfers to a key that is an alias or a phone, QR payments with the full payer name, account transfers without cents, and every alert read from its HTML-only email.
- Neutral wording in comments, the PR template and the contract's examples.
- Spring Boot 4.1.2 -> 4.2.0 and Maven 3.10.0 -> 3.10.2 (Dependabot).
- springdoc stays on 3.2.0: 3.2.1 brings swagger-core 3, which breaks the contract validator used by the tests; Dependabot ignores it until the validator moves to swagger-core 3.

## [2.5.0] - 2026-11-25

### Added

- Draft rules sync (#141): V20 creates `draft_rules` (a merchant, optionally with an exact amount and/or an account, registered with a title and a category; level `SURE`/`PROBABLE`, origin `USER`/`LEARNED`, enabled, position) and the new `draftRule` entity travels through push and pull (`DraftRuleSyncHandler`). The account and category must be the user's; the phone applies the rules (ADR-0010).

## [2.4.2] - 2026-11-23

### Fixed

- Bancolombia payments through Botón Bancolombia (PSE, «… desde producto *NNNN. DD/MM/AAAA HH:MM:SS») and by QR code («pagaste … por codigo QR desde tu cuenta … a la llave …») matched no pattern, so the mail stayed `FAILED` and no draft was created. Both are now read as expenses: the PSE biller is the merchant and, since the QR mail names none, the key stands in for it (#140).
- Render's health check and the keep-awake pinger now call `/actuator/health/liveness`, which checks only the app. `/actuator/health` also checks the database, so pinging it every few minutes kept the Neon compute awake around the clock and used up the monthly quota.

## [2.4.1] - 2026-11-11

### Fixed

- Uber receipts that arrive only as HTML: «Total» and «COP» sit in separate cells, so the text had a line break between them and the reader, which looked for «Total COP», left the mail `FAILED`. Any whitespace between the two words is now accepted (#134).

## [2.4.0] - 2026-11-04

### Added
- V19: `transactions.source_merchant`, `draft_id` and `split_group_id` (nullable); the sync accepts and returns them and a push without them keeps the stored values (2.4-01, #128).

## [2.3.3] - 2026-11-04

### Fixed

- RappiCuenta money received, forwarded by hand: Gmail separates the rows with lines of dashes, which sat between «Fecha de la transacción» and «Hora de la transacción», so no reader understood the mail and it stayed `FAILED`. The reader now ignores runs of dashes.

## [2.3.0] - 2026-11-03

### Added

- Mail rules sync (#120): V18 creates `mail_rules` (a provider, optionally with its last 4 digits, sent to one account of the user) and the new `mailRule` entity travels through push and pull (`MailRuleSyncHandler`, API 2.3.0). The phone applies the rules (REQ-COR-11, ADR-0010).
- Uber as an email provider (#121): `UberReader` reads a trip receipt (`Total COP …`, the first payment method `••••9533` and its time, month first and 12-hour) as an expense at «Uber» with source `UBER`. Tested with an anonymized copy of a real receipt.

### Changed

- Email readers are modular (#119): `ReceiptReader`, one `@Component` per provider (`BancolombiaReader`, `RappiCuentaReader`, `RappiCardReader`) behind `ReceiptParsers`. A Bancolombia purchase with `T.Cred` is now `BANCOLOMBIA_TC` and money received in RappiCuenta is `RAPPICUENTA`; everything else reads as before.
- V18 drops `ck_drafts_source` and widens `transaction_drafts.source` to 30 characters; the contract's `TransactionDraftData.source` is a pattern instead of an enum (API 2.3.0), so a new provider needs no migration (REQ-COR-13).

## [2.2.1] - 2026-11-03

### Security

- Spring Boot 4.1.1 → 4.1.2. The weekly Dependency-Check had failed on `main` since 2026-10-19 with CVEs reported in `tomcat-embed-core` 11.0.24; the same scan passes on 4.1.2.

### Changed

- Build and test dependencies: JaCoCo 0.8.15 → 0.8.16, springdoc 3.1.1 → 3.2.0 (the OpenAPI page is off in production), the Maven minor/patch group and `gitleaks-action`. No migration and no contract change.

## [2.2.0] - 2026-10-29

### Added

- V17 adds `categories.color` (`#RRGGBB`, optional); it syncs both ways and a push without it keeps the stored color (REQ-CAT-05, 2.2).
- Two more Bancolombia emails are read: «Transferiste … desde tu cuenta *NNNN a la cuenta *NNNN» (an expense to that account) and «Recibiste un pago de Nomina de … en tu cuenta de Ahorros» (an income, without digits; pick the account in Revisar).
- Two bank emails are read as drafts: a Bancolombia transfer sent through a key («transferiste $… la llave … desde tu cuenta *NNNN …») is an expense to that person, and money received in RappiCuenta («Monto recibido») is an income from the bank that sent it (source `RAPPICARD`, no digits).

### Fixed

- RappiCard emails that come only as HTML no longer end FAILED: the HTML is now decoded with all its entities (`transacci&oacute;n` kept the readers' labels from matching) and its `<style>` is dropped.
- The mail listener retries in 5 s after a connection that had worked is dropped by Gmail; the backoff only grows while connecting itself fails (it used to climb to 10 minutes and stay there).

## [2.1.1] - 2026-10-28

### Fixed

- Bancolombia credit card purchase emails («Compraste COP… en … con tu T.Cred *NNNN, el … a las …») become drafts; no reader knew them, so they ended FAILED

## [2.1.0] - 2026-10-27

### Security
- Login throttling now holds behind a reverse proxy: an IP-independent cap of 10 attempts/minute per account backstops the per-(IP, identifier) window, which never filled behind Render because the forwarded client IP is unstable (2.1 security review, S23-SEC03).
- The OpenAPI schema (`/v3/api-docs`) is disabled in the production profile; it is kept in local and staging (2.1 security review, S23-SEC06).

## [2.0.2] - 2026-10-27

### Fixed

- The log says why an inbound email was ignored or failed (no `+code` in the recipients, an unknown code, Gmail's forwarding confirmation, no reader for the text), as `inbound_messages.error` already did
- A rejected FCM notice logs FCM's status and error body, or why the access token could not be obtained, instead of a bare warning

## [2.0.1] - 2026-10-27

### Fixed

- The mail listener runs on a platform thread: on a single CPU its IMAP IDLE pinned the only carrier of the virtual threads, so no request was served and Render restarted the service after its health check timed out

## [2.0.0] - 2026-10-27

### Added

- V15 (S18, 2.0): several tags per transaction (`transactions.tag_ids`, ADR-0015) and a color per tag (`tags.color`); `tagId` stays for 1.6 apps and mirrors the first tag; `openapi.yml` 2.0.0
- V16 (S19, S20, 2.0): reading bank receipts by email (ADR-0014). A `mail` module keeps an IMAP IDLE connection to Coffer's Gmail (`MAIL_IMAP_USER`, `MAIL_IMAP_PASSWORD`; off without them), queues each email in `inbound_messages` with its Message-ID as the guard against copies, reads Bancolombia (payment, transfer received) and RappiCard (purchase) receipts with rules and stores a `transactionDraft` for the user of the `+code`, which syncs to the phone; failed bodies are kept 7 days. `users.mail_code` and Gmail's forwarding confirmation show in `/me` (`forwardingAddress`, `forwardingConfirmation`); `accounts.lastDigits` and `user_settings.notifyDrafts` sync and are optional for older apps
- FCM notices (ADR-0016): `PUT`/`DELETE /api/v1/me/device-token`, and a `notify` module that sends a data message per draft through FCM HTTP v1 with the service account in `FCM_CREDENTIALS` (off without it, or when the user turns it off)
- Password reset with a 6-digit code (REQ-AUT-09, REQ-AUT-10): `POST /api/v1/auth/password-reset` (always 202) and `/password-reset/confirm` (revokes every session); the code is sent through Brevo's HTTP API (`BREVO_API_KEY`), is stored as a BCrypt hash, lasts 15 minutes, allows 5 attempts and at most 3 codes an hour

## [1.6.0] - 2026-10-23

### Added

- V14 (S15, #89): `user_settings.loan_payment_category_id` (the expense category that receives the principal of loan installments) and `accounts.include_in_net` (the custom net balance), both synced and optional for older apps; `openapi.yml` 1.5.0

### Changed

- Version 1.6.0 (Sprint 15)
- The net balance mode `TOTAL_DEBT` becomes `CUSTOM`; apps that still send `TOTAL_DEBT` are stored as `CUSTOM`
- Links to `coffer-docs` removed from the README and the issue template, because it is now private; a Gitleaks workflow scans every PR and push for secrets
- README and `LICENSE` point to the legal pages published from `coffer-app` with GitHub Pages, because `coffer-docs` is now private

## [1.5.0] - 2026-10-22

### Changed

- Version 1.5.0 (Sprint 14)
- Proprietary `LICENSE` (all rights reserved) and the README license section (S14-H03, coffer-app#148)

### Added

- `DELETE /api/v1/me` (S14-H01, #82): deletes the account and everything it owns after the password or, for Google-only accounts, a fresh Google ID token (wrong proof: 403 `FIN-CONFIRMATION`, so the app does not read it as an expired session); limited to 5 attempts per minute. No migration: every user table already cascades from `users` (openapi 1.4.0)

## [1.4.0] - 2026-10-22

### Added

- V13 (S12, #78): `transactions.concept`, a transfer's note apart from its title, and `user_settings.net_balance_mode` (`PERIOD` or `TOTAL_DEBT`, REQ-CTA-08); both sync as `concept` and `netBalanceMode` (openapi 1.3.0). Settings pushed without the mode keep the stored one
- `OPENING_BALANCE` system category key, for the movement that carries an account's opening balance (S12-H03)

### Changed

- Version 1.4.0 (Sprints 12 and 13)

## [1.3.0] - 2026-10-21

### Added

- `ChangeLogPurgeJob`: daily at 03:00 UTC, deletes change history entries older than 90 days (REQ-HIS-04, #72)

### Changed

- Version 1.3.0 (Sprint 11)

## [1.2.0] - 2026-10-20

### Added

- Loans in the sync (S10-SRV01, REQ-PRE-01 to 03, 08): `loanDetails` in push and pull with `LoanDetailsSyncHandler` (a LOAN account; a detailed loan needs amount, installments, rate and first due date, a simple one its monthly payment; the disbursement account must exist); V12 adds `loan_details.amortization` (`FIXED_PAYMENT` or `FIXED_PRINCIPAL`, optional in the contract, `openapi.yml` 1.2.0) (#67)

## [1.1.0] - 2026-10-20

### Added

- `categories.exclude_from_reports` (V11) and `excludeFromReports` in the category sync (S9-H03, REQ-CAT-04, `openapi.yml` 1.1.0): optional, so a `v1.0.x` app that does not send it keeps its categories included (#62)

## [1.0.0] - 2026-10-19

### Added

- `POST /api/v1/auth/google` (REQ-AUT-03, moved from S11 into 1.0.0): `GoogleTokenVerifier` checks Google's signature (JWKS), issuer, audience = `GOOGLE_CLIENT_ID`, expiry and verified email; the user is found by Google subject, else linked by email, else created with a username taken from the email. Without `GOOGLE_CLIENT_ID` every token is refused

### Removed

- `V10`: drops `transactions_mvp` and the MVP `owner` user with its rows; the MVP data is not claimed, the history arrives with the CSV import (S8-OPS03)

## [0.8.0] - 2026-10-19

### Added

- `V8` (credit cards, loans, deferred purchases, installments) and `V9` (foreign keys from transactions to installments and recurring expenses, sync and business indexes), copied from data-model §4.3
- Sync of `creditCardDetails`, `deferredPurchase` and `installment` (S7-SRV01): card terms only for a `CREDIT_CARD` account; a deferred purchase is an expense of that card for the same amount; an installment belongs to a deferred purchase or a loan, never both, and the live installments of a purchase never add up to more principal than it
- A transaction's `installmentId` must point to an installment of the same user (`FIN-REFERENCE`)

### Fixed

- Pull keyed loaded rows by id only, so a card's terms (same id as its account) replaced the account in the page

## [0.7.0] - 2026-10-18

### Added

- Sync of `recurringExpense` (S6-SRV01): push and pull with last-write-wins; the category must be an expense one, the account and category must exist, and only `CUSTOM` carries `intervalCount` and `intervalUnit`
- A transaction's `recurringId` must point to a recurring expense of the same user (`FIN-REFERENCE`)

## [0.6.0] - 2026-10-18

### Added

- `V7`: `change_log` (history of every transaction) and `recurring_expenses` (used from S6)
- Sync of `changeLog`: push and pull with last-write-wins like the other tables; a JSON null before or after value is stored as SQL NULL

## [0.5.0] - 2026-10-18

### Changed

- Push rejects changing the type of an existing account and turning a category that has subcategories into a subcategory (`FIN-VALIDATION`)

## [0.4.0] - 2026-10-17

### Added

- Ledger schema: `V4` (global `sync_version` sequence and trigger), `V5` (`user_settings`, `accounts`, `categories`, `tags`), `V6` (new `transactions`; the MVP table is kept as `transactions_mvp` and its rows move to the `owner` user)
- `GET /api/v1/sync/pull`: changes of every synced table ordered by the global version, deletions included, `remaining` on the initial download
- Ledger JPA entities and repositories; `FlywayMigrationIT` (empty database and database with MVP data) and `PullServiceIT`
- `POST /api/v1/sync/push`: batches of up to 200 changes, one result per change (`APPLIED` with version, `STALE`, `REJECTED` with `FIN-VALIDATION`/`FIN-NOT-OWNER`/`FIN-REFERENCE`), last-write-wins by `updatedAt`, 413 above 200
- Sync handlers for settings, accounts, categories, tags and transactions; `LedgerValidators` checks references before writing so one bad change never fails the batch; each write runs under a savepoint
- `PushServiceIT` (dependency order, resend without duplicates, last change wins, deletions, another user's id, isolated failures, 413)

### Removed

- MVP `/transactions` API, Lombok and MapStruct

## [0.3.0] - 2026-10-16

### Added

- Authentication API (`/api/v1/auth/register`, `login`, `refresh`, `logout`) and `GET /api/v1/me`, as in `openapi.yml`
- `V3__create_identity.sql`: `users` and `refresh_tokens`
- RS256 access tokens (15 min) signed with `JWT_PRIVATE_KEY`; rotating refresh tokens (SHA-256, 180-day sliding expiry) with family revocation on reuse
- BCrypt (cost 12), case-insensitive uniqueness of username and email, same error for unknown user and wrong password
- Login rate limit (5 per minute per IP and identifier) with `429 FIN-RATE-LIMIT` and `Retry-After`
- Daily purge of expired refresh tokens; `CurrentUser` controller parameter

### Changed

- Every route except auth, health, info and API docs requires a bearer token; the MVP `/transactions` API is no longer public
- `JWT_PRIVATE_KEY` and `JWT_PUBLIC_KEY` are required in staging and prod (Render Blueprint updated)
- Spring Boot 4.0.8 -> 4.1.1; Flyway version managed by Spring Boot (12.4.0) instead of a manual pin
- Dependabot groups minor/patch Maven bumps and all Actions bumps; never proposes a new Java major for the Docker image

## [0.2.0] - 2026-10-16

### Added

- Multi-stage `Dockerfile` (Temurin 21 JRE, non-root) and `.dockerignore`
- GitHub Actions CI: `./mvnw -B verify` with JUnit and JaCoCo reports as artifacts, plus a separate OWASP Dependency-Check workflow (fails on CVSS >= 7; weekly and on demand, 60 min limit)
- Render Blueprint (`render.yaml`) for `coffer-server-staging` (`develop`) and `coffer-server` (`main`) with `/actuator/health` checks
- Dependabot for Maven, GitHub Actions and Docker
- Spring profiles `local` (default), `staging` and `prod`
- Module packages `config`, `shared`, `identity`, `ledger`, `sync`; the MVP code moves to `legacy`
- RFC 9457 errors: `ProblemDetailsAdvice`, `ApiException` and `FIN-*` error codes; every error is `application/problem+json`
- `ClockConfig` (injectable UTC clock) and `JacksonConfig` (`BigDecimal` as JSON string, ISO-8601 dates)
- springdoc-openapi at `/v3/api-docs`; Actuator `info` shows the `pom.xml` version (build-info)
- Tests: `ArchitectureTest` (ArchUnit module rules, no `double`/`float` in `ledger`), `ProblemDetailsAdviceTest` and a contract test of `/actuator/health` against `openapi.yml`

### Removed

- `GlobalExceptionHandler` and the `ERR-*` error format, replaced by RFC 9457 problems

### Changed

- A duplicate `localId` returns 409 `FIN-CONFLICT` instead of 500
- MVP transaction amounts are serialized as JSON strings (`"28000.0000"`)
- Database connection configured with a single `DB_URL`; Hikari pool size from `DB_POOL_SIZE` (default 4)
- Hibernate `ddl-auto=validate`, Flyway `clean-disabled`, virtual threads enabled; HTTP port from `PORT` (Render)
- Context test runs against PostgreSQL 16 with Testcontainers, so it no longer needs a local database
- Version set to `0.2.0-SNAPSHOT`
- Spring Boot 4.0.6 -> 4.0.8 to pick up fixed Jackson, PostgreSQL JDBC, Tomcat and Spring Framework versions (CVSS >= 7 reported by Dependency-Check)
- `CLAUDE.md`: sibling repositories referenced by relative path (`../docs/`) instead of an absolute WSL path

## [0.1.0] - 2026-05-09

### Added

- `GET /transactions` endpoint to retrieve all transactions sorted in descending order by date
- `POST /transactions` endpoint to create and persist new transactions
- Health check exposed at `GET /actuator/health` via Spring Boot Actuator
- Persistence in PostgreSQL using Spring Data JPA
- Database migrations managed with Flyway (V1 and V2)
- Automatic mapping between `TransactionDTO` and `Transaction` using MapStruct
- Global exception handling with `GlobalExceptionHandler` and structured error codes (`ERR-300`, `ERR-400`, `ERR-500`)
- Database containerization with Docker Compose (PostgreSQL 16 Alpine)
- Connection configuration via environment variables