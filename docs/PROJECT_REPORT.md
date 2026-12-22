# Báo cáo hiện trạng toàn project

Ngày: 23/12/2026. Baseline source: `c69f17d`. Nhánh: `feature/mobile-zalopay-topup`.

Đây là báo cáo baseline trước triển khai. Phần ZaloPay đã được bổ sung sau đó; xem [báo cáo tích hợp hiện tại](ZALOPAY_REPORT.md) để biết code và kiểm chứng mới.

## Phạm vi và cách kiểm tra

Đã kiểm tra cấu trúc Git, manifest build của bốn module, nhóm controller, đường đi dữ liệu ví/tài khoản, nhật ký thao tác thẻ, migration, cấu hình mạng Android, quy trình đóng gói frontend và tài liệu hiện có. Có chạy các lệnh kiểm thử/build nêu bên dưới. Đây là rà soát tiếp nhận dự án, không phải kiểm tra từng dòng code hoặc chứng nhận sẵn sàng vận hành tiền thật.

Không thực hiện giao dịch tiền, không cài CAP lên thẻ, không khởi động backend trên DB vận hành. Không thay đổi logic nghiệp vụ trong đợt bàn giao này.

## Hiện trạng chức năng

| Phân hệ | Đã có trong source | Cần bổ sung cho tính năng tiếp theo |
| --- | --- | --- |
| Android | Đăng nhập user, lưu phiên qua Keystore, danh sách thẻ, snapshot số dư, lịch sử phân trang, cấu hình server | Màn hình nạp, tạo/xem đơn, quay lại app, khôi phục trạng thái đơn |
| Web kiosk | Kết nối đầu đọc, PIN, hồ sơ/ảnh, ví, thuê/trả và minh họa thao tác tủ | Nhận khoản đã thanh toán chờ ghi thẻ, hiển thị và xử lý trạng thái chưa rõ |
| Web admin | Hồ sơ/tài khoản, cấp và quản lý thẻ, cấu hình tủ, lịch sử/snapshot | Danh sách đơn cổng, đối soát, hỗ trợ giao dịch thu tiền nhưng chưa ghi thẻ |
| Backend | Bearer API user; phiên/CSRF admin; PC/SC; JPA/Flyway; nhật ký thao tác | Order/payment service, API nạp từ user, thông báo cổng, truy vấn trạng thái, chống lặp và đối soát |
| Java Card | Ví trên chip và giao thức thao tác hiện có; build CAP và simulator tests | Chưa xác định có cần đổi giao thức; không mặc định sửa applet để tích hợp cổng |
| CSDL/vận hành | Migration V1–V9, dữ liệu thẻ/thuê/tài khoản | Schema đơn thanh toán, ràng buộc duy nhất và quy trình phục hồi/giám sát |

Tìm kiếm `zalopay`/`zalo pay` trong source ứng dụng không thấy tích hợp hiện hành. `POST /api/wallet/topup` hiện là nạp qua thẻ kết nối và PIN, không phải API đặt đơn thanh toán di động.

## Phát hiện và việc cần giải quyết

Mức ưu tiên dưới đây là thứ tự chuẩn bị triển khai, không phải kết quả đánh giá lỗ hổng.

