# Smart Locker - applet v5

Ngày hoàn thiện: 24/12/2026. Mã nguồn chính ở `jcide-applet/src/main/java/locker/`. Bản này thay đổi cách cấp PIN và định dạng định danh trên chip; không tự cài lại lên thẻ/JCVM đang có dữ liệu. Cấu trúc/build sau refactor: [kiến trúc](ARCHITECTURE.md), [kết quả kiểm tra](REFACTOR_REPORT.md).

## Căn cứ tài liệu và lựa chọn cấu trúc

| Tài liệu tham khảo đã đối chiếu (lưu ngoài project) | Áp dụng vào project |
| --- | --- |
| `bai3-gioithieuvengonngujavatrongjavacard.pdf`, các phần kiểu dữ liệu/mảng | Dùng byte/short, mảng một chiều, giữ tương thích Java Card 2.2.2 |
| `baithuchanhso2-cacdoituongtrongjavacard.pdf`, phần 2.1-2.2 | Phân biệt persistent/transient; giữ plaintext và dữ liệu phiên trong RAM |
| `baithuchanhso3-thaotacnguyentovagiaodich.pdf`, phần 3.1-3.2 | Transaction cho trạng thái/revision; bank dự phòng cho dữ liệu lớn |
| `baithuchanhso4-phuongthucinstall.pdf`, phần 4.1-4.3 | Cấp phát đối tượng lúc install; thiếu tài nguyên thì cài đặt thất bại, không đăng ký một instance khởi tạo dở |
| `baithuchanhso5-chiasedoituonggiuacacapplet.pdf`, phần 5.1-5.3 | Chưa có yêu cầu giao tiếp giữa ứng dụng độc lập nên không tạo nhiều applet/SIO |
| `baithuchanhso6-matmatrongjavacard.pdf`, phần 6.1-6.4 | Dùng MessageDigest, Signature/Cipher, KeyPair và RandomData của Java Card |

Giữ **một applet được cài, bảy lớp trong cùng package**. Chia lớp Java để bảo trì không đồng nghĩa chia thành nhiều applet/AID.

| Lớp | Trách nhiệm |
| --- | --- |
| `LockerCardApplet` | Entry point, điều phối APDU, cấp phát, PIN, vòng đời và quyền quản trị |
| `CardProtocol` | Phiên bản, nhận APDU, quy tắc định danh/UTF-8/liên hệ, tăng revision |
| `CardData` | Hồ sơ, liên hệ, ảnh và các bank lưu dữ liệu |
| `CardWallet` | Số dư 32 bit không dấu, kiểm tra tràn/thiếu tiền, commit số dư |
| `CardVault` | Master key, bọc khóa theo PIN/phục hồi, mã hóa record |
| `CardHmac` | HMAC-SHA256 tương thích JCVM hiện tại |
| `CardIdentity` | Khóa RSA của thẻ và phản hồi challenge |

Không tạo đối tượng mới trong `process()` hay các handler APDU. Các đối tượng mật mã và bộ đệm được tạo trong install rồi tái sử dụng. Comment tại các quy tắc nghiệp vụ dùng tiếng Việt.

## Cấp thẻ và bắt buộc đổi PIN

1. Admin tạo hồ sơ và tài khoản. Backend giữ chỗ một mã thẻ chưa từng cấp.
2. Backend sinh **PIN mặc định ngẫu nhiên 6 chữ số riêng cho lần cấp thẻ** bằng SecureRandom; không dùng chung `123456` cho mọi thẻ. PIN ngẫu nhiên không có yêu cầu phải khác PIN mặc định của mọi thẻ khác.
3. Ghi mã, thông tin gốc, khóa quản trị riêng và PIN mặc định xuống thẻ trắng; ghim public key RSA trong phiên cấp phát được quản trị cho phép.
4. Chip có PIN ngay khi cấp nhưng ở trạng thái `PIN_CHANGE_REQUIRED` (giá trị 1, API vẫn dùng tên vòng đời `ISSUED_INACTIVE`). `pin.created=true`, `pin.changeRequired=true`. Đọc hồ sơ/số dư, cập nhật và giao dịch đều bị chặn.
5. Người dùng nhập PIN mặc định, chọn PIN mới 4-8 chữ số khác PIN mặc định, xác nhận lại. Chỉ khi kiểm tra thành công chip mới chuyển ACTIVE.
6. Phiên PIN đóng sau đổi PIN; xác minh bằng PIN mới để tiếp tục. Ba lần nhập sai PIN trên chip sẽ khóa PIN.

