DROP INDEX IF EXISTS ux_rentals_open_card;

CREATE INDEX IF NOT EXISTS ix_rentals_open_card
    ON rentals(card_id)
    WHERE status IN ('PAYMENT_PENDING', 'ACTIVE', 'RETRIEVAL_PENDING');
