# Báo cáo tích hợp ZaloPay — bản gọn

Ngày: 23/12/2026. Nhánh: `feature/mobile-zalopay-topup`.

Cập nhật 24/12/2026: đã bổ sung profile merchant thử nghiệm công khai 2554, script khởi động tunnel/callback và bài kiểm tra kết nối sandbox thật. Xem [hướng dẫn demo mới](ZALOPAY_SANDBOX.md). Phần kết quả bên dưới là ghi nhận ngày 23/12 trước cập nhật này.

## Kết quả triển khai

Đã thêm luồng: **Android tạo đơn → mở cổng ZaloPay bằng trình duyệt → backend xác nhận đã thanh toán → nhận tiền tại trạm bằng đúng thẻ và PIN**. Số dư chip là nguồn chính; thanh toán thành công tạo khoản chờ, không sửa số dư snapshot. Không thêm SDK Android hoặc thay source applet.

| Thành phần | Thay đổi |
| --- | --- |
| Android | Trang chủ có form nạp 1.000–5.000.000đ, mở thanh toán, danh sách đơn, kiểm tra trạng thái. Không hỏi PIN trên điện thoại. Tiền chờ hiển thị riêng, không được tính vào dòng tiền của chip. |
| Backend | Tạo đơn trước khi gọi cổng, chống tạo lặp bằng `requestKey`; gọi API v2 tạo/truy vấn đơn; xác minh callback bằng key2, đối chiếu app, người dùng, số tiền và mã giao dịch. |
| Kiosk | Tab ví có “Nhận tiền ZaloPay từ app”: nhập PIN để xem khoản chờ, xác nhận PIN để ghi vào đúng thẻ. Không tự ghi tiền khi vừa kết nối đầu đọc. |
| Admin | Mục “Nạp ZaloPay” tra cứu tối đa 100 đơn, ưu tiên khoản đã trả chưa nhận; có truy vấn ZaloPay cho đơn đang chờ. Không có nút cộng tiền lại hoặc tự hoàn tiền. |
| PostgreSQL | Migration V10 thêm `payment_orders`, khóa duy nhất theo tài khoản/requestKey và mã giao dịch cổng; liên kết tài khoản và thẻ. |
| Nhật ký thẻ | Thao tác TOPUP lưu `details=ZALOPAY:<orderId>` trước APDU. Cơ chế ghi thẻ hiện có được tái sử dụng. |

## Cách dùng

1. Backend có cấu hình merchant sandbox; khởi động backend để Flyway áp dụng V10 vào môi trường phát triển đã chọn.
2. Android đăng nhập, chọn thẻ ACTIVE → nhập số tiền → **Tạo đơn ZaloPay** → **Mở thanh toán**.
3. Sau thanh toán, quay lại app → **Kiểm tra đơn**. App không tin kết quả trên trang redirect để tự tăng tiền.
4. Khi app hiện “Đã thanh toán · chờ nhận tại trạm”, kết nối đúng thẻ tại kiosk → tab ví → **Kiểm tra khoản chờ nạp** → PIN → **Nhận vào thẻ** → PIN.
5. Làm mới Android để xem số dư chip đã đồng bộ và lịch sử TOPUP. Có thể thanh toán khi thẻ không ở đầu đọc; chỉ bước nhận tiền cần PC/SC.
6. Nếu muốn nạp thêm cùng số tiền, chọn **Bắt đầu đơn khác**. Thử lại cùng form giữ requestKey để tránh tạo hai đơn do bấm lặp/timeout. Luôn kiểm tra đơn hiện có trước khi tạo đơn mới khi kết quả mạng chưa rõ.

Với JCIDE, không nạp lại applet trong quá trình demo. Ngắt/kết nối lại cùng thẻ để thử khoản chờ; cài lại applet mất dữ liệu là thẻ mới, không tự chuyển đơn của thẻ cũ sang.

## Cấu hình cần bổ sung

Chưa có thông tin merchant ZaloPay trong phiên này, nên **chưa thanh toán sandbox thật**. Tạo đơn bị chặn khi thiếu cấu hình; không có chế độ tự giả lập thanh toán thành công trên API.