Web có bước **Đổi PIN lần đầu**, không mở bàn phím xác minh thông thường khi còn bắt buộc đổi PIN. Android hiển thị yêu cầu mang thẻ tới trạm và chặn tạo đơn nạp cho thẻ chưa sẵn sàng.

PIN mặc định tạm thời nằm trong cột lịch sử `activation_otp` để có thể tiếp tục cấp phát dở; trong code/API quản trị gọi là `defaultPin`. Nó chỉ trả về cho admin khi thẻ đang cấp/chờ đổi PIN, được xóa sau khi chuyển ACTIVE. **PIN cá nhân không được lưu trong SQL**. API người dùng không trả PIN mặc định. APDU chứa PIN/khóa/dữ liệu cá nhân được che trong log.

`POST /api/pin/create` nhận `{defaultPin,pin}` để đổi PIN lần đầu. Trường `otp` cũ vẫn là alias cho client giao thức cũ; không được gửi đồng thời hai trường. Nhật ký vẫn giữ loại `PIN_CREATE` để bảo toàn lịch sử API.

## Mã KIOSK và tương thích dữ liệu

Ví dụ `KIOSK202612240000001`:

- `KIOSK`: tên nhà phát hành trong bài demo.
- `20261224`: ngày cấp theo múi giờ Việt Nam, định dạng yyyyMMdd.
- `0000001`: số thứ tự toàn hệ thống, tối đa 9.999.999; không đặt lại mỗi ngày.

PostgreSQL sequence cấp số kể cả nhiều tiến trình cùng yêu cầu. Số đã dùng cho lần cấp thất bại có thể bị bỏ trống nhưng không cấp lại. Bảng reservation, primary key và unique constraint ngăn trùng mã. Cần bảo toàn database/sequence khi sao lưu và khôi phục; cài một database trắng không biết các mã của database đã mất.

Chip v5 lưu nguyên **20 byte ASCII**, không cắt mã và không chỉ giả lập nhãn trên giao diện. Chuỗi hex trong `chip_id` chỉ là cách biểu diễn 20 byte này tại backend. Mã không sửa được sau khi hoàn tất cấp phát.

Migration V11 mở rộng cột mã/FK và thêm trạng thái bắt buộc đổi PIN; V12 thêm dấu vết báo thẻ mất/hỏng. Mã KOS và ID 8 byte cũ trong database không bị đổi. Backend vẫn đọc thẻ giao thức cũ theo nhánh tương thích; cấp mới mã KIOSK yêu cầu CAP v5. Không lấy mã cũ nạp lại lên applet v5 để giả vờ bảo toàn dữ liệu cũ.

## Dữ liệu được sửa và validation

| Trường | Chính sách |
| --- | --- |
| Mã thẻ, mã hồ sơ, họ tên, ngày sinh | Chỉ ghi lúc cấp phát; khóa sau cấp |
| Quê quán | Được cập nhật, tối đa 64 byte UTF-8 |
| Điện thoại | Được cập nhật; 8-15 chữ số, có thể có dấu + đầu chuỗi; được xóa |
| Email | Được cập nhật; ASCII, đúng cấu trúc cơ bản, tối đa 64 byte; được xóa |
| Ảnh | Endpoint riêng, JPEG thực tối đa 4.096 byte; kiểm tra giải mã ảnh tại backend |
| Số dư | Chỉ qua nạp/trả hợp lệ; không nhận trong payload sửa hồ sơ |

Frontend kiểm tra trước khi yêu cầu PIN. Backend là nơi quyết định: reject field lạ, loại JSON sai, ký tự điều khiển/định dạng ẩn, surrogate lỗi, vượt byte UTF-8; chuẩn hóa NFC và kiểm tra ngày sinh hợp lệ/không ở tương lai. Applet kiểm tra lại độ dài, UTF-8, cấu trúc ngày/mã thẻ và liên hệ tại biên APDU; chip không có đồng hồ để tự xác định ngày hiện tại.

