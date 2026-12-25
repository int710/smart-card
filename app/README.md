# KOS Smart Locker · Android

Cấu trúc source/build cập nhật 24/12/2026: [kiến trúc](../docs/ARCHITECTURE.md). Build toàn bộ bằng `./scripts/verify.ps1 -Database -Android -Package -CardKit C:/JavaCardKit` tại root; applet là module Maven riêng, web được đóng gói từ `frontend/dist`.

Applet v5: app đọc đầy đủ mã `KIOSKyyyymmddNNNNNNN`, hiển thị yêu cầu đổi PIN mặc định và chặn nạp khi chưa sẵn sàng. PIN được đổi tại trạm PC/SC, không nhập trên Android. Xem [thiết kế và hướng dẫn nâng cấp](../docs/APPLET_V5.md).

Ứng dụng Kotlin + Jetpack Compose cho chủ thẻ. Project Android được chuyển khỏi thư mục gốc vào `app/`; module Android nằm ở `app/app/`. Backend, frontend và applet vẫn ở các thư mục riêng cùng cấp với project Android.

## Mở và chạy

1. Trong Android Studio chọn **Open**, mở thư mục `smart-locker-pcsc/app` (thư mục có `settings.gradle.kts`). Dùng JDK đi kèm Android Studio để chạy Gradle.
2. Cài Android SDK Platform 37 và đồng bộ Gradle. `compileSdk = 37`, `targetSdk = 36`, `minSdk = 24` (Android 7.0 trở lên).
3. Khởi động backend hiện tại ở cổng `7816`. Tạo hồ sơ kèm tài khoản tự sinh → bàn giao mật khẩu tạm → cấp/kích hoạt thẻ tại trang quản trị như luồng hiện có.
4. Chạy module `app` trên Android Emulator hoặc thiết bị Android thật. Với tài khoản tự sinh mới, app bắt buộc đổi mật khẩu tạm sang mật khẩu mới 10–128 ký tự trước khi mở thẻ/nạp tiền. Đăng nhập bằng **tài khoản người dùng**, không dùng tài khoản quản trị hay PIN thẻ.

APK debug: `app/build/outputs/apk/debug/app-debug.apk`, tính từ thư mục project Android này.

### Địa chỉ máy chủ

Nút bánh răng ở màn hình đăng nhập, hoặc **Cá nhân → Kết nối máy chủ**, cho phép đổi địa chỉ. Đổi máy chủ sẽ xóa phiên đăng nhập cũ. Thông tin đăng nhập không được chuyển sang máy chủ mới.

- Android Emulator: mặc định `http://10.0.2.2:7816/` trỏ về máy tính đang chạy backend.
- Điện thoại qua USB: chạy `adb reverse tcp:7816 tcp:7816`, rồi nhập `http://127.0.0.1:7816/` trong bản debug.
- Điện thoại cùng Wi-Fi: nhập IP LAN của máy chạy backend, ví dụ `http://192.168.1.20:7816/`; máy chủ phải lắng nghe trên giao diện mạng đó và firewall cho phép kết nối.
- Bản release yêu cầu HTTPS có chứng chỉ hợp lệ; không bật HTTP hay bỏ qua xác minh TLS. Có thể cấu hình endpoint khi build bằng `-PlockerApiBaseUrl=https://your-server.example/`. Endpoint release mặc định để trống, cần cấu hình trước khi đăng nhập.

## Chức năng

Đã bổ sung nạp qua ZaloPay: tạo đơn trên trang chủ → mở cổng thanh toán bằng trình duyệt → kiểm tra trạng thái → nhận tiền vào chip tại trạm bằng đúng thẻ/PIN. Xem [hướng dẫn cấu hình và báo cáo](../docs/ZALOPAY_REPORT.md). Khoản đã thanh toán chờ nhận tách riêng khỏi số dư chip; app không yêu cầu PIN.

| Màn hình | Hành vi |
| --- | --- |
| Đăng nhập | Tài khoản/mật khẩu, ẩn/hiện mật khẩu, tùy chọn ghi nhớ phiên, cấu hình máy chủ |
| Trang chủ | Thẻ đang chọn, số dư đồng bộ và thời điểm đồng bộ từ chip, ẩn/hiện số tiền, tổng thu/chi trong hoạt động đã tải, hoạt động gần đây |
| Thẻ | Danh sách thẻ của chủ hồ sơ, trạng thái quản trị, thẻ lưu trữ, chi tiết thông tin đã đồng bộ, sao chép mã thẻ, truy cập lịch sử từng thẻ |
| Lịch sử | Phân trang 20 bản ghi, lọc hoạt động/biến động ví/nạp/thanh toán, trạng thái xử lý, chi tiết giao dịch và số dư trước/sau |
| Cá nhân | Hồ sơ tài khoản chỉ đọc, hướng dẫn sử dụng thẻ, máy chủ và đăng xuất |

