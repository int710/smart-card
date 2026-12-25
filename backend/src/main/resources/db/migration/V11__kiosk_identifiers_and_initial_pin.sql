-- Giữ nguyên mã cũ; chỉ thẻ cấp mới dùng KIOSK + yyyyMMdd + số thứ tự 7 chữ số.
ALTER TABLE card_accounts ALTER COLUMN card_id TYPE VARCHAR(32);
ALTER TABLE card_accounts ALTER COLUMN chip_id TYPE VARCHAR(64);
ALTER TABLE card_snapshots ALTER COLUMN card_id TYPE VARCHAR(32);
ALTER TABLE card_operations ALTER COLUMN card_id TYPE VARCHAR(32);
ALTER TABLE rentals ALTER COLUMN card_id TYPE VARCHAR(32);
ALTER TABLE payment_orders ALTER COLUMN card_id TYPE VARCHAR(32);
ALTER TABLE card_id_reservations ALTER COLUMN card_id TYPE VARCHAR(32);
ALTER TABLE card_id_reservations ALTER COLUMN chip_id TYPE VARCHAR(64);
ALTER TABLE card_id_reservations ALTER COLUMN date_key TYPE VARCHAR(8);
ALTER TABLE card_accounts ADD COLUMN pin_change_required BOOLEAN;

-- Sequence không hoàn lại số khi giao dịch hủy, tránh tái sử dụng mã đã cấp dở.
CREATE SEQUENCE kiosk_card_serial AS BIGINT MINVALUE 1 MAXVALUE 9999999;
SELECT setval('kiosk_card_serial', GREATEST(COALESCE(MAX(serial_number),0),1),
              COALESCE(MAX(serial_number),0)>0) FROM card_id_reservations;
