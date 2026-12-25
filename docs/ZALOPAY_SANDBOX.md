# Demo ZaloPay Sandbox

Nhánh `feature/mobile-zalopay-topup`. Dùng merchant thử nghiệm công khai **2554** tại [ZaloPay – Bắt đầu, mục VI](https://developer.zalopay.vn/v2/start/). Không cần đăng ký merchant riêng để bắt đầu thử. Bộ khóa mẫu nằm trong profile `zalopay-sandbox`; profile mặc định vẫn yêu cầu cấu hình riêng. Không dùng profile này cho tiền thật.

## Chạy tại máy phát triển

Yêu cầu Java 17+, Node.js, PostgreSQL đã cấu hình trong `backend/application-local.properties` và `cloudflared` trong PATH. Máy hiện tại đã có các công cụ này.

Tại thư mục gốc:

```powershell
./scripts/start-zalopay-sandbox.ps1
```

Script tự build web và đóng gói backend kèm kiểm thử trước khi mở proxy tại `127.0.0.1:7817`, tạo Cloudflare Quick Tunnel HTTPS và khởi động backend tại `7816` với merchant 2554. Dùng `-SkipBuild` nếu vừa build xong. Chỉ hai đường dẫn thanh toán được công khai: POST callback và GET trang quay về. App/kiosk tiếp tục dùng backend local/LAN/USB. Giữ cửa sổ chạy; Ctrl+C dừng demo và hai tiến trình phụ. Cổng 7816/7817 đang bị chiếm sẽ được báo lỗi, không tự tắt ứng dụng khác.

Chạy JAR thông thường hoặc chỉ bật profile `zalopay-sandbox` chưa tạo tunnel và chưa điền hai URL HTTPS nên có thể vẫn báo ZaloPay chưa sẵn sàng. Dùng script trên cho demo chưa có merchant riêng; script truyền bộ cấu hình mẫu và URL mới qua dòng lệnh để tránh cấu hình local cũ ghi đè. Truy cập quản trị trực tiếp tại `http://localhost:7816/admin`; kiosk đã ẩn link quản trị trên header.

URL được tạo mới sau mỗi lần chạy, lưu trong `.sandbox/endpoints.json`; log tunnel nằm cùng thư mục. Các đơn cũ vẫn giữ callback/redirect URL cũ nên nên hoàn tất demo trước khi dừng tunnel. Đơn chưa rõ kết quả có thể dùng nút **Kiểm tra đơn** để backend truy vấn ZaloPay trực tiếp.

## Điện thoại

1. Cài **ZaloPay Sandbox** trên điện thoại thật theo [hướng dẫn chính thức](https://docs.zalopay.vn/docs/developer-tools/test-instructions/test-wallets/). Đăng nhập/đăng ký, OTP thử nghiệm `111111`, đặt mật khẩu thanh toán. Làm theo yêu cầu của ứng dụng nếu có bước xác minh.
2. Nạp tiền thử qua công cụ trên trang hướng dẫn. Chỉ dùng ví/thẻ thử nghiệm trong môi trường sandbox.
3. Cài APK `app/app/build/outputs/apk/debug/app-debug.apk` của Smart Locker.
4. Với điện thoại USB bật USB debugging: chạy `adb reverse tcp:7816 tcp:7816`, đặt máy chủ Smart Locker là `http://127.0.0.1:7816/`. Emulator dùng `http://10.0.2.2:7816/`; điện thoại Wi-Fi dùng IP LAN của máy backend.

## Kịch bản demo

1. Đăng nhập Smart Locker bằng tài khoản demo có thẻ ACTIVE. Chọn thẻ và tạo đơn 1.000đ.
2. Bấm **Mở thanh toán**, hoàn tất thanh toán bằng ví sandbox. Quay về app và **Kiểm tra đơn**: phải thấy đã thanh toán, chờ nhận tại trạm.
3. Tại `http://localhost:7816`, kết nối đúng thẻ trong JCIDE/PCSC. Tab Ví → kiểm tra khoản chờ → PIN → nhận vào thẻ → PIN.
4. Làm mới app để xem số dư chip đã đồng bộ và TOPUP. Bấm nhận lại cùng đơn phải bị chặn.

Không cài lại applet đang giữ dữ liệu trong quá trình demo. Tiền thanh toán online và số dư chip là hai trạng thái riêng; nhận tiền tại trạm mới làm tăng số dư chip.

## Kiểm tra kết nối cổng thật, chưa thanh toán

Trong cửa sổ PowerShell khác khi demo đang chạy:

```powershell
$endpoints = Get-Content .sandbox/endpoints.json -Raw | ConvertFrom-Json
$env:ZALOPAY_CALLBACK_URL = $endpoints.callbackUrl
$env:ZALOPAY_RETURN_URL = $endpoints.returnUrl
$env:ZALOPAY_RUN_SANDBOX_TEST = 'true'
mvn.cmd '-Dtest=ZaloPaySandboxSmokeTest' '-Dsurefire.failIfNoSpecifiedTests=false' test
Remove-Item Env:ZALOPAY_RUN_SANDBOX_TEST
```

Bài kiểm tra gọi chính lớp gateway của backend: tạo một đơn sandbox 1.000đ, xác nhận URL thanh toán hợp lệ và truy vấn trạng thái chưa trả. Đơn này không gắn với tài khoản/thẻ của hệ thống; **không thanh toán đơn probe**. Kết quả lưu tại `backend/target/zalopay-sandbox-probe.json`. Đây chỉ là kiểm tra tạo/truy vấn, không thay thế demo thanh toán trên ví thật của sandbox.

Kiểm tra proxy: `node --test scripts/zalopay-public-proxy.test.mjs`.

## Kiểm tra lại ngày 26/12/2026

- Đối chiếu [merchant dùng thử](https://developer.zalopay.vn/v2/start/) và [API v2 tạo đơn, callback, truy vấn](https://developer.zalopay.vn/v2/general/overview.html): tiếp tục dùng AppID 2554 với bộ khóa sandbox công khai, không cần merchant riêng cho demo.
- Chạy script từ root: build web và JAR thành công, backend kết nối PostgreSQL và khởi động với profile `zalopay-sandbox,dev`; schema đã ở V12.
- Web 33/33 kiểm thử đạt; applet 14/14 đạt; backend 59 kiểm thử mặc định đạt. Bật riêng thêm 27 kiểm thử (26 tích hợp PostgreSQL và 1 gọi sandbox thật): tất cả đạt.
- Gateway tạo đơn thử 1.000đ trả `return_code=1`, truy vấn đơn chưa thanh toán trả `return_code=3`. Kiosk local và trang quay về HTTPS trả 200; callback sai chữ ký trả `return_code=2`. Proxy 1/1 kiểm thử đạt.
- Chưa thực hiện thanh toán trên ví điện thoại và nhận tiền lên thẻ thật trong lần kiểm tra này. Không thanh toán đơn probe; tạo đơn từ tài khoản Smart Locker để demo trọn luồng.

## Kết quả xác minh ngày 24/12/2026

- Backend đóng gói thành công, 58 bài kiểm tra đạt (bao gồm PostgreSQL với schema riêng và applet simulator); 1 bài gọi cổng thật mặc định được bỏ qua.
- Bật riêng bài gọi sandbox thật: **1/1 đạt**, merchant 2554 tạo đơn 1.000đ trả `return_code=1`, truy vấn đơn chưa thanh toán trả `return_code=3`. Không phát sinh thanh toán.
- Backend demo khởi động thành công với profile sandbox; Flyway cập nhật database phát triển từ V9 lên V10.
- Truy cập trang quay về qua HTTPS tunnel trả 200; callback sai chữ ký trả `return_code=2`. `/admin` và `/api/user/cards` trên tunnel trả 404.
- Kiểm tra proxy 1/1 đạt, frontend 27/27 đạt. Android assembleDebug, 13/13 unit tests và lint hoàn tất, 0 lỗi lint/35 cảnh báo.
- Chưa có điện thoại kết nối qua ADB. Chưa chạy thanh toán ví sandbox → callback hợp lệ → nhận tiền trên thẻ PC/SC trong cùng kịch bản thực tế; cần người dùng thực hiện phần ví sandbox/PIN.

## Rà soát mã nguồn cùng ngày

- Đối soát khi người dùng đọc dữ liệu chỉ xét tài khoản/thẻ/đơn liên quan; tác vụ nền và trang quản trị vẫn đối soát toàn hệ thống.
- Lịch truy vấn ưu tiên đơn chưa kiểm tra hoặc lâu chưa kiểm tra, tối đa 10 đơn/lượt; bỏ qua đơn vừa kiểm tra trong một phút.
- Phiên PIN luôn được đóng sau khi xác minh thành công, kể cả khi đơn đã nhận hoặc đang chờ đối soát.
- Cấu hình sandbox lấy từ một file profile; gateway tái sử dụng dữ liệu cấu hình bất biến, Android ghi nhớ danh sách đơn theo thẻ để tránh lọc lại khi nhập tiền.
- Comment tại các quy tắc nghiệp vụ và chỗ xử lý đồng thời được viết bằng tiếng Việt.
- Sau chỉnh sửa: backend **62 bài đạt**, 1 bài gọi sandbox mặc định bỏ qua; đóng gói JAR thành công. Android **13/13** unit tests, assembleDebug và lint thành công; proxy **1/1** đạt. Chưa đo benchmark tải lớn nên không đưa ra tỷ lệ tăng tốc.
