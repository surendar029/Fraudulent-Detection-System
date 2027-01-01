# Fraudulent Detection System

A real-time, **Zero-Trust fraud detection microservice** built with **Spring Boot 4.2, Java 17, PostgreSQL, and Flyway** — part of the [BankFlow](https://github.com/surendar029/BankFlow) banking platform and runnable standalone.

Its rule design is grounded directly in real late-2026 Indian banking cyber-fraud incidents and regulatory threat-intelligence workflows (CERT-In / I4C / Cyber Police).

---

## Why This Architecture?

| Real-World Incident / Pattern | Root Cause | Defense Implemented Here |
| :--- | :--- | :--- |
| **Bank of Maharashtra** (`Dec 2026`, ₹92.54 Cr, 1,113 tx → 57 banks) | Compromised `MahaPay` portal bypassed maker-checker & OTP; slow pacing (~11.6 tx/hr); no fan-out check; unwatched `FLAG`s | Multi-window velocity (`VELOCITY_1M` + `VELOCITY_1H`), **`BENEFICIARY_FAN_OUT`** (distinct new recipients / 24h), **`DAILY_LIMIT`**, and an **automatic circuit breaker** (`≥ 3 FLAG`s or `≥ 2 BLOCK`s in 60m → `BLOCK`) |
| **Jio Payments Bank** (`Dec 2026`, ₹3.63 Cr, 111 IMPS tx in 17 min) | Compromised 3rd-party vendor pushed rapid automated transfers | **`VELOCITY_1M`**, **`/api/fraud/evaluate`** protected by constant-time **`X-Service-Key`** (`MessageDigest.isEqual`), kept internal-only behind API Gateway |
| **Central Bank of India** (`Oct 2026`, ₹13.97 Cr, 187 SFMS transfers) | Trusted backend messaging interface abuse | Immutable **`fraud_evaluations`** audit log recording score, decision, reasons, IP, location, and `user_created_at` |
| **Gov Threat Intel (CERT-In / I4C / Cyber Police)** | Known malicious IPs / subnets circulated before or during attacks | Separate **`ip_blocklist`** supporting exact IPs **and** CIDR subnets (`inet <<= inet`), backed by a **partial GiST (`inet_ops`) index** (`WHERE active = TRUE`), `source`, `reference_id`, `active`, and `expires_at` |
| **New-Account / Mule Abuse** | Brand-new users have zero trusted history | Signed `userCreatedAt` JWT claim drives stricter **probation limits** (`NEW_ACCOUNT_HIGH_AMOUNT > ₹10,000` when `tx_count < 5` or `age < 7 days`) instead of giving new accounts a free pass |

---

## Evaluation Pipeline (2-Stage, Thread-Safe)

```text
1. pg_advisory_xact_lock(customerId)   -> serializes same-customer requests (race-free velocity & baseline)
2. Idempotency check                   -> returns saved evaluation on retry (no double-counting)
3. Stage 1 — Hard Pre-Checks           -> IP/CIDR blocklist match OR circuit breaker cooldown
                                          => instant BLOCK (score 100) + open fraud_alert
4. Stage 2 — Pure FraudRuleEngine      -> zero DB calls; scores 11 NATURAL rules (capped 0–100)
                                          => ALLOW (0–39) | FLAG (40–69) | BLOCK (70–100)
5. Persist & React
   ├─ FLAG / BLOCK -> open fraud_alerts row (OPEN) for analyst review
   └─ ALLOW        -> update user_risk_profiles (anti-poisoning)
```

---

## Seeded Default Rules (`V2__rules_profiles_alerts.sql`)

| Rule Code | Default Trigger | Score | What It Catches |
| :--- | :--- | :---: | :--- |
| `NEW_ACCOUNT_HIGH_AMOUNT` | `> ₹10,000` (`tx_count < 5` or age `< 7d`) | `+40` | New-account / mule probation drain |
| `HIGH_AMOUNT` | `> ₹50,000` | `+40` | Large single transfer |
| `VELOCITY_1M` | `≥ 3` transfers in `60s` | `+40` | Rapid bot burst |
| `VELOCITY_1H` | `≥ 10` transfers in `1h` | `+40` | Low-and-slow pacing |
| `DAILY_LIMIT` | `> ₹1,00,000` in `24h` | `+40` | Smurfing below single limits |
| `BENEFICIARY_FAN_OUT` | `≥ 5` distinct *new* recipients in `24h` | `+45` | Multi-account spray |
| `NEW_RECIPIENT` | First transfer to recipient | `+15` | Unseen counterparty |
| `AMOUNT_ANOMALY` | `> 3×` user average (`≥ ₹5,000`, after warm-up) | `+35` | Personal spend spike |
| `NEW_IP` | Unseen IP (after warm-up) | `+15` | New network |
| `NEW_LOCATION` | Unseen city (`+20`) / country (`+35`) (after warm-up) | `+20/+35` | Remote takeover / location jump |
| `IMPOSSIBLE_TRAVEL` | `> 900 km/h` from last allowed coordinates (Haversine) | `+50` | Impossible jump / VPN hijack |

---

## Key Design Decisions
- **Pure `FraudRuleEngine`** ([FraudRuleEngine.java](src/main/java/com/bankflow/fraud/engine/FraudRuleEngine.java)): zero repository dependencies; receives an immutable `EvaluationContext` record loaded by `FraudEvaluationServiceImpl` — stateless, thread-safe, and unit-tested without mocks.
- **Anti-poisoning baseline:** `user_risk_profiles` (running `avg_amount`, `tx_count`, last IP/location/coords) is updated **only on `ALLOW`**.
- **`pg_advisory_xact_lock(:customerId)`:** prevents parallel requests from bypassing velocity or daily limits, works even before a profile row exists, and avoids Java `synchronized`.
- **Lean 5-table schema** (`ip_blocklist`, `fraud_evaluations`, `fraud_rules`, `user_risk_profiles`, `fraud_alerts`) managed via Flyway (`spring-boot-starter-flyway`, required in Spring Boot 4.2) with `ddl-auto: validate`.
- **Partial GiST index** (`USING gist ((CAST(ip_range AS inet)) inet_ops) WHERE active = TRUE`) for fast CIDR subnet containment lookups.
- **Zero-Trust Auth** ([SecurityConfig.java](src/main/java/com/bankflow/fraud/security/SecurityConfig.java)): `POST /api/fraud/evaluate` requires `X-Service-Key`; all analyst/admin endpoints require a signed JWT with `ROLE_ADMIN`.

---

## API Overview
See [POSTMAN_API.md](POSTMAN_API.md) for full sample payloads and headers.

| Method | Path | Auth | Purpose |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/fraud/evaluate` | `X-Service-Key` | Score a transfer (`ALLOW` / `FLAG` / `BLOCK`) |
| `GET` | `/api/fraud/evaluations/{id}` | `ROLE_ADMIN` | Fetch one evaluation |
| `GET` | `/api/fraud/evaluations/account/{accountId}` | `ROLE_ADMIN` | Evaluation history for an account |
| `GET` / `PATCH` | `/api/fraud/alerts`, `/api/fraud/alerts/{id}` | `ROLE_ADMIN` | List & review alerts (`CONFIRMED_FRAUD` / `FALSE_POSITIVE`) |
| `GET` / `PATCH` | `/api/fraud/rules`, `/api/fraud/rules/{code}` | `ROLE_ADMIN` | List & tune rules live without restart |
| `GET` / `POST` / `PATCH` | `/api/fraud/blocklist`, `/{id}/deactivate` | `ROLE_ADMIN` | Manage gov/internal IP & CIDR advisories |

---

## Run Locally & Test
Requires **JDK 17** and **PostgreSQL** (`fraud_db`):

```powershell
# Run unit tests (13/13 — FraudRuleEngineTest, FraudEvaluationServiceTest, HardPreCheckServiceTest)
.\mvnw.cmd test

# Start service on port 8084 (Flyway V1 + V2 run automatically)
.\mvnw.cmd spring-boot:run
```

> **Note:** Override `JWT_SECRET` and `FRAUD_SERVICE_KEY` with environment variables in any deployed environment — fallback values in `application.yml` are for local demo testing only.

## Roadmap (Phase 2)
- `LEGAL` (organization) rules & `HOLD` state with cryptographic dual-approval maker-checker
- `account_watchlist` (known mule accounts) & device fingerprint / GeoIP lookup
- Async event streaming (Kafka) + ML anomaly scoring trained on `fraud_alerts` feedback labels
