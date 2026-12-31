# Hồ sơ tài khoản và dữ liệu smart card

Cấu trúc source/build cập nhật 24/12/2026: [kiến trúc](../docs/ARCHITECTURE.md). Build toàn bộ bằng `./scripts/verify.ps1 -Database -Android -Package -CardKit C:/JavaCardKit` tại root; applet là module Maven riêng, web được đóng gói từ `frontend/dist`.

## Quy tắc dữ liệu

- Hồ sơ liên kết tài khoản trong `user_profiles`/`user_accounts` là riêng: dùng cấp phát, đăng nhập, liên kết quyền sở hữu. Không tự đổi hồ sơ này khi chủ thẻ sửa dữ liệu chip.
- Smart card là nguồn chính cho thông tin đang có trên thẻ, PIN và số dư. SQL giữ bản đồng bộ, nhật ký thao tác và lịch sử thuê; không thể dùng SQL thay cho xác minh PIN hay ghi chip.
- Cố định sau cấp phát: mã KOS/ID chip, mã hồ sơ trên thẻ, họ tên, ngày sinh và liên kết chủ sở hữu. Ảnh cập nhật riêng sau quét thẻ + PIN, JPEG tối đa4096 byte và lưu AES trên chip.
- Được sửa: quê quán `quequan` (64 byte UTF-8), điện thoại `phone` (để trống hoặc đúng 10 chữ số), email `email` (64 byte).
- Không dùng địa chỉ liên hệ/tạm trú và liên hệ khẩn cấp. Frontend/API/applet mới không cung cấp các field này. Các cột SQL cũ được giữ để bảo toàn dữ liệu lịch sử, không được đọc/ghi bởi luồng hiện hành.

## Xem dữ liệu thẻ đã đồng bộ

- Backend lưu ảnh và thông tin liên hệ từ cùng một lần đọc chip trong một giao dịch SQL. Lần đọc nhanh bỏ qua ảnh sẽ giữ ảnh đã lưu.
- `GET /api/user/cards` trả về ảnh JPEG Base64 trong trường `anh` cùng `queQuan`, `phone` và `email` của từng thẻ thuộc tài khoản. Android hiển thị theo mã thẻ đang xem trong **Chi tiết thẻ** và **Tài khoản**. Nút làm mới lấy dữ liệu mới nhất từ máy chủ.
- Trong quản trị, **Hồ sơ người dùng → Chi tiết** hiển thị hồ sơ tài khoản riêng với từng thẻ liên kết chưa lưu trữ. **Cấp phát thẻ** và **Lưu trữ thẻ** lấy ảnh cùng thông tin liên hệ từ `GET /api/admin/cards/{cardId}` với khóa quê quán là `quequan`.
- Màn hình chi tiết quản trị tải lại khi bấm **Làm mới**, khi quay lại tab và mỗi 30 giây khi tab hiển thị. Việc này chỉ đọc dữ liệu máy chủ. Để đọc lại chip, xác minh PIN tại trạm và chọn **Đọc hồ sơ và ảnh**.

## Tài khoản tự sinh và cấp phát (bản hiện tại)

