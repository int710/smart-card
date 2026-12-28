ALTER TABLE payment_orders ADD COLUMN provider VARCHAR(16) NOT NULL DEFAULT 'ZALOPAY', ADD COLUMN checkout_token UUID UNIQUE;
ALTER TABLE payment_orders ALTER COLUMN provider_transaction TYPE VARCHAR(64);
