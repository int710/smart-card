# Hướng dẫn kiểm tra AES và RSA trên Smart Locker

Khi bảo vệ đồ án, hãy trình bày hai bằng chứng riêng. Với **AES**, theo dõi một hồ sơ từ lúc mã hóa đến khi đọc lại trên applet. Với **RSA**, theo dõi thẻ ký yêu cầu và backend xác minh chữ ký bằng khóa công khai đã đăng ký.

| Muốn chứng minh | Quan sát ở đâu | Dấu hiệu đạt |
|---|---|---|
| Hồ sơ lưu trên chip được mã hóa | JCIDE, `CardVault.seal()` | AES-CBC ghi bản mã vào đúng vùng lưu hồ sơ |
| Applet đọc lại được hồ sơ | JCIDE, `CardVault.open()` | HMAC hợp lệ, giải mã và khôi phục đúng dữ liệu mẫu |
| Thẻ ký yêu cầu mới | Nhật ký APDU và `CardIdentity.sign()` | Lệnh `0E` trả chữ ký 256 byte và trạng thái `9000` |
| Backend chấp nhận đúng chữ ký | Trình gỡ lỗi Java, `CardCrypto.verify()` | Phép xác minh trả về `true` và hàm kết thúc bình thường |

## 1. Chuẩn bị trước buổi demo

1. Dùng thẻ thử đã cấp phát, kích hoạt và đăng ký khóa công khai RSA với backend. Chuẩn bị hồ sơ mẫu, không dùng thông tin cá nhân thật.
2. Mở [hướng dẫn chạy hệ thống](HUONG_DAN_SU_DUNG_A_Z.md) nếu cần thiết lập kiosk, đầu đọc PC/SC và JCIDE. Chạy backend ở chế độ Debug để theo dõi bước xác minh RSA.
3. Nếu dùng JCIDE, kiểm tra mã nguồn đang mở khớp với applet đang chạy. Chỉ đặt điểm dừng bên trong applet khi môi trường hỗ trợ debug. Không cần nạp lại CAP hay cấp lại thẻ để xem nhật ký APDU.
4. Trên kiosk, mở **Chẩn đoán kết nối & nhật ký kỹ thuật → Nhật ký APDU**. Có thể dùng [trang giải mã APDU](apdu.html) để giải thích cấu trúc lệnh mẫu.

> Chỉ trình chiếu dữ liệu mẫu. Không đưa PIN, khóa bí mật, toàn bộ bộ nhớ hoặc nhật ký chứa thông tin cá nhân vào ảnh minh họa. Nếu dùng thẻ vật lý không hỗ trợ debug, hãy ghi rõ phần nào được quan sát trên thẻ và phần nào được kiểm chứng bằng giả lập.

## 2. Kiểm tra AES khi ghi và đọc hồ sơ

### Bước 1. Xác định đúng vùng dữ liệu