Ba trường liên hệ được kiểm tra đủ trước khi cập nhật chung. Dữ liệu không hợp lệ không được ghi một phần và không làm tăng revision. Dữ liệu hồ sơ tài khoản đăng nhập vẫn tách khỏi thông tin đang lưu trên chip.

## AES, PIN và PBKDF2

- Master key 128 bit sinh ngẫu nhiên trên thẻ. Không gửi master key hay khóa phục hồi ra backend.
- Hồ sơ, ảnh và số dư được mã hóa trước khi lưu persistent. ID, revision, trạng thái và public key là dữ liệu công khai phục vụ giao thức.
- Khóa mã hóa và MAC được tách từ master key bằng các nhãn ngữ cảnh khác nhau, chỉ giữ trong phiên.
- Dùng AES-128-CBC, IV ngẫu nhiên mỗi record, padding PKCS#7 và HMAC-SHA256 gắn loại record/chỉ số/độ dài. Khi đọc, kiểm tra MAC trước khi giải mã.
- **PBKDF2-HMAC-SHA256, salt riêng 16 byte, 2.048 vòng** tạo KEK 128 bit để bọc master key. Đây là cấu hình lab đã đối chiếu kết quả với JCE, không phải tuyên bố cấu hình production.
- PBKDF2 phù hợp mô phỏng vì chỉ cần HMAC/SHA256 và bộ đệm nhỏ đã có trên JCVM. Chưa đưa Argon2 vào Java Card 2.2.2 để tránh tăng phụ thuộc và nhu cầu bộ nhớ ngoài phạm vi môi trường hiện tại.
- Đổi PIN chỉ thay bản bọc master key; không phải mã hóa lại toàn bộ ảnh/hồ sơ/số dư.

Cách giải thích vòng lặp: `U1 = HMAC(PIN, salt || 00000001)`; `Uj = HMAC(PIN, Uj-1)`; XOR các U để tạo kết quả và lấy 16 byte cho KEK. Không giảm vòng lặp theo tốc độ máy một cách tự động.

Ba vùng bản mã chiếm 13.056 byte: hồ sơ 2 x 320, ảnh 2 x 6.144, số dư 2 x 64. Chưa tính khóa RSA, bộ đệm, metadata và overhead JCRE. Mảng plaintext/phiên dùng transient, được dọn khi logout/deselect/reset. Bộ đệm công khai cho RSA vẫn persistent để phù hợp giới hạn RAM của JCVM hiện tại.

## RSA: gửi gì và kiểm tra thế nào

| Thành phần | Nơi giữ / được gửi |
| --- | --- |
| RSA private key | Sinh và giữ trong chip, không có API xuất |
| RSA public key | Đọc khi cấp phát, backend lưu bản ghim cùng card ID và fingerprint |
| Nonce 32 byte | Host sinh mới rồi gửi tới chip |
| Chữ ký 256 byte | Chip trả host để kiểm tra bằng public key đã ghim |

Khi cắm/kết nối thẻ, host tra registry để biết có phải thẻ do hệ thống cấp hay không, rồi yêu cầu chứng minh. **Không tin chỉ vì tên bắt đầu bằng KIOSK và không tự ghim khóa mới khi người dùng quét thẻ**.

Thông điệp v5 dài 65 byte: `SL5\0 | cardId(20) | revision(4) | operation(1) | amount(4) | nonce(32)`. Host kiểm tra RSA-2048/SHA256 bằng public key đã ghim. Khi nạp/trả, operation và amount cụ thể được ký lại; chip chỉ nhận thao tác khớp nội dung và revision đã chuẩn bị. Quyền giao dịch bị thu hồi sau thành công, logout hoặc deselect. Một giao dịch tiền chỉ cần một proof riêng sau VERIFY PIN; không ký thêm một proof rỗng dư thừa ở VERIFY.

Phạm vi này xác thực **thẻ với host**. Backend/trạm vẫn là thành phần được tin cậy; không mô tả đây là giao thức xác thực hai chiều hoặc secure messaging cho đường truyền PIN.

## Quên PIN, khóa PIN và thẻ mất/hỏng

