-- Preserve issuance-time hometown for existing archive signatures.
-- Mutable card hometown is independent of the linked account profile.
ALTER TABLE card_accounts ADD COLUMN issued_hometown VARCHAR(64);
UPDATE card_accounts SET issued_hometown = que_quan;
-- Obsolete columns are retained as historical data; no active code reads/writes them.
