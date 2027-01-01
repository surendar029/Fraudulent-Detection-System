# Fraud Detection Service — Postman API Guide

Direct Base URL: **`http://localhost:8084`**  
Gateway Base URL: **`http://localhost:8080`** *(note: `/api/fraud/evaluate` is internal-only and not routed through the gateway)*

## Auth Headers
- **`POST /api/fraud/evaluate`** → header **`X-Service-Key: bankflow-internal-fraud-key-dev`** *(override via `FRAUD_SERVICE_KEY` env var)*
- **All other `/api/fraud/**` routes** → header **`Authorization: Bearer <ADMIN JWT from /api/auth/login>`**

## Endpoints

| # | Method | Path | Auth | Description |
| :- | :- | :- | :- | :- |
| 1 | `POST` | `/api/fraud/evaluate` | `X-Service-Key` | Score a transfer (`ALLOW` / `FLAG` / `BLOCK`), idempotent by `idempotencyKey` |
| 2 | `GET` | `/api/fraud/evaluations/{id}` | `ROLE_ADMIN` | Fetch one evaluation |
| 3 | `GET` | `/api/fraud/evaluations/account/{accountId}` | `ROLE_ADMIN` | List evaluations for sender account |
| 4 | `GET` | `/api/fraud/alerts?status=OPEN` | `ROLE_ADMIN` | List alerts (`OPEN`, `REVIEWING`, `CONFIRMED_FRAUD`, `FALSE_POSITIVE`) |
| 5 | `PATCH` | `/api/fraud/alerts/{alertId}` | `ROLE_ADMIN` | Update alert review status & note |
| 6 | `GET` | `/api/fraud/rules` | `ROLE_ADMIN` | List configured fraud rules |
| 7 | `PATCH` | `/api/fraud/rules/{code}?customerType=NATURAL` | `ROLE_ADMIN` | Tune `enabled`, `thresholdValue`, `windowSeconds`, `riskScore` |
| 8 | `GET` | `/api/fraud/blocklist` | `ROLE_ADMIN` | List IP/CIDR blocklist entries |
| 9 | `POST` | `/api/fraud/blocklist` | `ROLE_ADMIN` | Add gov/internal IP or CIDR advisory |
| 10 | `PATCH` | `/api/fraud/blocklist/{id}/deactivate` | `ROLE_ADMIN` | Deactivate blocklist entry |

## Sample Payloads

### Evaluate Transfer (`POST http://localhost:8084/api/fraud/evaluate`)
```json
{
  "idempotencyKey": "tx-001",
  "customerId": 1,
  "customerType": "NATURAL",
  "userCreatedAt": "2026-11-01T10:00:00Z",
  "fromAccountId": 1,
  "toAccountId": 2,
  "amount": 500.00,
  "currency": "INR",
  "transactionType": "TRANSFER",
  "ipAddress": "103.21.244.10",
  "country": "IN",
  "city": "Chennai",
  "lat": 13.0827,
  "lon": 80.2707
}
```

### Add IP Blocklist Entry (`POST http://localhost:8080/api/fraud/blocklist`)
```json
{
  "ipRange": "198.51.100.0/24",
  "source": "CERT_IN",
  "referenceId": "ADV-2026-412",
  "reason": "Known fraud infrastructure",
  "expiresAt": "2027-06-01T00:00:00Z"
}
```

### Review Alert (`PATCH http://localhost:8080/api/fraud/alerts/1`)
```json
{
  "status": "CONFIRMED_FRAUD",
  "reviewerNote": "Verified unauthorized transaction with customer"
}
```

### Tune Rule (`PATCH http://localhost:8080/api/fraud/rules/HIGH_AMOUNT?customerType=NATURAL`)
```json
{
  "enabled": true,
  "thresholdValue": 40000.00,
  "riskScore": 45
}
```
