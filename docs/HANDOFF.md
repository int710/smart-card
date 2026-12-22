# Handoff toàn bộ Smart Locker

Ngày rà soát: 23/12/2026. Baseline: `c69f17d` (`first commit`). Nhánh làm việc: `feature/mobile-zalopay-topup`.

Đọc tiếp: [báo cáo hiện trạng](PROJECT_REPORT.md), [checklist tiếp nhận và triển khai](PROJECT_CHECKLIST.md). Bộ tài liệu này bàn giao toàn project; ZaloPay là tính năng dự kiến tiếp theo, chưa được triển khai.

Cập nhật sau baseline: bản gọn ZaloPay đã được triển khai tại nhánh này; xem [ZALOPAY_REPORT.md](ZALOPAY_REPORT.md). Phần đề xuất bên dưới giữ làm bối cảnh bàn giao trước triển khai.

## 1. Bản đồ hệ thống

| Thành phần | Vai trò và điểm vào |
| --- | --- |
| `app/` | Project Android Kotlin/Compose, module `app/app/`. `MainActivity.kt` → `ui/LockerApp.kt` / `LockerViewModel.kt` → `data/LockerRepository.kt` → `LockerApi.kt`. Đăng nhập chủ thẻ, xem thẻ, số dư đã đồng bộ và lịch sử. |
| `frontend/` | React/Vite cho kiosk, tài khoản và quản trị. Điểm vào `src/main.jsx`, `src/App.jsx`; thao tác trạm qua `src/hooks/useLockerData.js`, ví tại `src/components/panels/WalletPanel.jsx`. |
| `backend/` | Spring Boot 3.2.5, Java 17 theo POM, PostgreSQL/JPA/Flyway. Điểm vào `SmartLockerApplication.java`; controller → service → persistence hoặc PC/SC. Cổng mặc định 7816. |
| `jcide-applet/` | Java Card, source chính `LockerCardApplet.java`, các lớp hỗ trợ `CardVault.java`, `CardIdentity.java`, `CardHmac.java`. Build CAP bằng `build.ps1`; kiểm thử simulator tại `tests/`. |
| `backend/src/main/resources/static/` | Bản web đóng gói được theo dõi trong Git. Sinh từ frontend, không sửa trực tiếp asset đã build. |
| `backend/src/main/resources/db/migration/` | Migration V1–V9. Mọi thay đổi schema mới phải thêm migration; không sửa migration đã áp dụng. |
| `jcide-applet/backups/`, `smart-locker-pcsc.zip` | Bản lưu tham khảo; không phải source để build tính năng mới. ZIP đã được bỏ qua bởi Git. |

Luồng chính: Android/web tài khoản → bearer API → dữ liệu PostgreSQL. Web kiosk → API trạm → PC/SC → applet → bản đồng bộ/nhật ký SQL. Web admin → phiên admin và CSRF → cấu hình tủ, hồ sơ, tài khoản, quản trị thẻ.

## 2. Quy tắc phải giữ

- Chip giữ số dư thực tế. SQL lưu snapshot và nhật ký; làm mới app chỉ tải lại dữ liệu API, không đọc chip từ xa.
- Hồ sơ tài khoản và thông tin đã ghi lên thẻ là hai loại dữ liệu riêng. Tài khoản đăng nhập không thay thế PIN/thẻ tại trạm.
- Nhật ký thao tác thẻ dùng `PENDING`, `SUCCEEDED`, `FAILED`, `UNKNOWN`. Không tính thao tác chưa thành công vào tiền đã nhận/đã chi.
- Một backend hiện quản lý một kết nối PC/SC đang hoạt động. Khóa Java trong cùng tiến trình không thay thế điều phối nhiều instance.
- Sửa applet/source hoặc build CAP không tự cập nhật JCVM/thẻ đang chạy. Không cài lại applet chứa dữ liệu người dùng khi chưa có phương án dữ liệu.
- `CardOperationEntity` là nhật ký thao tác thẻ, chưa phải sổ đơn thanh toán của cổng bên ngoài.

## 3. Chạy môi trường phát triển

Thực hiện từ thư mục gốc, trừ lệnh có ghi thư mục khác. Không đưa mật khẩu/token vào tài liệu hoặc commit.