Ứng dụng dùng API người dùng đã tồn tại, không thêm API Android riêng:

```
POST /api/user/auth/login
GET  /api/user/me
GET  /api/user/cards
GET  /api/user/cards/{cardId}/operations?page=0&size=20
POST /api/user/auth/logout
GET  /api/user/topups
POST /api/user/topups
POST /api/user/topups/{id}/refresh
```

### Ranh giới với smart card

- **Chip vẫn là dữ liệu chính.** App hiển thị bản sao đã đồng bộ trong hệ thống, không khẳng định số dư trực tiếp từ chip. Nút làm mới tải lại API, không gọi máy đọc PC/SC.
- App tạo đơn nạp ZaloPay từ xa; bước ghi tiền vào chip, thanh toán bằng số dư chip, cập nhật thông tin/ảnh, đổi hoặc đặt lại PIN thực hiện qua luồng trạm và xác minh thẻ/PIN. App không lưu PIN, ảnh chip hay khóa AES/RSA, không gọi API đột biến thẻ của máy trạm.
- Trạng thái thẻ trên app là trạng thái quản trị do API trả về. API hiện không trả số lần nhập sai PIN hoặc trạng thái PIN khóa trực tiếp từ chip; app hướng dẫn kiểm tra tại trạm, không suy đoán từ trạng thái `ACTIVE`.
- Hồ sơ tài khoản và dữ liệu cá nhân trên thẻ hiển thị ở hai phần riêng. Không hiển thị mã người dùng trên hình thẻ. Mã thẻ `KOS…` được giữ nguyên từ backend; app không tự tạo mã.
- Số dư chưa đồng bộ hiển thị “Chưa đồng bộ”, không tự chuyển thành 0. Thu/chi chỉ tính giao dịch tài chính `SUCCEEDED`; `PENDING`, `FAILED`, `UNKNOWN` không được tính là tiền đã vào/ra thành công.
- Bộ lọc lịch sử áp dụng cho các trang đã tải. Nút tải thêm vẫn xuất hiện khi trang hiện tại chưa có hoạt động phù hợp với bộ lọc.

## Phiên đăng nhập và mạng

Token ghi nhớ được mã hóa AES-256-GCM bằng khóa Android Keystore không xuất được. Địa chỉ máy chủ được dùng làm associated data để ràng buộc token với máy chủ. Không lưu mật khẩu; tắt sao lưu dữ liệu app. Phiên hết hạn hoặc API trả `401` sẽ xóa dữ liệu riêng khỏi giao diện và yêu cầu đăng nhập lại. Đăng xuất xóa token tại thiết bị, đồng thời cố gắng thu hồi trên server. Nếu mất mạng, token server còn hiệu lực đến hạn hết phiên do backend quy định.

HTTP chỉ mở trong manifest **debug** cho phòng lab. Client có giới hạn thời gian/phản hồi, không tự theo redirect mang theo bearer token, không ghi log thông tin xác thực, dùng kiểm tra chứng chỉ TLS mặc định trên bản release.

## Kiểm tra

Trong PowerShell tại thư mục project Android:

```powershell
$env:JAVA_HOME='C:/Program Files/Android/Android Studio/jbr'
./gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
./gradlew.bat :app:connectedDebugAndroidTest
```

Unit tests kiểm tra hợp đồng JSON/API, biến động tiền, địa chỉ server, token hết hạn, phân trang, đổi thẻ và xóa dữ liệu khi đăng xuất/hết phiên. Instrumentation kiểm tra form đăng nhập, ẩn số dư, dữ liệu thẻ trong modal và mã hóa Android Keystore.

`LiveBackendTest` được bỏ qua phần kết nối thật nếu không cung cấp `lockerUsername` và `lockerPassword` qua instrumentation runner arguments. Chỉ dùng tài khoản demo riêng; không commit thông tin xác thực vào mã nguồn. Test gọi đăng nhập, đọc hồ sơ/thẻ/lịch sử và đăng xuất, không sửa chip hay số dư.

### Kết quả xác nhận 12/12/2026