1. Admin tạo hồ sơ qua POST `/api/admin/profiles`; backend tạo hồ sơ và tài khoản trong cùng transaction. Response có `profile` và `credentials` gồm `username`, `temporaryPassword`. Không có form nhập tài khoản thủ công.
2. Username là mã hồ sơ chuyển chữ thường; mật khẩu tạm ngẫu nhiên riêng, chỉ trả khi tạo. SQL chỉ lưu hash. Hồ sơ cũ chưa có tài khoản dùng POST `/api/admin/profiles/{code}/account` với body trống để sinh tự động.
3. Login trả `profile.passwordChangeRequired=true` cho tài khoản mới. GET `/api/user/me` và logout vẫn dùng được; các API nghiệp vụ gọi authenticate sẽ trả 403 cho đến khi đổi mật khẩu.
4. POST `/api/user/auth/change-password` dùng Bearer token, body `currentPassword`, `newPassword`. Mật khẩu mới 10–128 ký tự và khác mật khẩu cũ. Đổi thành công xóa mọi token cũ, trả phiên mới cùng profile không còn yêu cầu đổi. Android và web có màn hình bắt buộc; khôi phục phiên chưa đổi vẫn bị chặn.
5. Migration V13 giữ `password_change_required=false` cho tài khoản đã có trước nâng cấp, không tự đổi mật khẩu cũ.
6. Đặt thẻ trắng applet v5 vào PC/SC, chọn hồ sơ có tài khoản và cấp thẻ. Backend cấp ID `KIOSK` + `yyyyMMdd` + 7 chữ số thứ tự toàn hệ thống; người dùng nhận PIN mặc định ngẫu nhiên 6 chữ số và bắt buộc đổi PIN 4–8 chữ số tại kiosk trước khi sử dụng.
7. Mật khẩu đăng nhập và PIN thẻ là hai thông tin độc lập. Cấp phát gián đoạn chỉ tiếp tục với đúng hồ sơ/ID/chip đang cấp. Xem [hướng dẫn A–Z](../docs/HUONG_DAN_SU_DUNG_A_Z.md) và [applet v5](../docs/APPLET_V5.md).

## Cập nhật tại trạm

Trang chủ chia 4 tab: Thuê & trả tủ, Thông tin thẻ, Ví trên thẻ, Tài khoản. Đầu đọc và mục xác minh PIN nằm ở cột bên cạnh.

1. Quét thẻ và xác minh PIN; trạm đọc thông tin trực tiếp từ chip.
2. Trong Thông tin thẻ, trường định danh luôn disabled. Ba trường quê quán/điện thoại/email chỉ mở khi đã xác minh và đọc được hồ sơ.
3. Nhập đủ ba trường (chuỗi rỗng để xóa trường tùy chọn) rồi lưu bằng phiên đã xác minh, không nhập lại PIN.
4. Backend kiểm tra danh sách field, định dạng, giới hạn byte, phiên bản firmware và trạng thái phiên PIN trên chip.
5. INS 16 ghi cả ba trường và revision trong một Java Card transaction; sau đó backend đọc lại dữ liệu chip rồi cập nhật bản lưu SQL. Không ghi hồ sơ tài khoản.
6. Giữ phiên đã xác minh sau đọc/lưu và sau giao dịch thành công. Rút/ngắt/đổi thẻ hoặc kết thúc xác minh sẽ cần xác minh lại; lỗi giao dịch có thể đóng phiên.

PUT /api/profile tại trạm và hai alias cập nhật của tài khoản hiện có đều dùng chung quy tắc `quequan`, `phone`, `email`; field ngoài danh sách bị từ chối. Đăng nhập tài khoản không thay cho thẻ/PIN. Tab tài khoản chỉ xem dữ liệu đã đồng bộ và hướng dẫn về tab Thông tin thẻ khi muốn sửa.

Chữ ký hồ sơ cấp phát dùng quê quán tại lúc phát hành (`issued_hometown`), tách khỏi quê quán hiện hành đọc từ chip. Migration V7 sao lưu giá trị cũ để thay đổi quê quán hợp lệ không gây lỗi chữ ký. Đây là HMAC bản lưu, không phải bằng chứng xác thực mật mã chip.

## Applet / JCIDE

