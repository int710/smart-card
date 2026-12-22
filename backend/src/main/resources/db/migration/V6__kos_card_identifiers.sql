ALTER TABLE card_accounts ADD COLUMN chip_id VARCHAR(16);
UPDATE card_accounts SET chip_id=card_id WHERE card_id ~ '^[0-9A-F]{16}$' AND card_id <> '0000000000000000';
CREATE UNIQUE INDEX uq_card_chip_id ON card_accounts(chip_id) WHERE chip_id IS NOT NULL;

CREATE TABLE card_id_counters (
    date_key VARCHAR(6) PRIMARY KEY CHECK(date_key ~ '^[0-9]{6}$'),
    last_value INTEGER NOT NULL CHECK(last_value BETWEEN 0 AND 9999999)
);
-- This ledger is never deleted when a card is revoked/hidden. Reserved IDs cannot be reused.
CREATE TABLE card_id_reservations (
    card_id VARCHAR(16) PRIMARY KEY,
    chip_id VARCHAR(16) UNIQUE,
    date_key VARCHAR(6),
    serial_number INTEGER,
    reserved_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(date_key,serial_number)
);
INSERT INTO card_id_reservations(card_id,chip_id,date_key,serial_number)
SELECT card_id,chip_id,
    CASE WHEN card_id ~ '^KOS[0-9]{13}$' THEN substring(card_id FROM 4 FOR 6) END,
    CASE WHEN card_id ~ '^KOS[0-9]{13}$' THEN substring(card_id FROM 10 FOR 7)::INTEGER END
FROM card_accounts;
INSERT INTO card_id_counters(date_key,last_value)
SELECT date_key,MAX(serial_number) FROM card_id_reservations WHERE date_key IS NOT NULL GROUP BY date_key;