[CardVault.java](../jcide-applet/src/main/java/locker/CardVault.java#L41) khởi tạo `Cipher.ALG_AES_BLOCK_128_CBC_NOPAD`. Khóa mã hóa dài 128 bit. Applet tự thêm phần đệm trước khi gọi AES.

Trong [CardData.saveProfile()](../jcide-applet/src/main/java/locker/CardData.java#L269), applet chuyển cả hồ sơ 250 byte cho `vault.seal()`. Mảng `profileStore` có hai vùng, mỗi vùng 320 byte. Applet ghi vào vùng kế tiếp rồi mới chuyển `profileBank` sang vùng vừa ghi.

### Bước 2. Quan sát quá trình mã hóa

1. Quét thẻ và xác minh PIN. Vào **Thông tin thẻ**, đổi quê quán thành `Hanoi` nếu giá trị hiện tại khác. Chuỗi mẫu này có mã UTF-8 là `48 61 6E 6F 69`.
2. Đặt breakpoint tại [lệnh cipher.doFinal trong seal()](../jcide-applet/src/main/java/locker/CardVault.java#L173). Bấm **Lưu thay đổi**. Lệnh cập nhật liên hệ có INS `16`.
3. Tại điểm dừng, kiểm tra `type = 1`, `len = 250` và `p = 256` để nhận ra hồ sơ. Trong Watch, tìm chuỗi mẫu trong phần dữ liệu của `work`. Ghi nhận `target` bằng 0 hoặc 320.
4. Dùng **Step Over** để thực thi `cipher.doFinal()`. Xem 256 byte từ vị trí `target + 16` trong `store`. Đây là kết quả AES vừa ghi. Tiếp tục qua bước ghi HMAC để xem bản ghi hoàn chỉnh.

| Vị trí trong `store` tính từ `target` | Độ dài | Nội dung |
|---|---:|---|
| 0–15 | 16 byte | IV ngẫu nhiên cho lần ghi này |
| 16–271 | 256 byte | Hồ sơ đã thêm đệm và mã hóa bằng AES-CBC |
| 272–303 | 32 byte | HMAC-SHA256 kiểm tra tính toàn vẹn |

Hồ sơ sử dụng 304 trong 320 byte của mỗi vùng. Khi xem cả mảng 640 byte, hãy xác định đúng vùng vừa ghi. Sau khi lưu xong, vị trí đầu vùng đang dùng là `profileBank × 320`.

### Bước 3. Quan sát quá trình giải mã

1. Sau khi lưu, backend tự đọc lại hồ sơ. Có thể đặt breakpoint tại [CardVault.open()](../jcide-applet/src/main/java/locker/CardVault.java#L180) rồi bấm **Đọc hồ sơ và ảnh** để chủ động lặp lại bước đọc.
2. Chọn lần gọi có `type = 1`. Kiểm tra `source` trùng với `target` vừa ghi. Applet gọi `mac.verify()` trước khi giải mã. Mã `6984` tại bước này báo kiểm tra toàn vẹn hoặc phần đệm thất bại.
3. Bước qua `cipher.doFinal()` ở chế độ `MODE_DECRYPT`. Tìm lại `48 61 6E 6F 69` trong `work` trước khi applet xóa bộ đệm. Tiếp tục chạy và đối chiếu quê quán trên kiosk.

**Cách giải thích khi bị hỏi vì sao APDU đọc được chữ rõ.** Applet giải mã dữ liệu trong chip rồi trả kết quả cho phiên đã xác minh. AES trong bước này bảo vệ dữ liệu lưu trên chip. Việc mã hóa đường truyền APDU là một vấn đề riêng.

Muốn kiểm tra thêm, theo dõi các lời gọi `vault.seal()` và `vault.open()` trong [CardData.java](../jcide-applet/src/main/java/locker/CardData.java#L331) cho ảnh và [CardWallet.java](../jcide-applet/src/main/java/locker/CardWallet.java#L82) cho ví. Bảng vị trí byte ở trên chỉ áp dụng cho hồ sơ.

## 3. Kiểm tra RSA mà không làm thay đổi số dư

### Bước 1. Quan sát lệnh xác thực thẻ

Đặt breakpoint tại [CardIdentityCommands.authenticateCard()](../backend/src/main/java/locker/features/card/application/CardIdentityCommands.java#L26) trước khi kết nối. Quét lại thẻ đã cấp phát. Với applet v5 đã đăng ký, có thể quan sát RSA ngay khi kết nối, không cần thực hiện nạp tiền hay thanh toán.

Tìm dòng **Chứng minh RSA của thẻ** trong nhật ký. Cấu trúc lệnh khi CLA là `80` được minh họa bên dưới.

```text
80 0E 00 00 25  [loại thao tác: 1] [số tiền: 4] [nonce: 32]  00
CLA INS P1 P2 Lc             dữ liệu yêu cầu (37 byte)      Le
```

- `25` ở hệ 16 bằng 37 byte. Khi chỉ xác thực kết nối, loại thao tác và số tiền đều bằng 0.
- Backend tạo nonce ngẫu nhiên 32 byte cho mỗi yêu cầu. Byte `Le = 00` trong APDU ngắn yêu cầu tối đa 256 byte phản hồi.
- `0C` dùng để đọc khóa công khai khi cấp phát. Lệnh này có thể không xuất hiện khi kết nối lại vì backend đã lưu khóa công khai của thẻ.

### Bước 2. Xem applet ký và backend xác minh

1. Trong JCIDE, đặt điểm dừng ở đầu [CardIdentity.sign()](../jcide-applet/src/main/java/locker/CardIdentity.java#L79). Applet ghép tiền tố giao thức, mã chip, revision và yêu cầu 37 byte thành thông điệp cần ký. Đặt điểm dừng ở đầu hàm để quan sát được cả hai nhánh triển khai chữ ký.
2. Ở backend, dừng sau khi nhận phản hồi `0E`. Kiểm tra `proof.length == 256`. Hai byte trạng thái `90 00` nằm ngoài phần chữ ký. Nếu giao diện rút gọn lệnh dài, xem độ dài biến trong trình gỡ lỗi.
3. Bước vào [CardCrypto.verify()](../backend/src/main/java/locker/features/card/infrastructure/crypto/CardCrypto.java#L43). Backend dùng `SHA256withRSA`, khóa công khai đã đăng ký và thông điệp dựng lại từ dữ liệu của phiên này.
4. Đặt breakpoint tại điều kiện `if (proof.length != 256 || !signature.verify(proof))` rồi dùng **Step Over**. Nếu hàm trả về bình thường, chữ ký đã được xác minh. Tránh gọi lại `verify()` trong Watch vì thao tác đó thay đổi trạng thái đối tượng xác minh.

**Kết luận khi demo.** Trạng thái `9000` cho biết applet đã xử lý thành công lệnh ký. Bằng chứng xác thực phía máy chủ là backend kiểm tra thành công chữ ký với khóa công khai đã đăng ký. Khi giao dịch tiền, yêu cầu còn gắn với loại giao dịch và số tiền.

## 4. Chạy lại sáu kiểm thử bằng PowerShell

Mở PowerShell tại thư mục gốc `smart-locker-pcsc`, nơi có `pom.xml`. Lệnh sau chỉ chạy hai nhóm kiểm thử trên jCardSim. Không cần thẻ vật lý hay giao dịch tiền thật.

```powershell
$applet = "CardProtocolTest#aesRecordsAreEncryptedAuthenticatedAndUseFreshIv+rsaProofMatchesSha256withRsaAndBindsNonceAmountRevision+photo4096BytesSurvivesPinChangeResetAndReselect"
$backend = "CardAppletIntegrationTest#tamperedRsaProofPreventsMoneyCommand+pinnedCardIdentityIsVerifiedAtConnectionAndEveryMoneyOperation+issueActivatePhotoContactsPinAndRsaWalletWorkTogether"
mvn.cmd -B "-Dtest=$applet,$backend" test
```

Kết quả mong đợi là `BUILD SUCCESS` và **hai nhóm**, mỗi nhóm có `Tests run: 3, Failures: 0, Errors: 0, Skipped: 0`. Dòng tổng kết của từng module có thể lặp lại số liệu.

| Nhóm | Nội dung kiểm tra |
|---|---|
| [CardProtocolTest](../jcide-applet/src/test/java/locker/CardProtocolTest.java#L174) | Kiểm tra vùng lưu hồ sơ và tính toàn vẹn, đọc lại ảnh 4.096 byte sau đổi PIN và chọn lại applet, đối chiếu chữ ký với thư viện Java |
| [CardAppletIntegrationTest](../backend/src/test/java/locker/features/card/application/CardAppletIntegrationTest.java#L188) | Kiểm tra luồng cấp thẻ và ví, từ chối chữ ký sai trước khi gửi lệnh nạp, xác minh danh tính khi kết nối và giao dịch |

## 5. Bằng chứng nên lưu khi bảo vệ

- **AES** — Ảnh chụp điểm dừng với dữ liệu mẫu trước khi mã hóa, vùng bản mã sau khi ghi và kết quả đọc lại cùng vùng.
- **RSA** — Nhật ký `0E`, độ dài chữ ký và bước backend xác minh thành công. Không cần hiển thị khóa riêng.
- **Kiểm thử** — Kết quả Maven của hai nhóm và phiên bản mã nguồn đã chạy. Ghi rõ môi trường là jCardSim, JCIDE hay thẻ vật lý.

Nếu dừng quá lâu làm phiên PIN hoặc yêu cầu HTTP hết hạn, hãy tiếp tục chạy, kết nối và xác minh lại trước khi thử tiếp. Nếu chỉ có kết quả jCardSim, chỉ kết luận về mã nguồn đã thử. Để kết luận về một thẻ cụ thể, cần đối chiếu applet thực tế và bằng chứng thu được từ chính thẻ đó.
