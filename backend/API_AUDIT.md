# Rà soát chức năng và API quản trị

> Cập nhật chính sách mới: chỉ quê quán, điện thoại, email được sửa khi quét thẻ và xác minh PIN; địa chỉ/liên hệ khẩn cấp đã bỏ. Form sửa chuyển về tab Thông tin thẻ tại trạm, tài khoản chỉ xem bản đồng bộ. PUT /api/profile dùng chính sách ba field và PIN. Applet giao thức 3, migration V7, 35 kiểm thử đạt. Các phần mô tả lần rà trước bên dưới là lịch sử; quy tắc hiện hành ở [USER_CARD_FLOW.md](USER_CARD_FLOW.md).

Phạm vi: đối chiếu source controller trong smart-locker-pcsc.zip, chức năng quản trị thẻ trước khi thay luồng, frontend hiện tại, service backend và lệnh applet. Thực hiện trên phiên bản sau khi khôi phục mã KOS. API dành riêng cho ứng dụng Android nằm ngoài phạm vi theo yêu cầu; các API tài khoản đang phục vụ web vẫn giữ nguyên.

## Kết luận

29 đường dẫn API của 4 controller có trong bản ZIP vẫn tồn tại. Hiện có 52 tổ hợp method/path API (kể cả alias tương thích). Không đồng nghĩa mọi hành vi cũ giữ nguyên: các thay đổi có chủ đích được ghi riêng bên dưới.

| Controller gốc | API trong ZIP | API hiện tại | Mất đường dẫn cũ |
| --- | ---: | ---: | --- |
| AdminController | 7 | 7 | Không |
| SmartCardController | 14 | 15 | Không |
| KioskController | 5 | 5 | Không |
| AdminAuthController | 3 | 3 | Không |

ZIP không chứa module VirtualCardController/VirtualCardAdminPanel; nhóm quản trị thẻ được đối chiếu thêm với source và các chức năng trước khi đổi luồng trong phiên làm việc này.

## Ma trận chức năng

