# Kiến trúc Smart Locker PC/SC

Cập nhật sau refactor ngày 24/12/2026. Đây là hướng dẫn cấu trúc/build hiện hành. Các báo cáo và handoff trước đó phản ánh thời điểm ghi; dùng đường dẫn và lệnh dưới đây khi có khác biệt.

## Quyền quyết định dữ liệu

Applet bảo vệ hồ sơ thẻ, ảnh, PIN, khóa và số dư ví. Host là tiến trình backend tại trạm, giao tiếp đầu đọc qua PC/SC và gửi APDU. Host kiểm tra quyền tài khoản, xác thực danh tính thẻ, điều phối tủ và ghi nhật ký; lệnh hợp lệ vẫn phải được chip chấp nhận. Web và Android là giao diện. PostgreSQL lưu tài khoản, tủ/lượt thuê, thanh toán và bản đồng bộ; cập nhật SQL không làm thay đổi số dư chip.

```mermaid
flowchart LR
  Web[Web kiosk / admin] --> Host[Backend tại trạm]
  App[Android người dùng] --> Host
  Host <-->|PC/SC · APDU| Chip[Applet trên chip]
  Host <--> DB[(PostgreSQL)]
  Host <--> ZP[SePay sandbox]
```

Thanh toán online thành công tạo khoản chờ nhận. Sau khi mang đúng thẻ tới trạm, xác thực thẻ/PIN và ghi chip thành công mới có số dư mới trên chip. Nhật ký thao tác và revision nhận biết trường hợp cần đối soát. Không tự nạp lại khi chưa biết lần ghi trước đã thành công hay chưa.

Thiết kế bảng, quan hệ, từ điển dữ liệu và quy tắc đối soát PostgreSQL được trình bày tại [Phân tích cơ sở dữ liệu](PHAN_TICH_CO_SO_DU_LIEU.md), kèm [sơ đồ schema](assets/database/smart_locker_public.png).

## Tổ chức source

Backend dùng `locker.features.<chức năng>`:

- `api`: controller HTTP và ánh xạ request/response.
- `application`: nghiệp vụ và điều phối thao tác.
- `domain`: quy tắc đầu vào, định dạng định danh, lỗi nghiệp vụ; độc lập Spring/JPA.
- `persistence`: entity và repository JPA.
- `infrastructure`: kết nối dịch vụ hoặc bộ công cụ kỹ thuật.

Chỉ tạo thư mục khi có lớp thuộc trách nhiệm đó. `shared` chứa cấu hình và adapter dùng chung. Liên kết giữa feature đi qua application service hoặc domain. Endpoint và schema database giữ tương thích; alias `/api/virtual-cards` còn được hỗ trợ dù tên lớp đã đổi cho đúng thẻ thực tế.

`SmartCardService` là facade được đồng bộ hóa duy nhất cho đầu đọc. `CardPinCommands`, `CardProfileCommands`, `CardWalletCommands`, `CardAdminCommands`, `CardIdentityCommands` chia trách nhiệm nhưng cùng dùng một `CardSession`. Chúng có phạm vi package và không được gọi trực tiếp từ controller. Không tách khóa theo nhóm lệnh: APDU của hai request không được xen nhau trên cùng thẻ. `CardContext` giữ nhật ký đã che dữ liệu nhạy cảm. `CardRegistrySigner` bảo vệ sổ đăng ký tại host, tách biệt khóa master trên chip.

Web dùng `src/app` khởi tạo provider/chọn trang, `src/features/<chức năng>` chứa trang, component và state, `src/core` chứa HTTP, định dạng và UI dùng chung. Core không import feature. Trang quản trị được tải riêng bằng lazy import. React Query quản lý dữ liệu server; controller kiosk giữ trạng thái giao tiếp thẻ. Không ghi PIN vào storage/log.

Android dùng:

- `app`: composition, điều hướng, ViewModel, repository tổng hợp và adapter API.
- `app/contract`: state/actions để UI các feature không phụ thuộc lớp ViewModel cụ thể.
- `features`: model và màn hình của tài khoản, thẻ, lịch sử, nạp tiền, trang chủ.
- `core`: HTTP transport, địa chỉ server, lưu phiên trong Android Keystore, design system và định dạng chung. Core không import app/feature.

`MainActivity` và applicationId giữ nguyên để APK cập nhật bản debug cùng chữ ký. Các job coroutine, kiểm tra phiên/epoch và cơ chế tránh tạo đơn trùng được giữ lại.

Applet ở `jcide-applet/src/main/java/locker`, test ở `src/test/java`. Vẫn chỉ có một applet/AID và bảy lớp; không phát sinh SIO hay applet thứ hai. Maven biên dịch bản simulator JVM, `build.ps1` dùng toolchain Java Card để sinh CAP; hai artifact có mục đích khác nhau.

