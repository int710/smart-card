CREATE TABLE payment_orders (
    id VARCHAR(40) PRIMARY KEY,
    account_id UUID NOT NULL REFERENCES user_accounts(id),
    card_id VARCHAR(16) NOT NULL REFERENCES card_accounts(card_id),
    request_key UUID NOT NULL,
    amount BIGINT NOT NULL CHECK (amount BETWEEN 1000 AND 5000000),
    payment_status VARCHAR(16) NOT NULL DEFAULT 'PENDING'
        CHECK (payment_status IN ('PENDING', 'PAID', 'FAILED')),
    credit_status VARCHAR(16) NOT NULL DEFAULT 'WAITING'
        CHECK (credit_status IN ('WAITING', 'PROCESSING', 'CREDITED', 'REVIEW')),
    order_url TEXT,
    provider_transaction VARCHAR(32) UNIQUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    paid_at TIMESTAMPTZ,
    credited_at TIMESTAMPTZ,
    checked_at TIMESTAMPTZ,
    UNIQUE (account_id, request_key),
    CHECK (credit_status='WAITING' OR payment_status='PAID'),
    CHECK (payment_status<>'PAID' OR provider_transaction IS NOT NULL)
);
CREATE INDEX ix_payment_orders_account ON payment_orders(account_id, created_at DESC);
CREATE INDEX ix_payment_orders_card ON payment_orders(card_id, created_at DESC);
