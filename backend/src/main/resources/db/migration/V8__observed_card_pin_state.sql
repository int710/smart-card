-- Only actual applet reads populate these fields; legacy SQL failure counters are not authoritative.
ALTER TABLE card_accounts ADD COLUMN pin_tries_remaining INTEGER CHECK (pin_tries_remaining BETWEEN 0 AND 3);
ALTER TABLE card_accounts ADD COLUMN pin_created BOOLEAN;
ALTER TABLE card_accounts ADD COLUMN pin_checked_at TIMESTAMPTZ;
