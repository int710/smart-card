ALTER TABLE payment_orders
    ADD COLUMN qr_code TEXT,
    ADD COLUMN gateway_error_code INTEGER;
