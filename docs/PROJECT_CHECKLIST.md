# Checklist tiếp nhận và triển khai toàn project

Ngày lập: 23/12/2026. Nhánh: `feature/mobile-zalopay-topup`. `[x]` là việc đã kiểm tra trong phiên bàn giao; `[ ]` là việc chưa hoàn tất, không mặc định là lỗi. Người phụ trách là vai trò đề xuất, cần gán tên thực tế khi bắt đầu.

Checklist này ghi mốc trước triển khai; trạng thái triển khai ZaloPay và kết quả kiểm thử mới nằm tại [ZALOPAY_REPORT.md](ZALOPAY_REPORT.md). Các mục nghiệm thu sandbox/tiền thật vẫn cần hoàn tất.

## A. Baseline và bàn giao — người tiếp nhận

- [x] Xác nhận nhánh mới theo dõi origin và baseline `c69f17d`.
- [x] Kiểm kê Android, frontend, backend, applet, migration và build scripts.
- [x] Đọc các đường đi dữ liệu tài khoản/ví và phân biệt số dư chip với snapshot.
- [x] Lập [handoff](HANDOFF.md) và [report](PROJECT_REPORT.md) cho toàn project.
- [ ] Gán người quyết định nghiệp vụ, chủ DB/PCSC, Android/web/backend và vận hành thanh toán.
- [ ] Xác nhận tài liệu và artifact cần giữ làm mốc bàn giao; cập nhật tài liệu nền đang lệch source (R06).

## B. Môi trường — backend / Android / vận hành

- [x] Xác nhận có Java, Maven, Node và JavaCardKit trên máy rà soát.
- [x] Xác định backend target Java 17, Gradle daemon 21, Android compile SDK 37/target 36/min 24 từ cấu hình.
- [ ] Cố định phiên bản toolchain cho máy thành viên/CI; cài phụ thuộc từ lockfile.
- [ ] Chuẩn bị PostgreSQL test riêng; cấu hình local từ example, kiểm tra đúng property và không commit thông tin riêng.
- [ ] Khởi động backend test, xác minh migration V1–V9, cấu hình admin và các API đăng nhập.
- [ ] Chạy web kiosk/admin và Android với API test; xác minh tài khoản demo, liên kết chủ thẻ, phân trang và hết phiên.
- [ ] Chuẩn bị JCVM/thẻ/đầu đọc demo riêng; xác nhận CAP đang chạy khớp source, không dùng thẻ chứa tiền người dùng.
- [ ] Kiểm tra backup/restore dữ liệu, cách khởi động lại backend và kế hoạch rollback bản triển khai.

## C. Cổng bắt đầu tính năng ZaloPay — nghiệp vụ + kỹ thuật

Hoàn tất phần này trước khi triển khai thay đổi số dư.

- [ ] Chốt khoản thanh toán chờ ghi thẻ hay ví online; ghi quyết định và ảnh hưởng tới thuê/trả, app, kiosk, admin.
- [ ] Chốt thẻ nhận, quyền sở hữu, thẻ khóa/thu hồi/xóa mềm, thay đổi trạng thái sau khi đã tạo đơn.
- [ ] Chốt đơn vị VND nguyên, min/max, giới hạn số dư chip, hạn mức và xử lý số không hợp lệ/overflow.
- [ ] Chốt tiền đã thu nhưng không thể ghi thẻ: chờ, hỗ trợ, hủy/hoàn, thời hạn và người chịu trách nhiệm.
- [ ] Nhận tài khoản merchant sandbox và cấu hình qua kênh riêng; xác minh phương thức thanh toán được cấp.
- [ ] Đọc tài liệu ZaloPay chính thức hiện hành, ghi URL/ngày/phiên bản; xác nhận tạo đơn, xác minh thông báo, truy vấn trạng thái và hoàn tiền theo phạm vi được cấp.
- [ ] Chọn SDK hoặc hình thức mở thanh toán, luồng quay lại Android và trường hợp thiết bị không có ứng dụng cần thiết.
- [ ] Có backend test HTTPS nhận được thông báo từ cổng; xác minh tách môi trường sandbox/production.
- [ ] Duyệt hợp đồng API app/backend, schema đơn và sơ đồ chuyển trạng thái trước khi code.

## D. Triển khai backend / DB