- **Còn đọc được chip:** admin xác thực bằng khóa quản trị riêng của đúng thẻ, yêu cầu đặt lại PIN. Chip dùng bản bọc phục hồi nội bộ để bọc lại cùng master key theo PIN mặc định mới. Số dư, ảnh, hồ sơ, ID và cặp RSA được giữ. Người dùng bắt buộc đổi PIN mặc định lần nữa; hệ thống không khôi phục hoặc tiết lộ PIN cũ.
- **Thẻ mất/hỏng không đọc được:** dùng **Báo mất / hỏng** trên trang quản trị. Server đánh dấu REVOKED, ghi thời điểm báo và không chấp nhận thẻ nữa; không báo rằng đã ghi thu hồi xuống chip. Chỉ cho phép khi không còn lượt thuê mở; nếu còn phải giải quyết nghiệp vụ trước. Sau đó cấp thẻ trắng mới với ID/master key/RSA mới, giữ lịch sử thẻ cũ.
- Không tự lấy snapshot số dư SQL cộng sang thẻ mới; không tự chuyển các đơn SePay đã trả/chưa nhận. Các khoản này cần đối soát có bằng chứng riêng.
- Nếu tìm lại thẻ, khôi phục cần đúng chip/khóa quản trị và không được có thẻ thay thế còn hiệu lực cho cùng hồ sơ. Backend xử lý cả trường hợp chip vẫn ACTIVE và chip đã khóa quản trị.

## Tính nguyên tử và giới hạn nghiệm thu

Ảnh được ghi chunk 128 byte vào bank phụ, chỉ chuyển bank khi đủ dữ liệu và digest đúng. Hồ sơ dùng hai bank; độ dài và bank đang dùng đi cùng transaction/revision. Ví ghi bank phụ trước, transaction chỉ đổi bank, cờ sẵn sàng và revision. Không có số dư cập nhật nửa chừng trong thiết kế giao dịch này.

Các bài reset/reselect trên simulator xác minh dữ liệu sau thao tác đã hoàn thành. **Chưa có kiểm thử cắt nguồn vật lý ở từng thời điểm ghi**, nên không dùng chúng làm bằng chứng đã nghiệm thu mất nguồn trên mọi thẻ.

## Build và chạy

Các lệnh dưới đây sinh artifact để kiểm thử, không cài CAP lên thẻ.

```powershell
# Tại root, JavaCardKit mặc định C:/JavaCardKit
./jcide-applet/build.ps1
mvn.cmd -pl jcide-applet test

# Dùng schema kiểm thử riêng, tự dọn; cần PostgreSQL local đã cấu hình
$env:LOCKER_RUN_DB_TESTS='true'
mvn.cmd package
```

CAP: `jcide-applet/build/locker/javacard/locker.cap`. Package AID `11223344556677`, applet AID `1122334455667788`. Build xong **không đồng nghĩa instance đang chạy trong JCVM đã đổi**.

Tại `frontend/`: `npm.cmd run test:pin`, `npm.cmd run build:backend`. Tại `app/`, dùng JBR của Android Studio rồi chạy `./gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug`.

Backend chạy như trước bằng Maven hoặc JAR. Flyway áp dụng V11/V12 khi khởi động bản backend mới. Không xóa schema/lịch sử, không sửa migration cũ để ép chạy.

Chỉ cài CAP v5 lên môi trường/thẻ thử nghiệm trắng đã chọn. Nếu cài lại applet đang có dữ liệu thì master key và dữ liệu cũ không tự chuyển sang applet mới; cần xử lý dữ liệu/thẻ đó trước.

## Tối ưu đường đọc tại trạm

Cập nhật host/web ngày 28/12/2026, giữ nguyên applet và tham số PBKDF2:

