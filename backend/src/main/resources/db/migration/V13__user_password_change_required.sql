-- Tài khoản cũ giữ nguyên; tài khoản tự sinh mới phải đổi mật khẩu trước khi dùng.
ALTER TABLE user_accounts ADD COLUMN password_change_required BOOLEAN NOT NULL DEFAULT FALSE;
