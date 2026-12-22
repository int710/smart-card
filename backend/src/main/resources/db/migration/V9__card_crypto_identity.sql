ALTER TABLE card_accounts ADD COLUMN rsa_public_key TEXT;
ALTER TABLE card_accounts ADD COLUMN rsa_fingerprint VARCHAR(64);
ALTER TABLE card_accounts ADD COLUMN crypto_protocol INTEGER;