| Nhóm chức năng | Giao diện/API | Kết quả |
| --- | --- | --- |
| Đăng nhập, kiểm tra phiên, đăng xuất admin | /api/admin/auth/* | Đủ; mutation yêu cầu CSRF |
| Tổng quan, công suất tủ, dữ liệu thống kê | /api/admin/summary, /api/admin/lockers | Đủ |
| Cỡ tủ, biểu phí, kiểm tra số tiền | PUT /api/admin/lockers/{id} | Đủ; báo thay đổi chưa lưu |
| Lịch sử thuê, lọc trạng thái/thẻ/tủ, phân trang | GET /api/admin/rentals | Đủ |
| Kho lưu trữ thẻ, tìm kiếm, hồ sơ/ảnh, nhật ký, snapshot, phân trang | GET /api/admin/cards và /{id} | Đủ |
| Đồng bộ thẻ tại trạm bằng PIN | POST /api/admin/cards/sync-connected | Đủ; đã bổ sung đọc cả thông tin liên hệ từ applet |
| Tạo định danh và cấp phát thẻ | Hồ sơ → tài khoản → POST /api/admin/profiles/{code}/issue-card | Đủ theo luồng mới; mã KOS, ghi thật xuống chip, tiếp tục khi cấp dở |
| Cấp phát qua API cũ theo cardId | POST /api/admin/virtual-cards/{cardId}/issue | Chỉ tiếp tục đúng cardId đang cấp dở; không chuyển sang ID khác |
| Danh sách thẻ, lọc trạng thái, tìm kiếm, chi tiết và sao chép | /api/admin/virtual-cards, /api/admin/cards/{id} | Đủ |
| Mã kích hoạt và kích hoạt PIN | Admin xem/sao chép mã; POST /api/user/cards/{id}/activate | Đủ; owner + đúng chip + OTP được xác minh trên applet |
| Kiểm tra hồ sơ | action=verify-integrity | Đủ; kiểm tra chữ ký bản lưu, không tuyên bố xác thực mật mã trực tiếp chip |
| Khóa/mở khóa | action=lock/unlock | Đủ trên applet có khóa quản trị |
| Đặt lại PIN | action=reset-pin | Đủ trên applet mới; giữ số dư/định danh, sinh OTP mới |
| Thu hồi/khôi phục | action=revoke/restore | Đủ; không thu hồi khi còn lượt thuê; không khôi phục trùng thẻ mới của cùng hồ sơ |
| Xóa/hiện lại | action=delete/unarchive | Đủ dưới dạng xóa mềm; giữ lịch sử, mã KOS không tái sử dụng |
| Chẩn đoán ID/firmware/trạng thái trên thẻ và database | POST /api/admin/cards/diagnose-reader | Có; đọc được cả thẻ đang bị chặn, không tự cấp quyền |
| Sửa thông tin liên hệ user | PUT /api/user/cards/{id}/extended; alias /api/virtual-cards/{id}/extended | Form từng bị thiếu, đã khôi phục; PIN, đúng owner/chip, ghi rồi đọc lại applet |
| Đồng bộ thẻ của tài khoản user | POST /api/user/cards/{id}/sync | Đã nối đầy đủ; PIN, đúng owner/chip, đồng bộ hồ sơ/liên hệ/số dư |
| Ảnh chủ thẻ | PUT /api/profile, trường anh | Còn; xác thực PIN tại trạm, định danh gốc giữ khóa |
| Đầu đọc, PIN, ví, thuê/lấy đồ | Các API trạm cũ | Còn; giao dịch tiền và PIN do applet quyết định |
| Tăng giờ và đặt lại mô phỏng | /api/admin/kiosk/clock/reset; alias /api/kiosk/clock/reset | Đủ trong mục Mô phỏng hệ thống; đã sửa cả alias cũ để yêu cầu admin + CSRF |

## Các thiếu sót đã sửa trong lần rà này

1. API cập nhật liên hệ có nhưng form user đã bị bỏ. Đã khôi phục form và alias cùng namespace /api/user.
2. Đồng bộ hồ sơ chỉ đọc định danh/ảnh/số dư, chưa đọc INS 15 cho liên hệ. Đã bổ sung đọc 4 trường và lưu lại giá trị thực từ chip, không chỉ tin payload gửi lên. Phiên PIN được đóng sau cập nhật.
3. Hai API mô phỏng công khai chưa có quyền admin. Đã bảo vệ cả đường dẫn cũ, thêm đường dẫn /api/admin và chuyển nút thao tác vào trang quản trị.
4. API cấp thẻ cũ có thể tìm thẻ khác đang cấp dở cùng hồ sơ khi URL chứa ID đã cấp/thu hồi. Đã chặn hành vi này.
5. Cờ supportsManagement trước đây chỉ kiểm tra có khóa dự kiến trong DB. Giờ yêu cầu đã có revision cấp phát và không đang PERSONALIZING.
6. Lỗi session/CSRF trả JSON thống nhất ok=false/error; tham số phân trang user không hợp lệ trả 400 thay vì tự ép về giá trị khác.

## Khác biệt có chủ đích và giới hạn

- POST /api/admin/virtual-cards/pre-personalize giữ lại để trả 400 có hướng dẫn chuyển luồng. Không tạo thẻ ảo chỉ trong DB nữa; nghiệp vụ khởi tạo/cấp phát vẫn có trong luồng hồ sơ/tài khoản.
- Định danh gốc trên chip đã cấp là read-only. User vẫn sửa thông tin liên hệ và ảnh theo quyền PIN; không đổi maND/họ tên/ngày sinh/quê quán trực tiếp.
- Xóa là xóa mềm sau thu hồi, không xóa vĩnh viễn sổ giao dịch.
- Thẻ/applet cũ không có khóa quản trị không được quảng cáo là hỗ trợ reset PIN/khôi phục từ xa; phải cấp bằng firmware mới.
- Ứng dụng Android và API dành riêng cho Android để làm sau, không triển khai trong lần rà này. API tài khoản hiện có phục vụ web được giữ lại. Chưa có chức năng đổi/reset mật khẩu tài khoản hoặc khóa tài khoản bằng admin UI (không có trong baseline cũ).
- Một backend dùng một phiên PC/SC đang hoạt động. PIN validation tại trạm vẫn gắn với phiên đọc thẻ chung; đây không phải thiết kế đa trạm/đa người dùng mạng đã cô lập hoàn toàn. API tài khoản user kiểm tra owner, bearer token và PIN riêng cho thao tác lên thẻ.
- Chưa có secure messaging trên đường PC/SC. Chữ ký HMAC bản lưu không thay thế xác thực chip/secure channel.

## Kiểm chứng

Đã chạy 30 kiểm thử backend/API: 30 đạt, không lỗi, không bỏ qua. Frontend build thành công. Bộ kiểm thử backend/API sử dụng schema PostgreSQL locker_it_* riêng và tự dọn sau kiểm thử. CardChannel được giả lập trong unit test; không thử nạp/trừ tiền thật trên thẻ của người dùng khi rà API.

Kiểm thử bao gồm: 14 loại mutation admin (kể cả 2 alias mô phỏng cũ) bị chặn khi không có phiên/thiếu hoặc sai CSRF; các GET admin không đăng nhập; cấu hình tủ và dữ liệu lỗi; alias cũ; lọc/phân trang; owner contact/sync và từ chối owner khác; API cũ không cấp nhầm ID; đọc/ghi lại liên hệ và đóng phiên PIN; KOS đồng thời; lock/unlock/reset/revoke/restore và xóa mềm giữ lịch sử.

## Danh mục method/path hiện tại

| Method | Đường dẫn | Quyền chính |
| --- | --- | --- |
| POST | `/api/admin/auth/login` | Mật khẩu admin / trạng thái phiên |
| POST | `/api/admin/auth/logout` | Phiên admin + CSRF |
| GET | `/api/admin/auth/session` | Mật khẩu admin / trạng thái phiên |
| GET | `/api/admin/cards` | Phiên admin |
| POST | `/api/admin/cards/diagnose-reader` | Phiên admin + CSRF |
| POST | `/api/admin/cards/sync-connected` | Phiên admin + CSRF |
| GET | `/api/admin/cards/{cardId}` | Phiên admin |
| POST | `/api/admin/kiosk/clock` | Phiên admin + CSRF |
| POST | `/api/admin/kiosk/reset` | Phiên admin + CSRF |
| GET | `/api/admin/lockers` | Phiên admin |
| PUT | `/api/admin/lockers/{id}` | Phiên admin + CSRF |
| GET | `/api/admin/profiles` | Phiên admin |
| POST | `/api/admin/profiles` | Phiên admin + CSRF |
| POST | `/api/admin/profiles/{code}/account` | Phiên admin + CSRF |
| POST | `/api/admin/profiles/{code}/issue-card` | Phiên admin + CSRF |
| GET | `/api/admin/rentals` | Phiên admin |
| GET | `/api/admin/summary` | Phiên admin |
| GET | `/api/admin/virtual-cards` | Phiên admin |
| POST | `/api/admin/virtual-cards/pre-personalize` | Phiên admin + CSRF |
| POST | `/api/admin/virtual-cards/{cardId}/action` | Phiên admin + CSRF |
| POST | `/api/admin/virtual-cards/{cardId}/issue` | Phiên admin + CSRF |
| GET | `/api/kiosk` | Giao diện trạm; không yêu cầu tài khoản |
| POST | `/api/kiosk/clock` | Phiên admin + CSRF |
| POST | `/api/kiosk/rent` | Thẻ đã cấp; PIN/OTP tùy thao tác |
| POST | `/api/kiosk/reset` | Phiên admin + CSRF |
| POST | `/api/kiosk/retrieve` | Thẻ đã cấp; PIN/OTP tùy thao tác |
| POST | `/api/pin/change` | Thẻ đã cấp; PIN/OTP tùy thao tác |
| POST | `/api/pin/create` | Thẻ đã cấp; PIN/OTP tùy thao tác |
| POST | `/api/pin/logout` | Thẻ đã cấp; PIN/OTP tùy thao tác |
| GET | `/api/pin/state` | Thẻ đã cấp; PIN/OTP tùy thao tác |
| POST | `/api/pin/verify` | Thẻ đã cấp; PIN/OTP tùy thao tác |
| GET | `/api/profile` | Thẻ đã cấp; PIN/OTP tùy thao tác |
| PUT | `/api/profile` | Thẻ đã cấp; PIN/OTP tùy thao tác |
| POST | `/api/reader/connect` | Giao diện trạm; không yêu cầu tài khoản |
| POST | `/api/reader/disconnect` | Giao diện trạm; không yêu cầu tài khoản |
| GET | `/api/readers` | Giao diện trạm; không yêu cầu tài khoản |
| GET | `/api/status` | Giao diện trạm; không yêu cầu tài khoản |
| POST | `/api/user/auth/login` | Mật khẩu / Bearer tùy thao tác |
| POST | `/api/user/auth/logout` | Mật khẩu / Bearer tùy thao tác |
| GET | `/api/user/auth/session` | Mật khẩu / Bearer tùy thao tác |
| GET | `/api/user/cards` | Bearer user; kiểm tra owner khi truy cập từng thẻ |
| POST | `/api/user/cards/{cardId}/activate` | Bearer user; kiểm tra owner khi truy cập từng thẻ |
| PUT | `/api/user/cards/{cardId}/extended` | Bearer user; kiểm tra owner khi truy cập từng thẻ |
| GET | `/api/user/cards/{cardId}/operations` | Bearer user; kiểm tra owner khi truy cập từng thẻ |
| POST | `/api/user/cards/{cardId}/sync` | Bearer user; kiểm tra owner khi truy cập từng thẻ |
| GET | `/api/user/me` | Bearer user; kiểm tra owner khi truy cập từng thẻ |
| GET | `/api/virtual-cards` | Bearer user; kiểm tra owner khi truy cập từng thẻ |
| POST | `/api/virtual-cards/{cardId}/activate` | Bearer user; kiểm tra owner khi truy cập từng thẻ |
| PUT | `/api/virtual-cards/{cardId}/extended` | Bearer user; kiểm tra owner khi truy cập từng thẻ |
| GET | `/api/wallet/balance` | Thẻ đã cấp; PIN/OTP tùy thao tác |
| POST | `/api/wallet/pay` | Thẻ đã cấp; PIN/OTP tùy thao tác |
| POST | `/api/wallet/topup` | Thẻ đã cấp; PIN/OTP tùy thao tác |