- Source chính: `jcide-applet/src/main/java/locker/LockerCardApplet.java`.
- Build: `./jcide-applet/build.ps1`; CAP: `jcide-applet/build/locker/javacard/locker.cap`.
- SDK mặc định C:/JavaCardKit; Java Card 2.2.2. Package AID F0010203040506, applet AID F001020304050600.
- Giao thức mới trả 0400 qua INS 0D. INS 16 payload: ba byte độ dài quê quán/điện thoại/email rồi nội dung UTF-8 theo đúng thứ tự, không thêm PIN vào payload. Xác minh PIN bằng INS 02 trước đó.
- Field 7/8 bị từ chối ngay trên applet. INS 10 không ghi được mã hồ sơ/họ tên/ngày sinh sau cấp. Ảnh dùng PUT /api/profile/photo, các lệnh BEGIN/WRITE/COMMIT INS12 và READ INS13, khối128 byte.
- Source/build thành công không tự cập nhật JCVM đang chạy. Applet giao thức2/3 còn đọc theo luồng tương thích; giao dịch mới, cập nhật và cấp thẻ mới yêu cầu CAP giao thức4 có khóa RSA ghim và bị từ chối trước ghi nếu chưa tương thích.
- Nạp lại applet có thể xóa ID, PIN, số dư và hồ sơ đang nằm trong simulator. Không nạp đè thẻ đang dùng chỉ để đổi chính sách nếu chưa chốt xử lý dữ liệu với chủ hệ thống.

Khóa/mở khóa/thu hồi/khôi phục/reset PIN vẫn dùng khóa quản trị riêng từng thẻ; không đổi số dư hay chủ sở hữu. Reset PIN tạo mã kích hoạt mới. PIN mới phải khác PIN cũ, xác nhận khớp; kiểm tra UI/backend/applet. Xóa thẻ là xóa mềm sau thu hồi, giữ lịch sử và mã đã cấp.

## Kiểm chứng và phạm vi

Bộ kiểm thử backend/API đạt, gồm validation field/UTF-8, chặn thiếu thẻ, chặn firmware cũ trước ghi, ghi/đọc lại chip giả lập, tái sử dụng và kết thúc phiên PIN, quyền chủ sở hữu, chữ ký sau đổi quê quán và migration. PostgreSQL test dùng schema riêng và tự dọn. Frontend build và converter CAP thành công (0 errors, 0 warnings). Những kiểm thử này không thay thế thử nghiệm trên thẻ phần cứng thật.

Android và API dành riêng cho Android nằm ngoài phạm vi. PC/SC hiện chưa có secure messaging và backend dùng một phiên đầu đọc chung; chưa phải thiết kế nhiều trạm độc lập.

## Modal PIN và bàn phím mô phỏng

- Nhập PIN khi kết nối thẻ, thanh toán, nạp tiền (gồm nhận SePay) và lấy đồ. Đọc/sửa hồ sơ, ảnh, xem số dư và xem khoản chờ dùng phiên đã xác minh. Mọi lần lấy đồ đều yêu cầu PIN mới trong request, kể cả khi không thu thêm phí. Đổi PIN mặc định bắt buộc trước khi mở chức năng; đổi PIN chủ động vẫn cần PIN hiện tại và PIN mới.
- Không có ô nhập PIN bằng bàn phím máy tính hoặc dán. Bấm mỗi phím số thêm đúng một số; ⌫ xóa một số, Xóa hết xóa toàn bộ. Hiển thị rõ số chữ số, không vẽ PIN giả khi đang rỗng.
- Enter/Space không kích hoạt lặp lại phím số đang focus. Đang gửi yêu cầu thì khóa phím, xác nhận và hủy; có chốt chặn gửi lặp ngay cả trước khi React render trạng thái mới.
- Đóng/mở modal, đổi thẻ hoặc đổi bước thì bàn phím được xóa. PIN mới phải khác PIN hiện tại và xác nhận khớp; mã kích hoạt gồm 6 số.
- Kiểm thử frontend: `cd frontend; npm run test:pin` (25 ca: logic phím, xử lý ảnh và component/lifecycle/thao tác tủ trong StrictMode). Fixture UI chỉ chạy bằng Vite dev tại `/tests/pin-pad.html`, không gọi backend/PCSC và không đóng gói vào bản production. Đã kiểm tra bấm 1 ba lần rồi xóa hai lần còn đúng một số, Enter không thêm số, bấm xác nhận hai lần chỉ gửi một yêu cầu mô phỏng.

