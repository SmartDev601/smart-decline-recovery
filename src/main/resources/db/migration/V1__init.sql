CREATE TABLE transactions (
    id                      UUID PRIMARY KEY,
    merchant_id             VARCHAR(64)  NOT NULL,
    amount                  NUMERIC(12, 2) NOT NULL,
    currency                CHAR(3)      NOT NULL,
    country                 VARCHAR(8)   NOT NULL,
    acquirer                VARCHAR(32)  NOT NULL,
    payment_method          VARCHAR(16)  NOT NULL,
    status                  VARCHAR(16)  NOT NULL,
    decline_code            VARCHAR(64),
    retry_attempt           INTEGER      NOT NULL DEFAULT 0,
    original_transaction_id UUID,
    idempotency_key         VARCHAR(128) NOT NULL,
    occurred_at             TIMESTAMPTZ  NOT NULL,
    created_at              TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_transactions_idempotency UNIQUE (idempotency_key),
    CONSTRAINT chk_transactions_amount CHECK (amount > 0),
    CONSTRAINT chk_transactions_retry_attempt CHECK (retry_attempt >= 0)
);

CREATE INDEX idx_transactions_country ON transactions (country);
CREATE INDEX idx_transactions_acquirer ON transactions (acquirer);
CREATE INDEX idx_transactions_status ON transactions (status);
CREATE INDEX idx_transactions_decline_code ON transactions (decline_code);
CREATE INDEX idx_transactions_occurred_at ON transactions (occurred_at);
CREATE INDEX idx_transactions_original_id ON transactions (original_transaction_id);

CREATE TABLE retry_recommendations (
    id                      UUID PRIMARY KEY,
    transaction_id          UUID         NOT NULL,
    classification          VARCHAR(32)  NOT NULL,
    priority                VARCHAR(16)  NOT NULL,
    should_retry            BOOLEAN      NOT NULL,
    timing                  VARCHAR(32)  NOT NULL,
    routing                 VARCHAR(32)  NOT NULL,
    recommended_acquirer    VARCHAR(32),
    max_attempts            INTEGER      NOT NULL,
    retry_limit_exceeded    BOOLEAN      NOT NULL,
    scheduled_at            TIMESTAMPTZ,
    created_at              TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_retry_recommendations_tx UNIQUE (transaction_id),
    CONSTRAINT fk_retry_recommendations_tx
        FOREIGN KEY (transaction_id) REFERENCES transactions (id)
);

CREATE INDEX idx_retry_recommendations_timing
    ON retry_recommendations (timing)
    WHERE should_retry = TRUE;