1. Chuẩn bị PostgreSQL, database `smart_locker`; copy `backend/application-local.properties.example` thành `backend/application-local.properties`, điền cấu hình riêng tại máy. Đối chiếu tên property với `backend/src/main/resources/application.properties`.
2. Chạy `mvn -f backend/pom.xml spring-boot:run`. Flyway áp dụng migration khi khởi động. Không trỏ thử nghiệm vào dữ liệu vận hành.
3. Web có sẵn tại `http://localhost:7816`, quản trị `/admin`. Để phát triển web: tại `frontend/`, chạy `npm ci`, `npm run dev`; Vite 5173 proxy `/api` về 7816.
4. Sau khi sửa web: tại `frontend/`, `npm run build:backend` thay toàn bộ thư mục static của Spring bằng bản build mới. Kiểm tra diff asset trước commit. `npm run build` chỉ tạo `dist`, phù hợp để kiểm tra build.
5. Mở `app/` bằng Android Studio; dùng JBR/toolchain 21 theo cấu hình Gradle, SDK compile 37/target 36/min 24. Emulator dùng `http://10.0.2.2:7816/`; release phải cấu hình `lockerApiBaseUrl` HTTPS.
6. Nếu thử luồng thẻ, dùng JCIDE/JavaCardKit hoặc đầu đọc và thẻ demo. Build bằng `./jcide-applet/build.ps1`; package AID `F0010203040506`, applet AID `F001020304050600`.

## 4. Các điểm tiếp nối cho ZaloPay

Đây là đề xuất thiết kế cần chốt, không mô tả API đã có hay đặc tả ZaloPay đã được xác minh.

1. Chốt mô hình tiền: đề xuất thanh toán thành công tạo khoản **chờ nạp vào thẻ**, thực hiện tại trạm khi có đúng thẻ/PIN. Nếu muốn ví online dùng ngay thì phải thiết kế lại nguồn số dư và nghiệp vụ thuê/trả; đó là phạm vi riêng.
2. Backend thêm đơn thanh toán riêng, liên kết người dùng/thẻ/số tiền/định danh cổng; lưu bằng chứng trạng thái và khóa chống xử lý lặp. Thiết kế riêng trạng thái thanh toán và trạng thái ghi thẻ.
3. Android tạo yêu cầu nạp và xem trạng thái từ API người dùng. Luồng mở cổng/SDK và quay lại app phải được chọn theo tài liệu ZaloPay hiện hành. Kết quả quay lại app chỉ kích hoạt truy vấn backend.
4. Backend tiếp nhận thông báo cổng theo giao thức chính thức, xác minh thông báo và đối chiếu đơn/số tiền trước cập nhật. Tác vụ truy vấn/đối soát xử lý trường hợp timeout hoặc thiếu thông báo.
5. Kiosk cần luồng nhận khoản chờ nạp, ràng buộc với đúng thẻ, ghi nhật ký và xử lý mất kết nối khi ghi. Không dùng việc thanh toán thành công để tự sửa snapshot SQL thành số dư chip.
6. Admin cần tra cứu đơn, khoản đã thu/chờ ghi thẻ, trạng thái chưa rõ và thao tác hỗ trợ có nhật ký. Không cho nút thử lại cộng tiền thêm lần nữa.

Các file dự kiến tác động: service/controller/persistence và migration backend; API/model/repository/ViewModel/UI Android; UI ví kiosk và quản trị đối soát frontend. Chỉ thay applet nếu thiết kế được chốt thực sự cần thay giao thức; phải đánh giá tương thích và dữ liệu thẻ.

## 5. Thông tin người tiếp nhận cần bổ sung

- Người chốt nghiệp vụ, chủ môi trường DB/PCSC, người giữ tài khoản merchant và người vận hành đối soát: chưa được chỉ định trong bàn giao.
- Môi trường sandbox, thông tin merchant được cấp qua kênh riêng, URL backend có thể nhận thông báo, phương thức tích hợp Android: chưa xác minh.
- Giới hạn nạp, thời hạn khoản chờ, chính sách thẻ khóa/thu hồi/đổi chủ và trường hợp thu tiền nhưng chưa ghi được chip: chưa chốt.
- Chưa cam kết lịch phát hành trước khi hoàn tất các mục chặn trong checklist.

## 6. Tài liệu nền

- [Android README](../app/README.md): chạy app, ranh giới số dư và các kết quả kiểm tra lịch sử.
- [Backend README](../backend/README.md): DB, chạy dịch vụ, PC/SC.
- [USER_CARD_FLOW](../backend/USER_CARD_FLOW.md): hồ sơ, tài khoản, quyền và luồng thẻ.
- [API_AUDIT](../backend/API_AUDIT.md): kiểm kê API lịch sử; cần đối chiếu controller khi sửa.
- `backend/SMART_CARD_AES_RSA_PLAN.md`: tài liệu triển khai thẻ hiện có, không phải đặc tả thanh toán ZaloPay.

Nếu tài liệu cũ mâu thuẫn source, ghi lại chênh lệch và xác minh bằng kiểm thử. Không dùng số ca kiểm thử lịch sử làm bằng chứng cho phiên hiện tại.