### Sửa ổn định modal

Dialog sử dụng `<dialog>.showModal()` của trình duyệt; không tự bật/tắt `inert` trên toàn bộ root. Bấm nền ngoài không đóng dialog: dùng Hủy hoặc Escape (khóa khi đang xử lý). Bỏ ép focus về vùng chấm PIN trên mỗi phím, bỏ animation trượt và backdrop blur; giữ khoảng trống scrollbar để không xô lệch bố cục. Nút xem ví trên thẻ không khởi tạo thao tác kéo thẻ khi bấm.

Kiểm thử component tái hiện bản cũ đóng khi bấm nền và kéo focus khỏi phím. Sau sửa: 20 vòng mở/đóng, 20 vòng qua controller thực, không dựng lại dialog khi đổi số, không gửi lặp và không để root bị khóa. Kiểm tra Chrome trên fixture cô lập: bấm mở hai lần nhanh và bấm nền vẫn giữ dialog; bấm 111 rồi xóa hai lần còn một số, vị trí phím/dialog giữ nguyên.

## Trạng thái khóa PIN trong quản trị

Cấp phát thẻ, kho lưu trữ và chi tiết thẻ hiển thị riêng trạng thái vòng đời và trạng thái PIN: chưa kiểm tra, chưa tạo, chưa bị khóa (còn N/3 lần thử), khóa do sai PIN. Có bộ lọc PIN trong danh sách cấp phát. Trạng thái này là lần đọc gần nhất từ chip, kèm thời gian kiểm tra, không phải trạng thái trực tiếp khi thẻ nằm ngoài đầu đọc.

Migration V8 thêm pin_created, pin_tries_remaining và pin_checked_at, ban đầu để null. Không suy ra trạng thái từ failed_pin_attempts cũ. Backend đọc INS 04 khi kết nối/chẩn đoán, sau xác minh thành công/thất bại và sau thao tác quản trị; chỉ ghi nhận cho mã thẻ đã đăng ký. Chẩn đoán đọc được cả thẻ khóa quản trị/thu hồi, không cần nhập PIN và không tự mở khóa. Bộ đếm lỗi mã kích hoạt/khóa quản trị không được dùng làm bộ đếm PIN.

Mở khóa quản trị không mở khóa PIN. Đặt lại PIN trên đúng applet mới khôi phục bộ đếm và đưa thẻ về chờ kích hoạt; trạng thái quản trị SQL không thay thế quyết định của chip.

## Minh họa thao tác tủ

Mã thẻ và số dư nằm cùng hàng trên hình thẻ; chỉ hiển thị ký hiệu đ từ giá tiền, không lặp nhãn VND.

Sơ đồ tủ hiển thị số ngăn, cỡ S/M/L, biểu phí và trạng thái trống/đang sử dụng/của bạn. Chỉ chọn được tủ đúng quyền và loại thao tác. Cửa không tự mở chỉ vì chọn tủ hoặc PIN sai.

Sau khi backend xác nhận gửi/lấy đồ thành công, modal mới bắt đầu minh họa: mở khóa → mở cửa → người dùng bấm cất/lấy đồ → túi di chuyển → bấm đóng cửa → hoàn tất. Ngăn tương ứng trên sơ đồ cũng mở/đóng theo minh họa. Đây là hình hướng dẫn, không phải dữ liệu cảm biến cửa. Các nút minh họa không gọi giao dịch tiền thêm lần nữa. Có thể bỏ qua minh họa; tùy chọn giảm chuyển động được tôn trọng. Đổi thẻ/kết thúc phiên xóa trạng thái minh họa.

Fixture `/tests/locker-motion.html` chỉ chạy trong Vite dev, dùng API adapter trong bộ nhớ và không gửi request xuống backend/PCSC. Không đóng gói fixture này vào production.