- [ ] Thêm migration mới cho đơn thanh toán, quan hệ owner/thẻ, định danh cổng, amount/currency, timestamps và trạng thái.
- [ ] Tách trạng thái cổng thanh toán khỏi trạng thái đã ghi chip; xác định các chuyển trạng thái hợp lệ và trạng thái cần đối soát.
- [ ] Tạo API user tạo/đọc đơn với bearer + owner, validation và khóa chống lặp khi retry.
- [ ] Xác minh thông báo cổng trên backend theo hướng dẫn chính thức; đối chiếu định danh đơn, tiền và trạng thái.
- [ ] Khóa/ràng buộc DB bảo đảm thông báo lặp, xử lý song song và restart không tạo quyền nạp hai lần.
- [ ] Có truy vấn/đối soát cho timeout, thiếu thông báo, sự kiện đến muộn hoặc sai thứ tự.
- [ ] Liên kết quyền nạp với một thao tác thẻ; mô tả phục hồi khi chip đã ghi nhưng DB chưa cập nhật.
- [ ] Cấu hình server giữ thông tin merchant; log có mã truy vết, không ghi token/PIN/thông tin bí mật.
- [ ] Có API và nhật ký quản trị cho tra cứu/hỗ trợ; mọi thao tác điều chỉnh có phân quyền và bằng chứng.

## E. Android / web / Java Card

- [ ] Android có chọn thẻ/số tiền, tóm tắt đơn, nút chống gửi lặp, trạng thái lỗi/đang chờ và tiếp tục đơn sau restart.
- [ ] Quay lại app chỉ yêu cầu backend kiểm tra; app không tự xác nhận đã nhận tiền từ dữ liệu redirect.
- [ ] App phân biệt rõ đã thanh toán, chờ nạp vào thẻ, đã nạp và cần hỗ trợ; không cộng snapshot bằng số tiền vừa nhập.
- [ ] Giữ đúng hành vi logout/hết phiên/đổi server; không để đơn của tài khoản cũ hiển thị sang tài khoản mới.
- [ ] Kiosk kiểm tra đúng thẻ và khoản chờ nạp, giữ luồng PIN, hiển thị hướng xử lý khi mất kết nối.
- [ ] Admin có bộ lọc đơn/đối soát và liên kết thao tác chip; web tài khoản thống nhất nhãn trạng thái với Android.
- [ ] Đánh giá có cần thay applet không. Nếu có: có thiết kế tương thích, build CAP, thử simulator và thẻ demo, kế hoạch dữ liệu khi nâng cấp.
- [ ] Sau sửa frontend, chạy `npm run build:backend`, kiểm tra asset được đóng gói khớp source.

## F. Kiểm thử baseline và hồi quy

- [x] Backend: 34 đạt, 10 DB tests bỏ qua có điều kiện; không có failure/error.
- [x] Simulator applet: 7/7 đạt.
- [x] Build CAP: 0 errors, 0 warnings.
- [x] Frontend: 25/25 tests đạt; production build thành công.
- [x] Android: assembleDebug thành công, 10/10 unit tests đạt, lint 0 lỗi/32 cảnh báo; lượt build tăng dần.
- [ ] Phân loại 32 cảnh báo lint Android và xác nhận build từ checkout sạch trước phát hành.
- [ ] Chạy `LOCKER_RUN_DB_TESTS=true` với PostgreSQL test riêng; xác nhận migration và API/owner/admin/CSRF.
- [ ] Chạy instrumentation và luồng thật login → thẻ → lịch sử → logout trên emulator/thiết bị.
- [ ] Hồi quy kiosk: kết nối, PIN, nạp/trừ, thuê/trả, cập nhật thông tin/ảnh, quản trị vòng đời; dùng dữ liệu demo.

## G. Nghiệm thu thanh toán và phát hành

- [ ] Sandbox: thành công, người dùng hủy, từ chối, hết hạn, mất mạng trước/sau tạo đơn, quay lại app nhiều lần.
- [ ] Thông báo thiếu/lặp/sai thứ tự, xác minh không hợp lệ, sai amount/order, hai worker xử lý đồng thời.
- [ ] Truy cập đơn/thẻ người khác bị từ chối; retry tạo đơn không thu/nạp hai lần.
- [ ] Thanh toán xong nhưng không có thẻ; thẻ sai/khóa; vượt giới hạn số dư; mất PC/SC trước và sau ghi chip.
- [ ] Restart ở từng điểm giữa lưu DB và ghi chip; giao dịch chưa rõ không bị tự ghi lại thiếu đối soát.
- [ ] Lịch sử app/web/admin thống nhất; khoản chờ không bị tính thành tiền đã ghi chip.
- [ ] Thử đối soát và hỗ trợ/hoàn tiền theo chính sách đã chốt; có bằng chứng và nhật ký.
- [ ] Hoàn tất review, CI/build từ checkout sạch, backup và rollback; cấu hình release HTTPS và ký app.
- [ ] Người phụ trách nghiệp vụ và vận hành xác nhận kết quả; chỉ sau đó mới cấu hình môi trường tiền thật.
