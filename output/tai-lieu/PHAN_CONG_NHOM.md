# Phân công công việc nhóm Smart Locker

Phân công cho 4 thành viên; Bùi Thanh Quân làm nhóm trưởng và phụ trách nhiều phần việc chính hơn. Thứ tự khối lượng: Quân > Pháo > Phúc > Hoàng Phong (40% > 25% > 20% > 15%). Tỷ trọng dưới đây là khối lượng được giao, không phải xác nhận phần việc đã hoàn thành hoặc điểm đánh giá.

| Thành viên | Vai trò và tỷ trọng | Công việc chính |
|---|---|---|
| **Bùi Thanh Quân – CT070242** | **Nhóm trưởng – 40%** | Phân tích yêu cầu, thiết kế kiến trúc và phân công; phụ trách backend/API, tích hợp PC/SC, PostgreSQL và khởi tạo DB; tài khoản, phân quyền và ZaloPay phía server. Tích hợp các phần, rà soát code, tổ chức kiểm thử toàn luồng, tổng hợp báo cáo và điều phối demo. |
| **Vũ Bá Pháo – CT070238** | **Java Card – 25%** | Phát triển applet: cấp thẻ, PIN/đổi PIN/khóa và phục hồi; lưu trữ dữ liệu bằng AES, xác thực RSA, hồ sơ/ảnh và ví trên chip. Build CAP, kiểm thử APDU/JCardSim; viết phần applet và bảo mật trong báo cáo. |
| **Hoàng Bảo Phúc – CT070240** | **Android – 20%** | Phát triển app Android: cấu hình máy chủ, đăng nhập và bắt buộc đổi mật khẩu lần đầu, thẻ, số dư đồng bộ và lịch sử; tạo/mở/kiểm tra đơn ZaloPay. Kiểm thử app và kết nối backend, build APK; viết hướng dẫn cài đặt và phần Android trong báo cáo. |
| **Hoàng Phong – CT070239** | **Web kiosk và quản trị – 15%** | Phát triển giao diện kiosk/admin; tạo hồ sơ và bàn giao tài khoản tự sinh, kiểm tra đầu vào, thông tin thẻ, ví, thuê/trả tủ và nhận khoản nạp chờ. Tích hợp API với Quân, kiểm thử giao diện; chuẩn bị sơ đồ luồng web và ảnh minh họa báo cáo. |

## Cách phối hợp

1. Quân thống nhất API, cấu trúc dữ liệu và tiêu chí nghiệm thu trước khi tích hợp.
2. Pháo bàn giao giao thức APDU và CAP; phối hợp với Quân kiểm tra thẻ qua PC/SC.
3. Phúc phụ trách Android, Hoàng Phong phụ trách web; cả hai bám API đã thống nhất và phối hợp với Quân xử lý lỗi tích hợp.
4. Mỗi người tự kiểm thử phần được giao, viết nội dung báo cáo và chuẩn bị demo phần đó; Quân rà soát, ghép báo cáo và dẫn demo toàn hệ thống.

Điểm đánh giá để nhóm và giảng viên xác nhận sau; không tự quy đổi tỷ trọng phân công thành điểm.
