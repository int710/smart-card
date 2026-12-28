-- Preserve applied migrations and financial history; normalize journal references.
UPDATE card_operations SET details='TOPUP:'||substring(details FROM 9)
WHERE details LIKE 'ZALOPAY:%';
UPDATE payment_orders SET provider='LEGACY' WHERE provider='ZALOPAY';
ALTER TABLE payment_orders ALTER COLUMN provider SET DEFAULT 'SEPAY';
