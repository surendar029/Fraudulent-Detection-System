CREATE TABLE ip_blocklist (
    id           BIGSERIAL PRIMARY KEY,
    ip_range     VARCHAR(50)  NOT NULL,
    source       VARCHAR(50)  NOT NULL,
    reference_id VARCHAR(100),
    reason       VARCHAR(255) NOT NULL,
    active       BOOLEAN      NOT NULL DEFAULT TRUE,
    expires_at   TIMESTAMPTZ,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_ip_blocklist_active ON ip_blocklist (active, expires_at);

CREATE TABLE fraud_evaluations (
    id              BIGSERIAL PRIMARY KEY,
    idempotency_key VARCHAR(100)   NOT NULL UNIQUE,
    customer_id     BIGINT         NOT NULL,
    customer_type   VARCHAR(20)    NOT NULL DEFAULT 'NATURAL',
    user_created_at TIMESTAMPTZ,
    from_account_id BIGINT         NOT NULL,
    to_account_id   BIGINT         NOT NULL,
    amount          NUMERIC(19, 2) NOT NULL,
    currency        VARCHAR(3)     NOT NULL DEFAULT 'INR',
    transaction_type VARCHAR(20)   NOT NULL,
    ip_address      VARCHAR(45),
    country         VARCHAR(100),
    city            VARCHAR(100),
    lat             DOUBLE PRECISION,
    lon             DOUBLE PRECISION,
    risk_score      INTEGER        NOT NULL,
    decision        VARCHAR(20)    NOT NULL,
    reasons         TEXT,
    evaluated_at    TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_fraud_eval_circuit_breaker
    ON fraud_evaluations (from_account_id, decision, evaluated_at);

CREATE INDEX idx_fraud_eval_customer_ip
    ON fraud_evaluations (customer_id, ip_address, decision);

CREATE INDEX idx_fraud_eval_customer_location
    ON fraud_evaluations (customer_id, country, city, decision);