- Sau xác minh PIN, kiosk dùng `GET /api/card/details` để đọc hồ sơ cơ bản và số dư trong cùng một request. Endpoint vẫn kiểm tra đúng thẻ, trạng thái cấp phát và quyền PIN trên chip; không đọc ảnh.
- Chọn **Thông tin thẻ → Đọc hồ sơ và ảnh** khi cần đọc ảnh từ chip. `GET /api/profile` vẫn trả hồ sơ đầy đủ và ảnh như trước. Đọc hồ sơ cơ bản không xóa ảnh đã đồng bộ trong database.
- Phản hồi PIN mang theo trạng thái PIN và định danh thẻ hiện tại để web cập nhật trực tiếp. Các API chỉ đọc không kéo theo request đọc lại trạng thái và liệt kê đầu đọc. Giao dịch tiền, cập nhật dữ liệu và lỗi vẫn làm mới trạng thái khi phản hồi chưa chứa đủ thông tin phiên.
- Danh sách đầu đọc được làm mới khi kết nối/ngắt kết nối hoặc khi người dùng yêu cầu. Bỏ thời gian chờ giao diện tối thiểu một giây khi kết nối; giao diện kết thúc chờ theo kết quả backend.
- Nhật ký APDU có trường `durationMs`, đo riêng thời gian gọi PC/SC bằng đồng hồ đơn điệu. Phản hồi API có `timing.apduCount`, `timing.apduMs`, `timing.totalMs`; mục chẩn đoán hiển thị số lệnh, tổng thời gian PC/SC và thời gian backend.

`totalMs` tính từ lúc tạo ngữ cảnh xử lý tới khi chuẩn bị phản hồi, bao gồm thời gian chờ khóa, nghiệp vụ và database; không phải thời gian tải/render của trình duyệt. Thời gian các lệnh và tổng thời gian request giúp xác định cần kiểm tra phía PC/SC hay phía host. Dữ liệu PIN và hồ sơ trong trace tiếp tục được che như trước. Không suy ra tốc độ JCVM/thẻ vật lý từ kiểm thử JCardSim hoặc chỉ từ số APDU giảm.

Kiểm tra thủ công: kết nối thẻ, hoàn tất đổi PIN lần đầu nếu được yêu cầu, xác minh PIN, rồi mở **Chẩn đoán kết nối & nhật ký kỹ thuật**. Luồng đồng bộ cơ bản không có lệnh `Đọc ảnh`; lệnh này chỉ xuất hiện sau khi yêu cầu đọc hồ sơ và ảnh. Khi nhập sai PIN, bộ đếm phải cập nhật; khi mất kết nối trong giao dịch tiền, không tự gửi lại giao dịch.

## Kết quả đo mô phỏng

JCardSim, Java 23.0.1 trên máy phát triển, median sau một lượt warm-up. Không gồm PC/SC/network, không phải số đo JCVM/thẻ vật lý.

| Thao tác | Median | Số mẫu |
| --- | ---: | ---: |
| VERIFY PIN, PBKDF2 2.048 vòng | 5,265 ms | 10 |
| Đọc một trường hồ sơ mã hóa | 0,228 ms | 10 |
| RSA challenge | 6,169 ms | 10 |
| PIN + proof + nạp số dư mô phỏng | 17,987 ms | 10 |
| Ghi ảnh mã hóa 4.096 byte | 2,992 ms | 5 |
| Đọc ảnh mã hóa 4.096 byte | 1,653 ms | 5 |

Log đo nằm trong `.sandbox/applet-v5-benchmark.txt` tại máy phát triển. Không suy ra tỷ lệ tăng tốc so với v4 vì chưa đo đối chứng cùng điều kiện.

## Tra cứu APDU v5

CLA của ứng dụng là `80`. Các số nhiều byte dùng big-endian. Chỉ public key, ID, revision, chẩn đoán và challenge không giao dịch được đọc mà không cần phiên PIN; các lệnh ghi được phân quyền riêng theo giai đoạn cấp phát/quản trị.