| ID | Ưu tiên | Bằng chứng / nhận định | Hành động |
| --- | --- | --- | --- |
| R01 | Chặn thiết kế | `SmartCardService.topup()` xác minh PIN, gọi mutation thẻ rồi đọc lại số dư; app README xác định chip là nguồn chính | Chốt thanh toán → chờ ghi thẻ hay thay đổi mô hình ví trước khi viết chức năng |
| R02 | Chặn triển khai thanh toán | `CardOperationEntity` chỉ chứa thao tác thẻ; chưa thấy order/callback ZaloPay trong source | Thiết kế đơn và trạng thái thanh toán riêng, ràng buộc chống lặp và liên kết một lần ghi thẻ |
| R03 | Cao | `ApiResponseService` và `SmartCardService` đồng bộ trên đối tượng thẻ trong một tiến trình | Làm rõ một trạm hay nhiều trạm/instance; không coi khóa JVM là khóa phân tán |
| R04 | Cao | User API xác thực bearer và owner; API ví trạm đi qua PC/SC, không cùng hợp đồng với API user | Tạo API thanh toán riêng cho user, kiểm tra owner ở backend; không gọi trực tiếp API ví trạm từ mobile |
| R05 | Cao | `UserAccountFlowTest` chỉ chạy khi `LOCKER_RUN_DB_TESTS=true` | Chạy lại migration/API trên PostgreSQL test riêng trước merge thay đổi DB/API |
| R06 | Vừa | `backend/README.md` còn mô tả applet chưa mã hóa/xác thực ngoài PIN; `USER_CARD_FLOW.md` có phần phiên bản 4; tài liệu API cũ còn ghi Android ngoài phạm vi | Đồng bộ tài liệu nền trong lượt chỉnh nghiệp vụ; dùng source và kiểm thử làm căn cứ hiện trạng |
| R07 | Vừa | `install-to-spring.mjs` xóa rồi thay toàn bộ static; bản asset được theo dõi Git | Build web từ source, kiểm tra diff, tránh sửa tay asset; lượt rà này chỉ build ra `dist` |
| R08 | Vừa | Không có workflow `.github` được theo dõi tại baseline; máy đang dùng Java PATH 23 trong khi backend target 17, Gradle daemon 21 | Thống nhất toolchain/CI để kết quả build có thể lặp lại |
| R09 | Chặn nghiệm thu tiền thật | Chưa kiểm chứng merchant/sandbox, endpoint nhận thông báo, kịch bản đối soát/hoàn tiền và ghi thẻ thực tế | Hoàn tất checklist thanh toán và kiểm thử tích hợp trước khi phát hành |

## Kết quả kiểm chứng mới

Các kết quả thuộc phiên rà ngày 23/12/2026, tách khỏi số liệu cũ trong README. Lệnh từ root trừ frontend và Gradle.

| Kiểm tra | Lệnh | Kết quả |
| --- | --- | --- |
| Backend | `mvn -f backend/pom.xml test -B -q` | Exit 0; 44 ca được ghi nhận: 34 đạt, 10 bỏ qua thuộc `UserAccountFlowTest`; 0 failure/error |
| Java Card simulator | `mvn -f jcide-applet/tests/pom.xml test -B -q` | Exit 0; 7/7 đạt, 0 failure/error/skipped |
| CAP converter | `./jcide-applet/build.ps1` | Thành công, 0 errors / 0 warnings; tạo CAP trong thư mục build bị ignore, không nạp vào thẻ |
| Frontend test | Trong `frontend/`: `npm.cmd run test:pin` | Exit 0; 25/25 đạt, không bỏ qua |
| Frontend build | Trong `frontend/`: `npm.cmd run build` | Exit 0; production build thành công; không copy đè static backend |
| Android | Trong `app/`, JAVA_HOME trỏ Android Studio JBR: `./gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --console=plain` | BUILD SUCCESSFUL; unit tests 10/10 đạt; lint 0 lỗi, 32 cảnh báo |

Bằng chứng máy cục bộ: `backend/target/surefire-reports/`, `jcide-applet/tests/target/surefire-reports/`, `app/app/build/test-results/`, `app/app/build/reports/`. Đây là artifact sinh tự động bị ignore; cần chạy lại bằng lệnh trên khi chuyển máy.

Gradle là lượt kiểm tra tăng dần: 54 tasks, 4 thực thi và 50 up-to-date; unit tests đã thực thi, phần lớn build/lint tái sử dụng đầu ra hiện có. Chưa xác nhận build Android từ checkout/cache sạch. Lint vẫn còn 32 cảnh báo, không diễn giải BUILD SUCCESSFUL là không còn cảnh báo.

Chưa chạy trong lượt này: PostgreSQL integration suite được bật riêng; Android instrumentation trên emulator/thiết bị; thao tác PC/SC/JCVM thực; sandbox ZaloPay; kiểm tra phụ thuộc/CVE; build và ký release; kiểm tra triển khai nhiều trạm. Build/test đạt không thay thế những mục này.

## Kết luận tiếp nhận

Project có đủ các lớp Android, web, backend và applet cho luồng smart locker hiện tại. Có thể bắt đầu thiết kế tính năng mới sau khi chốt R01/R02 và môi trường thử nghiệm. Chưa có cơ sở coi chức năng nạp ZaloPay đã sẵn sàng triển khai hoặc nghiệm thu. Theo dõi các điều kiện cụ thể tại [PROJECT_CHECKLIST.md](PROJECT_CHECKLIST.md).
