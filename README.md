# Smart Locker PC/SC

Hệ thống tủ thông minh gồm Java Card, host PC/SC bằng Spring Boot, web kiosk/quản trị và ứng dụng Android. **Chip quyết định PIN, dữ liệu thẻ và số dư ví**; backend điều phối thiết bị, tài khoản, thanh toán và đối soát. PostgreSQL lưu dữ liệu nghiệp vụ cùng bản đồng bộ từ chip.

**Báo cáo và hướng dẫn:** [Thư mục tài liệu](output/tai-lieu/README.md) · [Hướng dẫn PDF A–Z](output/tai-lieu/HUONG_DAN_SU_DUNG_A_Z.pdf).

**Bắt đầu sử dụng:** [Hướng dẫn A–Z](docs/HUONG_DAN_SU_DUNG_A_Z.md) — cài đặt, cấu hình, cấp thẻ, PIN, thuê/trả tủ, Android, ZaloPay demo, sao lưu và xử lý lỗi.

| Thư mục | Nội dung |
| --- | --- |
| `jcide-applet/src/main/java/locker/` | Một applet, các lớp giao thức, hồ sơ, ví và mật mã |
| `backend/src/main/java/locker/features/` | Các chức năng `card`, `kiosk`, `payment`, `user`, `admin` |
| `backend/src/main/java/locker/shared/` | Cấu hình, phiên quản trị và hợp đồng lỗi API |
| `frontend/src/features/` | Web theo cùng các chức năng; `app/` khởi tạo, `core/` dùng chung |
| `app/app/src/main/java/com/example/kiosksmc/` | Android: `app/`, `features/`, `core/` |
| `scripts/` | Kiểm tra cấu trúc, kiểm thử/build và chạy demo sandbox |
| `docs/` | Kiến trúc, giao thức thẻ và hướng dẫn vận hành |

`BTTHLMS/` và `tmp/` không thuộc source hoặc dependency của bản build cuối. Có thể di chuyển chúng ra ngoài dự án.

Yêu cầu: Java 17+, Maven, Node.js hỗ trợ Vite đang khóa trong `package-lock.json`, PostgreSQL. Android cần Android Studio/SDK theo `app/app/build.gradle.kts`; build CAP dùng JavaCardKit mặc định tại `C:/JavaCardKit`.

Sao chép `backend/application-local.properties.example` thành `backend/application-local.properties`, điền thông tin PostgreSQL của máy. Profile dev/sandbox tự tạo database còn thiếu (user cần CREATEDB), rồi Flyway tạo schema/bảng; database đã có được giữ nguyên. PostgreSQL phải được cài và chạy trước. Tắt tự tạo bằng `locker.database.auto-create=false` nếu muốn chuẩn bị database thủ công. File cấu hình thật được Git bỏ qua.

Khởi tạo hoặc đổi mật khẩu admin bằng `./scripts/set-admin-password.ps1`, rồi khởi động lại backend. Script chỉ lưu `locker.admin.password-hash`; không lưu mật khẩu rõ. Admin nhập sai 5 lần sẽ bị khóa đăng nhập 5 phút, web hiển thị thời gian chờ. Bộ đếm dùng chung trong một tiến trình backend, không đặt lại khi tải lại trang; khởi động lại backend sẽ đặt lại bộ đếm.

Chạy tại thư mục gốc:

```powershell
npm.cmd --prefix frontend ci
./scripts/verify.ps1 -Database -Android -Package -CardKit C:/JavaCardKit
java -jar backend/target/smart-locker-pcsc-1.0.jar
```

Có thể bỏ `-Database`, `-Android`, `-Package`, `-CardKit` khi chỉ cần kiểm tra các phần tương ứng. Kiểm thử PostgreSQL dùng schema riêng, không reset dữ liệu đang dùng. Kiểm thử gọi cổng ZaloPay thật luôn cần bật riêng.

Web kiosk: `http://localhost:7816`; quản trị: `/admin`. Trong lúc phát triển web, dùng `npm.cmd --prefix frontend run dev`. Maven đóng gói `frontend/dist` vào JAR; không copy build web vào thư mục source.

Artifact:

- Android: `app/app/build/outputs/apk/debug/app-debug.apk`.
- Backend/web: `backend/target/smart-locker-pcsc-1.0.jar`.
- Applet: `jcide-applet/build/locker/javacard/locker.cap`.

Demo từ khởi động đến kết thúc: [kịch bản chạy backend, web, Android và applet v5](docs/DEMO_SCRIPT.md).

Đọc [kiến trúc và quy tắc sửa code](docs/ARCHITECTURE.md), [giao thức applet v5](docs/APPLET_V5.md), [demo ZaloPay sandbox](docs/ZALOPAY_SANDBOX.md), [backend](backend/README.md) và [Android](app/README.md). Refactor này chuẩn hóa cấu trúc và quy trình kiểm tra; nghiệm thu trên phần cứng và triển khai production được mô tả riêng trong tài liệu kiến trúc.