## Build và quality gate

Root `pom.xml` là Maven reactor cho applet/backend. Applet là dependency **test** của backend; không đóng gói applet/JCardSim trong runtime JAR. Không đưa thư mục source applet vào compiler backend.

```powershell
# Kiểm tra cấu trúc, format web, test web, build web và test Maven
./scripts/verify.ps1

# Kiểm tra đầy đủ, đóng gói JAR/APK/CAP
./scripts/verify.ps1 -Database -Android -Package -CardKit C:/JavaCardKit

# Chạy riêng phần cần sửa
node scripts/check-architecture.mjs
npm.cmd --prefix frontend test
npm.cmd --prefix frontend run build
mvn.cmd test
mvn.cmd -pl jcide-applet test
```

`-Database` bật integration test trên PostgreSQL cấu hình sẵn, mỗi nhóm dùng schema ngẫu nhiên rồi dọn schema của chính nó. Không dùng database production để chạy test. Kiểm thử cổng dùng mock; Sandbox cần nghiệm thu riêng. Android instrumentation source được biên dịch trong gate; chạy trên thiết bị cần `connectedDebugAndroidTest` riêng.

`check-architecture.mjs` kiểm tra package khớp đường dẫn, import web tồn tại, core/domain không phụ thuộc lớp ngoài, source không lấy dependency từ tài liệu tạm và không đưa build web vào source backend. Format web dùng Prettier khóa phiên bản. Java chuẩn hóa AOSP; Kotlin dùng Kotlin style 4 spaces.

Maven lấy tài nguyên từ `frontend/dist` và dọn riêng `target/classes/static` trước khi copy để không mang theo bundle cũ. Cần build web trước Maven khi phát hành; `verify.ps1 -Package` thực hiện đúng thứ tự. `build:backend` là alias tương thích để build web và kiểm tra artifact. File sinh ra ở `dist`, `target`, `build`; không commit chúng. Không cần `BTTHLMS` hoặc `tmp` để build/test.

## Cấu hình môi trường

| Profile | Mục đích |
| --- | --- |
| `dev` (mặc định) | Phát triển, tương thích khóa ký sổ đăng ký demo hiện có |
| `prod` | Cấu hình riêng, cookie secure, bind loopback cho reverse proxy |

`ProductionConfigGuard` từ chối trộn prod/dev/sandbox, mật khẩu quản trị dưới 16 ký tự, thiếu mật khẩu DB, khóa ký mẫu/khóa dưới 32 byte. SePay hiện chỉ hỗ trợ Sandbox; guard từ chối bật merchant Sandbox trong prod. Các guard kiểm tra cấu hình, không xác nhận thanh toán chính thức đã nghiệm thu.

Trong prod cung cấp `DB_URL`, `DB_USER`, `DB_PASSWORD`, `LOCKER_ADMIN_PASSWORD`, `ADMIN_MASTER_KEY` qua môi trường hoặc secret manager. `ADMIN_MASTER_KEY` là khóa HMAC **sổ đăng ký host**. Giữ bản sao an toàn, không tự đổi khi nâng cấp: chữ ký bản ghi cũ cần khóa tương ứng. Chuyển dữ liệu demo sang khóa mới cần kế hoạch chuyển chữ ký riêng. Khóa master trên chip không đặt trong những biến này.

Backend PC/SC phục vụ trạm. Reverse proxy công khai chỉ cho phép các API tài khoản người dùng cần thiết và checkout/return thanh toán; giữ API quản trị, đầu đọc, PIN, ví, mô phỏng tủ trong mạng tin cậy. Cần TLS, firewall, phân quyền DB, sao lưu và quản lý bí mật theo môi trường. Không công khai toàn bộ cổng 7816 lên Internet. Luồng Sandbox truy vấn API không yêu cầu tunnel hoặc IPN.

Android release yêu cầu HTTPS; bản demo vẫn hiển thị SePay sandbox. Chưa bật tiền thật. Không thay đổi AID/giao thức, sửa migration đã áp dụng hoặc tự cài lại CAP lên thẻ chứa dữ liệu.

## Phạm vi nghiệm thu

Refactor giữ nghiệp vụ hiện có, thêm kiểm tra hợp đồng lỗi API và cấu hình prod. Kết quả ghi ở [báo cáo refactor](REFACTOR_REPORT.md). Cần nghiệm thu riêng trên JCVM/thẻ thật, rút thẻ/cắt nguồn, thiết bị tủ, Android và luồng thanh toán sandbox hoàn chỉnh. PBKDF2 2.048 vòng là cấu hình mô phỏng trong tài liệu v5; không suy ra đã đạt yêu cầu triển khai thực tế. Dependency backend/Android cần quy trình cập nhật và rà soát trước một đợt phát hành production.