Dùng biến môi trường sau, hoặc các property tương ứng trong `backend/application-local.properties` theo file example. Không commit giá trị thật.

| Biến | Ý nghĩa |
| --- | --- |
| `ZALOPAY_APP_ID` | App ID do merchant được cấp |
| `ZALOPAY_KEY1` | Khóa tạo và truy vấn đơn |
| `ZALOPAY_KEY2` | Khóa xác minh callback |
| `ZALOPAY_BASE_URL` | Mặc định `https://sb-openapi.zalopay.vn/v2`; bản này phục vụ thử sandbox |
| `ZALOPAY_CALLBACK_URL` | `https://<public-backend>/api/payments/zalopay/callback` |
| `ZALOPAY_RETURN_URL` | `https://<public-backend>/payments/zalopay/return` |

Backend phải có HTTPS công khai để cổng gửi callback, có thể dùng đường hầm HTTPS cho máy demo. Android emulator vẫn có thể gọi backend local ở `10.0.2.2:7816`; hai địa chỉ phải dẫn đến cùng backend/database. File example cũng đã sửa tên cấu hình admin thành `locker.admin.password` theo cấu hình ứng dụng hiện có.

## Trạng thái và đối soát

- `paymentStatus`: `PENDING` → `PAID`; tạo đơn bị từ chối hoặc cổng xác nhận hết hạn (`sub_return_code=-54`) → `FAILED`. Lỗi mạng/cấu hình khi truy vấn không được coi là đã thanh toán hoặc thất bại tài chính.
- `creditStatus`: `WAITING` → `PROCESSING` → `CREDITED`; lỗi sau khi đã giữ quyền nhận tiền → `REVIEW`. `PROCESSING` còn sót sau crash cũng bị chặn nhận lại.
- Callback lặp không tạo thêm khoản tiền. UPDATE có điều kiện chỉ cho một tiến trình giữ quyền ghi cho một đơn; khóa PC/SC vẫn theo mô hình một backend/một đầu đọc hiện có.
- Nếu journal thẻ xác nhận TOPUP thành công đúng tham chiếu/thẻ/số tiền, danh sách tự đối soát sang CREDITED. Cần kết nối lại đúng thẻ để cơ chế journal hiện có xử lý thao tác bị ngắt.
- Nếu chưa có bằng chứng thành công, hệ thống không tự nạp lại. Bản gọn ưu tiên chặn cộng trùng; trường hợp đã giữ quyền nhưng chưa ghi được cần người phụ trách tra cứu, xử lý hỗ trợ riêng. Không có nút “đánh dấu đã nạp” để bỏ qua chip.
- Scheduler truy vấn tối đa 10 đơn/lượt, mỗi lượt cách nhau 60 giây, có truy vấn sau cửa sổ thanh toán 15 phút. Đơn chưa có kết luận sau lần truy vấn từ phút 16 được giữ PENDING để tra cứu bằng app/admin; không suy luận đã nhận tiền từ đồng hồ. Lỗi kết nối cổng được giữ để thử lại.
- API danh sách user tối đa 30 đơn, Android hiện 10 đơn của thẻ đang chọn; khoản PAID chưa nhận được ưu tiên. Đây là bản tối giản, chưa có lịch sử đơn thanh toán phân trang đầy đủ.

## API mới

| API | Quyền / vai trò |
| --- | --- |
| `GET /api/user/topups` | Bearer: đơn của tài khoản hiện tại |
| `POST /api/user/topups` | Bearer + owner: body `cardId`, `amount`, `requestKey` UUID |
| `POST /api/user/topups/{id}/refresh` | Bearer: chỉ người tạo đơn |
| `POST /api/payments/zalopay/callback` | Thông báo server-to-server; xác minh MAC và dữ liệu |
| `GET /payments/zalopay/return` | Trang hướng dẫn quay lại app; không đổi trạng thái |
| `POST /api/wallet/zalopay/pending` | Tại trạm, đúng thẻ và PIN; body `cardId`, `pin` |
| `POST /api/wallet/zalopay/{id}/claim` | Tại trạm, đúng thẻ/PIN, tài khoản còn khớp và thẻ ACTIVE |
| `GET /api/admin/topups` | Phiên admin |
| `POST /api/admin/topups/{id}/refresh` | Phiên admin + CSRF |

