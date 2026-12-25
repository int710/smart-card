-- Khóa sử dụng tại server khi chip mất/hỏng, không giả vờ đã ghi thu hồi xuống chip.
ALTER TABLE card_accounts ADD COLUMN reported_unusable_at TIMESTAMPTZ;