## AES/RSA và ảnh — phiên bản4

Thiết kế, lý thuyết, cấu trúc record, APDU, giới hạn và kết quả demo JCVM được trình bày tại [SMART_CARD_AES_RSA_PLAN.md](SMART_CARD_AES_RSA_PLAN.md). Đã chạy cấp thẻ, ảnh AES, đổi/reset PIN, RSA nạp/thanh toán và quản trị trên JCVM thực. Chưa có secure messaging/xác thực terminal; chưa phải ví tiền thật production.

## Hợp đồng API cho phiên PIN tại trạm

- `POST /api/pin/verify`: nhận `{pin}` khi mở phiên; không lưu hay tự phát lại PIN trên trình duyệt.
- `PUT /api/profile`: chỉ `{quequan,phone,email}`; `PUT /api/profile/photo`: chỉ `{anh}`. Đều đòi phiên PIN còn hiệu lực của thẻ đang cắm và vẫn ghi/đọc lại từ chip.
- `POST /api/user/cards/{id}/sync` và `/api/admin/cards/sync-connected`: body `{}`, dùng phiên có sẵn, giữ kiểm tra owner/admin và đúng thẻ.
- `POST /api/wallet/topups/pending`: chỉ `{cardId}`, cần phiên đã xác minh của đúng thẻ; `/claim` tiếp tục nhận `{cardId,pin}` cho từng lần nạp.
- Nạp/thanh toán trực tiếp, thuê tủ và mọi lần lấy đồ đều xác minh PIN trong request giao dịch. Backend kiểm tra đúng chủ thẻ, PIN rồi mới bắt đầu trả tủ; phí bằng 0 không gửi lệnh trừ tiền nhưng vẫn cần PIN.
- Applet, số vòng PBKDF2, AES và chứng minh RSA không thay đổi; không cần nạp CAP mới cho thay đổi luồng phiên này.

### Hết hạn phiên do không thao tác

Mặc định **120 giây**, cấu hình bằng `LOCKER_PIN_IDLE_TIMEOUT_SECONDS` hoặc `locker.pcsc.pin-idle-timeout-seconds` (1–3600 giây). Đây là phiên PIN của thẻ, độc lập phiên đăng nhập tài khoản/admin.

- Backend dùng đồng hồ đơn điệu, kiểm tra hạn trước APDU và có tác vụ mỗi giây gửi INS05 khi hết hạn. Không xác nhận được logout thì ngắt kết nối để buộc xác minh lại. Tác vụ lập lịch có hai luồng để kiểm tra hết hạn không chờ truy vấn cổng thanh toán.
- Đọc trạng thái/đầu đọc và tự tải sơ đồ tủ không gia hạn phiên. Thao tác đọc/ghi dữ liệu có bảo vệ và tương tác người dùng mới gia hạn.
- `pinSession` trong phản hồi/status chứa `id`, `idleTimeoutMs`, `remainingMs`; không chứa PIN. `POST /api/pin/activity` nhận `{cardId,sessionId}`, chỉ gia hạn đúng phiên còn hiệu lực. Yêu cầu cũ không mở lại được phiên đã hết hạn.
- UI ghi nhận bấm/chạm, phím và cuộn, gửi cập nhật hoạt động có giới hạn tần suất. Hết hạn sẽ đóng cửa sổ đang chờ, xóa dữ liệu thẻ đang hiển thị và khóa chức năng. `POST /api/pin/session/end` kết thúc đúng `{cardId,sessionId}`; phản hồi cũ không được mở lại phiên giao diện.
- Khi quay lại tab sau khi trình duyệt tạm dừng, kiểm tra hạn trước thao tác. Không hủy hoặc gửi lại giao dịch tiền đang chạy; sau thao tác hoàn tất, thời gian chờ được tính tiếp. Applet và các tham số mật mã giữ nguyên.
