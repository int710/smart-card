-- Keep issued identity and payment foreign keys intact when a profile is deleted.
ALTER TABLE user_profiles ADD COLUMN deleted_at TIMESTAMPTZ;
