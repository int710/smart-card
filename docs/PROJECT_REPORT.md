# Báo cáo hiện trạng Smart Locker

Cập nhật 29/12/2026 theo source hiện tại. Hệ thống gồm Java Card, backend Spring Boot/PCSC, web kiosk/admin và Android.

## Chức năng chính

Hồ sơ có CRUD và tài khoản sinh từ tên; muốn xóa hồ sơ có thẻ phải thu hồi thẻ trước. Admin có thể cấp lại mật khẩu tạm. Thẻ bắt buộc đổi PIN mặc định, xác minh khi kết nối và nhập lại PIN khi thanh toán, nạp tiền hoặc lấy đồ. Phiên kết thúc sau 120 giây không hoạt động. Hồ sơ, ảnh và ví lưu trên chip được bảo vệ theo giao thức AES/RSA của applet; dữ liệu PostgreSQL không tự mã hóa bởi AES trên thẻ.

## Thanh toán SePay Sandbox

Android tạo đơn gắn với tài khoản và thẻ, dùng khóa yêu cầu chống lặp. Backend tạo form có chữ ký, mở trang SePay để mô phỏng thanh toán. Nút Kiểm tra đơn và tác vụ nền gọi API xác thực, kiểm tra mã đơn, trạng thái CAPTURED, giao dịch PAYMENT/APPROVED, VND và đúng số tiền. Chỉ khi đó đơn chuyển PAID; trang quay về không xác nhận thanh toán.

PAID/WAITING là khoản chờ nạp, chưa phải số dư chip. Kiosk yêu cầu đúng thẻ, chủ sở hữu hiện tại và PIN, giữ quyền WAITING → PROCESSING rồi ghi chip. Thành công chuyển CREDITED; chưa rõ kết quả chuyển REVIEW và đối soát với nhật ký TOPUP cùng mã đơn. Không nhận lặp, không nạp bù tự động. Hiện chỉ hỗ trợ Sandbox, chưa có webhook/IPN, API hoàn tiền hay nghiệm thu tiền thật.

## Phân tích cơ sở dữ liệu

![Sơ đồ PostgreSQL do người dùng cung cấp](assets/database/smart_locker_public.png)

| Nhóm bảng | Vai trò |
| --- | --- |
| user_profiles, user_accounts, user_access_tokens | Hồ sơ, tài khoản và phiên đăng nhập; profile_code liên kết chủ sở hữu |
| card_accounts, card_snapshots, card_operations | Đăng ký thẻ, ảnh chụp đồng bộ và nhật ký thao tác; balance trong DB là snapshot |
| lockers, rentals, kiosk_settings | Ngăn tủ, lượt gửi/lấy, giá và cấu hình thời gian |
| payment_orders | Đơn nạp, khóa chống lặp, hai trạng thái thanh toán/ghi chip, mã giao dịch cổng |
| card_id_reservations, card_id_counters, legacy_imports, flyway_schema_history | Giữ mã thẻ, dữ liệu tương thích, nhập dữ liệu và lịch sử migration |

Quan hệ chính: hồ sơ có tối đa một tài khoản (UNIQUE profile_code) và nhiều thẻ, thẻ 1–n lượt thuê/nhật ký/snapshot/đơn nạp, tài khoản 1–n token và đơn. UNIQUE(account_id, request_key) chống tạo đơn lặp; provider_transaction duy nhất chống gắn một giao dịch vào nhiều đơn. Chỉ mục duy nhất có điều kiện bảo vệ mỗi tủ chỉ có một lượt đang mở; ứng dụng giới hạn một thẻ tối đa hai ngăn. Backend kiểm tra sở hữu và chuyển trạng thái khi ghi chip vì không có transaction chung giữa PostgreSQL, cổng và chip.

Ảnh là bản schema người dùng cung cấp. Source sau migration V17 bổ sung provider, checkout_token (UUID duy nhất), provider_transaction dài 64 ký tự; các cột QR/mã lỗi cũ chỉ giữ để bảo toàn dữ liệu. Không sửa migration đã áp dụng. Chi tiết tại [phân tích CSDL](PHAN_TICH_CO_SO_DU_LIEU.md).

## Kiểm chứng và giới hạn

Kiểm thử tự động nằm trong backend/src/test, frontend/tests và app/app/src/test. Các bài PostgreSQL chạy với LOCKER_RUN_DB_TESTS=true trong schema riêng. Kiểm thử mô phỏng cổng và thẻ không thay cho nghiệm thu Android → Sandbox → ghi chip thật. Cần kiểm thử rút thẻ/cắt nguồn, đối soát và quy trình hoàn tiền trước khi vận hành thực tế.
