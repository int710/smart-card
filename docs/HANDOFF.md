# Bàn giao Smart Locker

Cập nhật 29/12/2026. Xem [báo cáo hiện trạng](PROJECT_REPORT.md), [kiến trúc](ARCHITECTURE.md), [hướng dẫn A–Z](HUONG_DAN_SU_DUNG_A_Z.md) và [SePay Sandbox](SEPAY_SANDBOX.md).

Chạy PostgreSQL, cấu hình backend/application-local.properties, build web trước backend và dùng một tiến trình backend ở cổng 7816. Android cấu hình địa chỉ máy chủ truy cập được từ thiết bị. Dữ liệu trên chip là nguồn số dư chính; PostgreSQL lưu snapshot, nhật ký và đơn thanh toán. Bảo toàn khóa và lịch sử migration khi nâng cấp. Giữ cấu hình bí mật ngoài Git.

Thanh toán hiện dùng SePay Sandbox qua form ký và API truy vấn. PAID chưa ghi vào chip; nhận tiền tại kiosk bằng đúng thẻ và PIN. REVIEW cần đối soát nhật ký, không cộng lại bằng tay. Chưa triển khai IPN/webhook, hoàn tiền tự động hoặc tiền thật.