## Kiểm chứng

Bộ kiểm tra bao gồm PostgreSQL thật trong schema `locker_it_*` riêng tự dọn; cổng ZaloPay và PC/SC của bài test DB được mock. Một bài test riêng chạy backend ghi tiền qua applet thật trong jCardSim để kiểm tra số dư và tham chiếu journal. Không thu tiền hoặc ghi lên thẻ người dùng.

| Kiểm tra cuối phiên | Kết quả |
| --- | --- |
| Backend `mvn package` với `LOCKER_RUN_DB_TESTS=true` | 58/58 đạt, 0 lỗi, 0 bỏ qua; đóng gói JAR thành công |
| PostgreSQL/Flyway | V1–V10 được áp dụng và Hibernate validate trên hai schema test riêng; dọn schema sau kiểm tra |
| ZaloPay/claim tests mới | Chống tạo lặp, timeout, callback lặp, query khôi phục callback thiếu, sai số tiền, hết hạn, lỗi cấu hình, sai owner/thẻ/PIN, claim đồng thời, mất kết nối, đối soát journal và vòng API tạo → callback → nhận |
| Frontend | 27/27 tests đạt; `build:backend` thành công và static backend đã cập nhật |
| Android | 13/13 unit tests đạt; assembleDebug thành công; lint 0 lỗi, 35 cảnh báo |

Android là build tăng dần, chưa chạy instrumentation/emulator trong lượt này. Flyway có cảnh báo PostgreSQL 18.3 mới hơn phiên bản hỗ trợ được kiểm chứng của Flyway 9.22.3; migration và các test DB thực tế vẫn đạt. Chưa thay phiên bản thư viện trong phạm vi tích hợp.

Artifact tại máy: `backend/target/smart-locker-pcsc-1.0.jar`, `app/app/build/outputs/apk/debug/app-debug.apk`. Báo cáo tự động: `backend/target/surefire-reports/`, `app/app/build/test-results/testDebugUnitTest/`, `app/app/build/reports/lint-results-debug.html`. Các thư mục build bị ignore bởi Git.

Các lệnh chạy lại:

```powershell
# Tại root, cấu hình PostgreSQL test trước khi bật:
$env:LOCKER_RUN_DB_TESTS='true'
mvn test -B

# Tại frontend/:
npm.cmd run test:pin
npm.cmd run build:backend

# Tại app/:
$env:JAVA_HOME='C:/Program Files/Android/Android Studio/jbr'
./gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --console=plain
```

## Giới hạn còn lại trước nghiệm thu

- Chưa có lượt thanh toán thật trên merchant sandbox, callback qua public HTTPS và nhận tiền trên JCVM/đầu đọc thực trong cùng một kịch bản.
- Chưa triển khai hoàn tiền tự động, chuyển khoản chờ sang thẻ thay thế, công cụ giải quyết REVIEW hay điều phối nhiều trạm.
- Chưa ký/phát hành APK release. Không xem bản demo là hệ thống tiền thật đã nghiệm thu.
- Chức năng nạp trực tiếp vốn có tại kiosk vẫn tồn tại cho mô phỏng; không phải bằng chứng đã thu tiền ZaloPay. Khi triển khai tiền thật cần chốt quyền/chính sách riêng cho luồng này.

Tài liệu chính thức đã đối chiếu ngày 23/12/2026: [tạo đơn](https://docs.zalopay.vn/vi/docs/specs/order-create/), [truy vấn đơn](https://docs.zalopay.vn/vi/docs/specs/order-query/), [callback](https://docs.zalopay.vn/docs/specs/callback-api/), [mã trạng thái](https://docs.zalopay.vn/docs/developer-tools/knowledge-base/status-codes/).