| INS | Dữ liệu / tác dụng |
| --- | --- |
| `0D` | Trả `05 00`: major 5, minor 0 |
| `06` / `07` / `09` | ID ASCII 20 byte / revision 4 byte / vòng đời và cờ khóa định danh |
| `04` | Trạng thái 5 byte: lượt thử, có PIN, đã xác minh, quyền giao dịch, bắt buộc đổi PIN |
| `08` | Cấp phát khi chưa khóa định danh: P1=0 mã, 1-6 hồ sơ, FD khóa quản trị, FE PIN mặc định, FF hoàn tất |
| `01` | PIN mặc định 6 byte + PIN mới 4-8 byte; chỉ dùng khi bắt buộc đổi PIN |
| `02` / `03` / `05` | VERIFY PIN / độ dài PIN cũ + PIN cũ + PIN mới / logout |
| `0A` / `0B` | Xác thực khóa quản trị 16 byte / hành động P1=1 reset PIN, 2 khóa, 3 mở khóa, 4 thu hồi, 5 khôi phục |
| `0C` / `0E` | Public key (P1=0 modulus, 1 exponent) / yêu cầu proof 37 byte, trả chữ ký 256 byte |
| `10` / `11` | Ghi trường cho phép / đọc trường hồ sơ; sau cấp chỉ trường quê quán (4) được ghi qua lệnh đơn |
| `14` / `15` | Ghi/đọc điện thoại (5), email (6) |
| `16` | Ba byte độ dài quê quán/điện thoại/email, tiếp theo là ba chuỗi UTF-8; tối đa 163 byte |
| `12` | Ảnh: FF00 bắt đầu với tổng độ dài 2 byte, offset P1/P2 ghi chunk, FF01 commit digest 32 byte, FF02 hủy |
| `13` | Đọc ảnh theo offset P1/P2, căn 128 byte |
| `20` / `21` / `22` | Nạp / trả với số tiền 4 byte không dấu, lớn hơn 0 / đọc số dư 4 byte |

## Bộ kiểm tra và giới hạn bàn giao

Kết quả cuối ngày 24/12/2026:

| Bộ kiểm tra | Kết quả |
| --- | --- |
| Applet JCardSim | 13/13 đạt |
| Backend/PostgreSQL | 70 đạt, 1 bài gọi sandbox mạng ngoài được bỏ qua theo cờ mặc định |
| Web | 32/32 đạt; build và đồng bộ static thành công |
| Android | 14/14 unit tests; assembleDebug/lint thành công, 0 lỗi lint và 35 cảnh báo |
| CAP Java Card 2.2.2 | Converter 0 lỗi/0 cảnh báo, CAP 14.223 byte |
| Runtime backend | Database public nâng V10 lên V12 thành công; web và API status HTTP 200 (kiểm tra runtime lịch sử) |

- Applet: 13 ca, bao gồm đổi PIN/khôi phục, ảnh 4 KB, mã trên chip, vòng đời, dữ liệu lỗi và biên số dư.
- Backend: bộ kiểm tra có PostgreSQL thật trong schema riêng, đối soát SePay, nâng cấp V10 lên V12 với thẻ cũ đã có số dư, cấp mã đồng thời, khóa/khôi phục thẻ và tích hợp backend với source applet.
- Web: bộ kiểm tra validation và thao tác modal PIN; Android có ca đọc mã KIOSK đủ 20 ký tự và từ chối nạp khi còn yêu cầu đổi PIN.
- Chưa chạy lại instrumentation Android và chưa cài v5 lên JCVM/thẻ đang dùng trong lượt này. Không nghiệm thu cắt nguồn vật lý hoặc thanh toán tiền thật.

### Phiên PIN tại trạm

Giao diện hỏi PIN khi kết nối, thanh toán, nạp tiền và lấy đồ. PIN mặc định bắt buộc đổi trước khi xác minh để mở chức năng. Đọc/sửa hồ sơ, ảnh, số dư và xem khoản SePay chờ dùng phiên đã xác minh của đúng thẻ. Sau thao tác thành công không tự đăng xuất; rút/ngắt/đổi thẻ hoặc kết thúc xác minh sẽ đóng phiên. Đổi PIN vẫn đóng phiên trên chip rồi yêu cầu xác minh PIN mới. Lỗi PIN/giao dịch có thể làm mất phiên và phải xác minh lại trước khi dùng tiếp. Mọi lần lấy đồ đều xác minh PIN mới trước khi bắt đầu trả tủ, dù không thu thêm phí. Không lưu PIN để gửi lại tự động, không đổi applet hay các tham số mật mã.

Phiên PIN tại host hết hạn sau 120 giây không thao tác (có thể cấu hình). Backend kiểm tra hạn trước APDU và gửi INS05 qua tác vụ mỗi giây; không cần sửa CAP. Các lần đọc trạng thái không gia hạn. Hoạt động người dùng và lệnh dữ liệu có bảo vệ mới gia hạn; yêu cầu hoạt động gắn đúng ID phiên còn hạn. UI xóa dữ liệu, đóng hộp thoại chờ và yêu cầu xác minh lại. Giao dịch đang chạy được hoàn tất một lần, không tự gửi lại do timeout.
