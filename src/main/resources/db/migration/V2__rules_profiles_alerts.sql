-- Partial GiST index for fast CIDR containment lookups (active entries only)
CREATE INDEX idx_ip_blocklist_ip_range_gist
    ON ip_blocklist
    USING gist ((CAST(ip_range AS inet)) inet_ops)
    WHERE active = TRUE;

CREATE TABLE fraud_rules (
    id              BIGSERIAL PRIMARY KEY,
    code            VARCHAR(50)    NOT NULL,
    customer_type   VARCHAR(20)    NOT NULL DEFAULT 'NATURAL',
    enabled         BOOLEAN        NOT NULL DEFAULT TRUE,
    threshold_value NUMERIC(19, 2) NOT NULL,
    window_seconds  INTEGER        NOT NULL DEFAULT 0,
    risk_score      INTEGER        NOT NULL,
    description     VARCHAR(255)   NOT NULL,
    updated_at      TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_fraud_rules_code_type UNIQUE (code, customer_type)
);

CREATE TABLE user_risk_profiles (
    customer_id  BIGINT           PRIMARY KEY,
    tx_count     INTEGER          NOT NULL DEFAULT 0,
    avg_amount   NUMERIC(19, 2)   NOT NULL DEFAULT 0.00,
    last_ip      VARCHAR(45),
    last_country VARCHAR(100),
    last_city    VARCHAR(100),
    last_lat     DOUBLE PRECISION,
    last_lon     DOUBLE PRECISION,
    last_seen_at TIMESTAMPTZ,
    updated_at   TIMESTAMPTZ      NOT NULL DEFAULT NOW()
);

CREATE TABLE fraud_alerts (
    id            BIGSERIAL PRIMARY KEY,
    evaluation_id BIGINT       NOT NULL UNIQUE REFERENCES fraud_evaluations (id) ON DELETE CASCADE,
    status        VARCHAR(20)  NOT NULL DEFAULT 'OPEN',
    reviewer_note VARCHAR(500),
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    resolved_at   TIMESTAMPTZ
);

CREATE INDEX idx_fraud_alerts_status ON fraud_alerts (status);

CREATE INDEX idx_fraud_eval_from_time
    ON fraud_evaluations (from_account_id, transaction_type, evaluated_at);

CREATE INDEX idx_fraud_eval_pair
    ON fraud_evaluations (from_account_id, to_account_id, transaction_type, decision);

-- Lean V1 rules for NATURAL (individual) accounts
INSERT INTO fraud_rules (code, customer_type, enabled, threshold_value, window_seconds, risk_score, description)
VALUES
    ('NEW_ACCOUNT_HIGH_AMOUNT', 'NATURAL', TRUE,  10000.00,     0, 40, 'Probation limit: transfer exceeds 10,000 INR for new account'),
    ('HIGH_AMOUNT',             'NATURAL', TRUE,  50000.00,     0, 40, 'Single transfer exceeds 50,000 INR'),
    ('VELOCITY_1M',             'NATURAL', TRUE,      3.00,    60, 40, '3 or more transfers within 60 seconds'),
    ('VELOCITY_1H',             'NATURAL', TRUE,     10.00,  3600, 40, '10 or more transfers within 1 hour'),
    ('DAILY_LIMIT',             'NATURAL', TRUE, 100000.00, 86400, 40, '24-hour outgoing transfers exceed 100,000 INR'),
    ('BENEFICIARY_FAN_OUT',     'NATURAL', TRUE,      5.00, 86400, 45, '5 or more distinct new recipients within 24 hours'),
    ('NEW_RECIPIENT',           'NATURAL', TRUE,      0.00,     0, 15, 'First transfer to this recipient'),
    ('AMOUNT_ANOMALY',          'NATURAL', TRUE,      3.00,     0, 35, 'Amount exceeds 3x user average (min 5,000 INR, after warm-up)'),
    ('NEW_IP',                  'NATURAL', TRUE,      0.00,     0, 15, 'IP never allowed before for this customer (after warm-up)'),
    ('NEW_LOCATION',            'NATURAL', TRUE,      0.00,     0, 20, 'Unseen city (+20) or country (+35) (after warm-up)'),
    ('IMPOSSIBLE_TRAVEL',       'NATURAL', TRUE,    900.00,     0, 50, 'Travel speed exceeds 900 km/h from last allowed location');