- Build APK debug và APK instrumentation thành công.
- **10 unit tests qua**, **8 instrumentation tests qua** trên Android 14 / API 34; gồm kiểm thử điều hướng và trạng thái chọn của thanh tab mới ở chế độ tối.
- Luồng giao diện thật: đăng nhập tài khoản demo → ví → thẻ → lịch sử → hồ sơ → đăng xuất.
- Kiểm tra API thật: hồ sơ đúng chủ tài khoản, 2 thẻ liên kết, 14 hoạt động của thẻ demo được kiểm tra; số dư đồng bộ 97.500đ. Không phát sinh lệnh thay đổi chip hoặc giao dịch tiền.
- Kiểm tra Keystore: token không xuất hiện dưới dạng rõ trong preferences; thay địa chỉ máy chủ khiến ciphertext cũ không đọc được.
- Lint: **0 lỗi**, còn cảnh báo về phiên bản thư viện, tài nguyên chưa dùng và quy ước mã nguồn; không coi đây là bản đã phát hành lên cửa hàng.

Log và ảnh chụp của lượt chạy nằm trong `test-artifacts/` tại máy phát triển, được loại khỏi kiểm soát phiên bản. Để chạy lại toàn bộ ca không dùng tài khoản thật, dùng `connectedDebugAndroidTest`; các ca cần tài khoản demo sẽ được bỏ qua nếu thiếu tham số.

Bản UI xanh dương có log xác nhận `OK (8 tests)` và ảnh chụp trong `test-artifacts/ios-blue-final/`: `02-home.png` là ví sáng với tài khoản demo qua API thật; `06-dark-home.png` là ví tối với dữ liệu mẫu của kiểm thử giao diện. Bộ kiểm thử bao gồm ẩn số tiền, đóng chi tiết thẻ khi đăng xuất, trạng thái giao dịch thất bại, các tab và phiên đăng nhập.

Mẫu thẻ đồng bộ với web đã được build và xác nhận lại **8/8 instrumentation tests qua**. Log mới tại `test-artifacts/web-card/instrumentation.txt`; ảnh đăng nhập, trang chủ, danh sách thẻ và chế độ tối tại `test-artifacts/web-card/screenshots/`. Các kiểm tra mã thẻ dùng định dạng nhóm 4 ký tự trên mặt thẻ; mã hồ sơ vẫn được kiểm tra không xuất hiện trên mặt thẻ.

## Thiết kế

Giao diện hiện tại lấy cảm hứng từ iOS / Liquid Glass, triển khai riêng bằng Jetpack Compose trên Android: xanh dương chủ đạo, thanh tab nổi dạng capsule có trạng thái chọn chuyển màu nhẹ, nền sáng có ánh xanh, nút tròn và các nhóm nội dung bo mềm. Màu chữ, nền, số tiền và trạng thái thích ứng với giao diện sáng/tối.

Mặt thẻ dùng chung `MemberCard.kt` tại trang chủ, danh sách thẻ và hình minh họa đăng nhập, đối chiếu với `frontend/src/features/card/components/CardVisual.jsx` và CSS `.cardvis`: nền navy/ánh cyan, dấu SL, SMART LOCKER / MEMBER CARD, chip vàng, biểu tượng không tiếp xúc, tên chủ thẻ viết hoa và mã thẻ cùng hàng số dư. Mã thẻ được chia nhóm 4 ký tự khi hiển thị; dữ liệu, sao chép và API tiếp tục dùng mã gốc. Mã hồ sơ không xuất hiện trên mặt thẻ. Trạng thái trên app lấy từ vòng đời quản trị của thẻ do API trả về; thời điểm đồng bộ được hiển thị bên ngoài thẻ.

Tham khảo [Materials](https://developer.apple.com/design/human-interface-guidelines/materials) và [Tab bars](https://developer.apple.com/design/human-interface-guidelines/tab-bars) trong hướng dẫn thiết kế Apple. Hiệu ứng kính được mô phỏng bằng lớp màu bán trong suốt, viền và ánh sáng, ưu tiên ở điều hướng/điều khiển. Các phần dữ liệu giữ nền rõ, dễ đọc; không dùng blur toàn màn hình hay animation chạy liên tục. Đây là giao diện Compose lấy cảm hứng từ iOS, không phải thành phần Liquid Glass gốc của UIKit.

Bản khởi đầu tham khảo bố cục Material Android trong [Android app. Free template — Sasha](https://www.figma.com/community/file/1185964628660799682/android-app-free-template), công bố theo CC BY 4.0. Asset và logo trong ứng dụng được triển khai riêng.
