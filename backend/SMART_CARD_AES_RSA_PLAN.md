# Smart Locker: kế hoạch, lý thuyết AES/RSA và ảnh trên smart card

Tài liệu thiết kế được viết trước khi sửa code, sau đó cập nhật kết quả tích hợp ngày 11/12/2026. Đã xác nhận INS 0D trả 0400 trên JCIDE/JCVM và chạy demo thực qua PC/SC; không chỉ build CAP.

## 1. Phạm vi và tiêu chí nghiệm thu

- Ảnh chân dung thực sự nằm trong chip, không lưu đường dẫn thay cho ảnh. SQL chỉ giữ bản đồng bộ.
- Hồ sơ, điện thoại/email và ảnh được mã hóa AES trước khi ghi bộ nhớ bền của applet.
- Khóa từ PIN bảo vệ khóa dữ liệu; đổi PIN không làm mất hồ sơ, ảnh hoặc số dư. Quên PIN được xử lý bằng quyền quản trị và mã kích hoạt mới.
- Thẻ có khóa RSA riêng sinh trong chip. Backend chỉ chấp nhận thẻ chứng minh được sở hữu khóa riêng tương ứng khóa công khai đã đăng ký khi cấp phát.
- Mỗi giao dịch tiền cần PIN mới và một chứng minh RSA gắn loại giao dịch/số tiền/ID/revision/nonce. Không coi HMAC của bản lưu SQL là xác thực RSA thẻ.
- Phần mềm báo rõ phiên bản và năng lực applet; tuyệt đối không hạ xuống ghi plaintext khi firmware cũ.
- Không tự xóa simulator đang có dữ liệu. Việc nạp lại CAP là bước riêng, sau build/test và kiểm tra dữ liệu cần bảo toàn.

## 2. Hiện trạng và nguyên nhân lỗi

Backend yêu cầu quy tắc cập nhật của giao thức 3 nhưng instance trong simulator có thể vẫn chạy CAP cũ. File Java/CAP trên đĩa và applet đã cài trong JCVM là hai đối tượng khác nhau. Sửa source không thay bytecode instance đang chạy. Bản có ảnh + mật mã sẽ có phiên bản riêng; chẩn đoán phải cho biết phiên bản thực tế thay vì sửa bằng cách bỏ kiểm tra an toàn.

## 3. Mô hình dữ liệu và ranh giới tin cậy

Chip là nguồn chính của định danh, thông tin hiện hành, ảnh, PIN và số dư. user_profiles/user_accounts là hồ sơ cấp phát và tài khoản đăng nhập riêng. Backend giữ liên kết mã KOS ↔ ID nhị phân, khóa công khai RSA, trạng thái PIN đọc gần nhất và lịch sử giao dịch.

PIN không được lưu vào SQL, log APDU, localStorage hoặc gửi cho dịch vụ bên thứ ba. Browser nhập PIN bằng bàn phím mô phỏng, backend chỉ giữ trong thời gian yêu cầu. Khóa RSA riêng, khóa phục hồi nội bộ và khóa dữ liệu giải mã không được xuất ra API.

Mã thẻ và trạng thái công khai không phải bí mật. Có thể công khai độ dài/revision/phiên bản; nội dung hồ sơ và ảnh là dữ liệu cần bảo vệ. Mã người dùng vẫn lưu trong thẻ theo quyết định nghiệp vụ, chỉ ẩn trên hình thẻ.

## 4. AES: kiến thức nền

AES là mã khối đối xứng với kích thước khối 128 bit, hỗ trợ khóa 128/192/256 bit. Một phép AES không tự giải quyết cách mã hóa thông điệp dài, IV, padding hay kiểm tra toàn vẹn.

SDK Java Card 2.2.2 có khai báo AES-CBC-NOPAD và HMAC-SHA-256; JCVM cục bộ không thực thi được KeyBuilder.TYPE_HMAC. Bản tích hợp dùng CardHmac tính HMAC chuẩn bằng SHA-256 của chip. Thiết kế dùng AES-128-CBC + PKCS#7 và Encrypt-then-MAC bằng HMAC-SHA-256; không giả định có AES-GCM khi SDK không cung cấp.

CBC: C[0] = IV; C[i] = AES(Kenc, P[i] XOR C[i-1]). IV 16 byte mới sinh ngẫu nhiên cho mỗi lần ghi. PKCS#7 thêm p byte đều bằng p, với p = 16 - (length mod 16), kể cả đầu vào đã chia hết cho 16. Khi đọc, kiểm tra MAC trước rồi mới giải mã và kiểm tra padding.

MAC cần gắn ngữ cảnh loại record/khối ảnh, độ dài, IV và ciphertext. Điều này chống sửa bit và tráo record. AES-CBC đơn thuần không xác thực dữ liệu. IV không cần bí mật nhưng phải ngẫu nhiên; không dùng lại IV cố định cho mọi ảnh/hồ sơ.

### 4.1. Khóa và PIN

PIN 4–8 số có entropy thấp, không được dùng trực tiếp làm 16 byte khóa bằng cách nối số 0. Dùng PBKDF2-HMAC-SHA-256 với salt ngẫu nhiên riêng từng thẻ để tạo KEK 128 bit. Số vòng phải được công bố và benchmark trên simulator/thẻ; giá trị lab thấp không được mô tả là mức bảo mật production.

PBKDF2: U1 = PRF(PIN, salt || INT32_BE(1)); Uj = PRF(PIN, Uj-1); T = U1 XOR ... XOR Uc. Lấy 16 byte đầu làm KEK. Giới hạn thử PIN trên chip vẫn cần thiết; KDF không biến PIN ngắn thành mật khẩu mạnh.

Dùng envelope encryption: DEK ngẫu nhiên mã hóa dữ liệu; KEK từ PIN bọc DEK. Khóa dữ liệu trong phiên là transient và được xóa khi bỏ chọn applet/reset. Đổi PIN chỉ bọc lại DEK bằng KEK mới, không mã hóa lại toàn bộ ảnh, giảm thời gian và số lần ghi EEPROM.

### 4.2. Quên PIN và quản trị

Nếu chỉ có khóa suy ra từ PIN và người dùng quên PIN, dữ liệu không tự khôi phục được. Để duy trì nghiệp vụ Đặt lại PIN, cần một bản DEK được bọc bởi khóa phục hồi nội bộ của chip, không xuất ra ngoài. Chỉ luồng quản trị hợp lệ + kích hoạt lại mới được dùng bản phục hồi để tạo bản bọc theo PIN mới.

Đây là quyền phục hồi có chủ đích: hệ thống không tuyên bố rằng ngay cả quản trị cũng không thể phục hồi dữ liệu. Không reset bằng cách cập nhật SQL hoặc thay OwnerPIN mà bỏ qua khóa mã hóa. Mở khóa quản trị không tự mở khóa PIN.

### 4.3. Mất nguồn khi ghi

Không gom toàn bộ ảnh vào một Java Card transaction lớn vì bộ đệm transaction hữu hạn. Ghi ảnh/hồ sơ vào bank không hoạt động, kiểm tra đủ dữ liệu và digest, sau đó commit con trỏ bank + độ dài + revision trong transaction nhỏ. Nếu rút thẻ giữa chừng, ảnh cũ vẫn còn hợp lệ. Không coi số dư SQL là bản thay thế khi chip mất kết nối.

## 5. Ảnh: tối ưu lưu trữ và APDU

Chọn ảnh tĩnh JPEG, cắt giữa ảnh thành vuông, sửa hướng theo trình duyệt, giảm kích thước trước khi giảm chất lượng. Mục tiêu khoảng 96–160 px, tối đa 4096 byte JPEG. Tìm chất lượng phù hợp thay vì chỉ dùng một mức cố định. Báo kích thước thực tế và ảnh xem trước; không âm thầm lưu ảnh vượt giới hạn.

Base64 chỉ dùng trong JSON giữa browser/backend. Backend giải mã thành byte; chip giữ byte ảnh đã mã hóa, không giữ chuỗi Base64 (Base64 tăng dung lượng khoảng 1/3). Không lưu ảnh gốc nhiều MB hoặc ảnh động trên thẻ.

Chia ảnh thành khối nhỏ phù hợp short APDU và bộ đệm tối thiểu của Java Card. Có BEGIN với tổng độ dài, WRITE theo offset tăng liên tiếp, COMMIT với SHA-256 của ảnh đã nén. Sai offset/thiếu khối/sai digest phải từ chối commit. Đọc lại byte ảnh sau ghi và so sánh digest trước khi thông báo thành công. PNG/SVG/HTML giả ảnh không được chuyển trực tiếp xuống chip; backend xác minh JPEG bằng bộ giải mã ảnh và giới hạn kích thước pixel.

## 6. RSA: kiến thức nền và xác thực thẻ

RSA sinh hai số nguyên tố p,q; n=pq; chọn e và tìm d sao cho ed ≡ 1 mod lcm(p-1,q-1). Khóa công khai (n,e) dùng xác minh, khóa riêng d dùng ký. Không gửi khóa riêng cho backend.

Dùng RSA-2048 với SHA-256 và encoding chữ ký PKCS#1 v1.5. Vì API SDK 2.2.2 không có hằng RSA-SHA256 trực tiếp, cần kiểm tra khả năng crypto thực tế; có thể xây dựng DigestInfo SHA-256 chuẩn rồi thực hiện RSA private operation, backend xác minh bằng SHA256withRSA. Không dùng phép RSA thô trên thông điệp chưa có encoding/padding.

Challenge-response: backend sinh nonce 32 byte bằng SecureRandom; thẻ ký dữ liệu có domain phân biệt giao thức, ID thẻ, revision và nonce. Backend xác minh bằng public key đã ghim trong lúc cấp phát. Đọc public key từ chính thẻ rồi tin ngay trong mỗi lần quét sẽ cho phép thẻ giả tự đưa khóa của nó; cần enrollment tin cậy và khóa duy nhất từng thẻ.

### 6.1. Giao dịch tiền

Chứng minh cần ràng buộc nonce + loại TOPUP/PAYMENT + số tiền + ID + revision, không ký một nonce rời rồi cho phép đổi số tiền. Quyền xác minh dùng một lần; thay thẻ/logout/reset xóa quyền. Hết tiền/tràn số/PIN sai/chữ ký sai không được cập nhật tiền.

Cần phân biệt xác thực thẻ (thẻ ký, server kiểm tra) và xác thực thiết bị nạp tiền (server ký, thẻ kiểm tra). Chỉ xác thực thẻ chưa ngăn một chủ thẻ có PIN tự gửi APDU nạp tiền từ thiết bị trái phép. Phần nào được triển khai phải được ghi rõ trong báo cáo; không tuyên bố xác thực hai chiều nếu chỉ có challenge-response của thẻ.

## 7. APDU và phiên bản

Giữ AID và các chức năng cũ khi có thể; tăng phiên bản giao thức khi đổi định dạng dữ liệu. Đọc phiên bản/năng lực trước ghi. Bổ sung lệnh public key, challenge-response và các giai đoạn ghi ảnh. PIN/OTP/khóa/ảnh/hồ sơ không xuất nguyên văn vào nhật ký.

SQL cần lưu public key ghim tại cấp phát, dấu vân tay SHA-256 của khóa và phiên bản crypto. Thẻ cũ không có khóa không được mặc nhiên coi là đã xác thực RSA. Không tự ghim lại khóa khác cho cùng mã thẻ khi quét.

## 8. Kế hoạch thực hiện

- [x] Kiểm tra API AES/HMAC/RSA của SDK; viết tài liệu này trước khi sửa chức năng.
- [x] Hoàn thiện frontend nén JPEG, backend kiểm tra ảnh và giao thức ghi/đọc an toàn.
- [x] Tích hợp AES/MAC trên chip, quản lý DEK/KEK, đổi/reset PIN bảo toàn dữ liệu.
- [x] Tích hợp RSA, ghim public key, challenge mới và chứng minh gắn giao dịch.
- [x] Build CAP có verify bytecode; kiểm thử applet thực thi, không chỉ mock APDU.
- [x] Kiểm thử backend/frontend và dữ liệu ảnh đọc lại giống byte đã gửi.
- [x] Sao lưu và đồng bộ source/CAP project JCIDE; xử lý dữ liệu simulator trước nạp.
- [x] Nạp và xác nhận firmware thực tế, demo cấp/kích hoạt/ảnh/PIN/tiền/RSA.

## 9. Ma trận kiểm thử bắt buộc

PIN sai 3 lần; PIN mới bằng PIN cũ; đổi PIN giữ ảnh/hồ sơ/tiền; reset PIN giữ dữ liệu; mất phiên xóa key transient; ảnh sát giới hạn; ảnh quá lớn/giả JPEG; gián đoạn upload giữ ảnh cũ; byte đọc lại giống ảnh nén; ciphertext không chứa tên/JPEG rõ; sửa MAC bị từ chối; đổi IV tạo ciphertext khác; chữ ký nonce cũ/sai khóa/sai amount/sai revision bị từ chối; không cấp lại public key cho ID cũ; giao dịch chỉ thực hiện một lần.

## 10. Giới hạn và cách trình bày báo cáo

JCIDE mô phỏng chưa chứng minh chống trích xuất khóa bằng phần cứng, side-channel hoặc fault injection. AES bảo vệ dữ liệu lưu, không tự mã hóa đường truyền PC/SC. Khi chưa có secure messaging, dữ liệu giải mã vẫn có thể quan sát tại đầu đọc/host có quyền. Backend SQL hiện có bản lưu ảnh/hồ sơ rõ: bảo vệ chip không đồng nghĩa mã hóa toàn bộ database. Cần kiểm soát quyền/HTTPS/sao lưu phù hợp khi triển khai thực tế.

Không gọi JPEG là mã hóa bảo mật. Không gọi HMAC là RSA. Không báo đã cài firmware chỉ vì converter thành công. Mỗi kết quả demo cần ghi phiên bản, bài kiểm thử, dữ liệu mô phỏng và phần chưa đạt.

## 11. Nguồn lý thuyết

- NIST SP 800-132, Password-Based Key Derivation: https://csrc.nist.gov/pubs/sp/800/132/final
- RFC 8018, PBKDF2: https://www.rfc-editor.org/rfc/rfc8018.html
- Oracle Java Card Cipher (CBC, padding và API): https://docs.oracle.com/cd/E59935_01/api/javacardx/crypto/Cipher.html
- Oracle Java Card supported cryptography: https://docs.oracle.com/en/java/javacard/3.2/jcdksu/supported-cryptography-classes.html (tham khảo nền tảng mới; khả năng thực tế phải đối chiếu SDK 2.2.2 cục bộ).
- RFC 8017, RSA/EMSA-PKCS1-v1_5: https://www.rfc-editor.org/rfc/rfc8017.html


## 12. Bản triển khai thực tế và cách thuyết trình

### 12.1. Tách rõ ba loại xác thực

| Cơ chế | Chứng minh điều gì | Khóa / dữ liệu nằm đâu |
|---|---|---|
| Tài khoản + mật khẩu | Đăng nhập hồ sơ ứng dụng | Hash mật khẩu tài khoản trong SQL, độc lập PIN |
| OwnerPIN | Người thao tác biết PIN của thẻ, giới hạn 3 lần sai | PIN và bộ đếm trong chip; không dùng hash PIN SQL |
| RSA challenge-response | Thẻ đang giữ đúng khóa riêng đã đăng ký khi cấp phát | Private key trong chip; public key và fingerprint được ghim trong SQL |
| HMAC bản lưu cấp phát | Bản hồ sơ cấp phát SQL chưa bị thay đổi ngoài quy tắc | Khác hoàn toàn chữ ký RSA của chip |

Thẻ vẫn là trung tâm. Tài khoản không mở được chip khi thiếu thẻ/PIN. Bản đồng bộ SQL phục vụ tra cứu và lịch sử; sửa SQL không sửa được số dư, PIN hay ảnh hiện hành trên chip.

### 12.2. Những trường và thao tác được phép

| Nội dung | Quy tắc sau cấp phát |
|---|---|
| Mã thẻ KOS / ID chip | Cố định, không tái sử dụng reservation |
| Mã hồ sơ maND, họ tên, ngày sinh, liên kết chủ thẻ | Cố định; maND vẫn lưu trên chip nhưng ẩn ở hình thẻ |
| Quê quán, điện thoại, email | Đúng thẻ + PIN mới được ghi đồng thời |
| Ảnh chân dung | Đúng thẻ + PIN, cập nhật riêng qua cơ chế bank ảnh |
| PIN | 4–8 số; PIN mới phải khác PIN cũ; sai 3 lần khóa PIN |
| Số dư | Nạp/thanh toán cần PIN mới và chứng minh RSA gắn giao dịch |
| Hồ sơ tài khoản | Dữ liệu riêng, không tự ghi đè hồ sơ chip |

Không dùng địa chỉ liên hệ hoặc liên hệ khẩn cấp. Chưa bổ sung API dành riêng Android.

### 12.3. Cấu trúc AES chính xác trong code

- DEK ngẫu nhiên 16 byte được tạo trong chip. `Kenc = first16(SHA256(DEK || 0x45))`, `Kmac = SHA256(DEK || 0x4D)`: hai miền khóa độc lập cho AES và MAC.
- `KEK = PBKDF2-HMAC-SHA256(PIN, salt16, 2048, 16 byte)`. Salt riêng từng thẻ, không phải dữ liệu bí mật. Số vòng **2048 là cấu hình lab**, không trình bày như khuyến nghị production.
- Bản bọc DEK là một khối AES dưới KEK; CBC với IV 0 cho đúng một khối này tương đương một phép AES block. Không gọi đây là AES Key Wrap chuẩn NIST. IV cố định này **không dùng cho hồ sơ/ảnh**. Mọi record dữ liệu có IV ngẫu nhiên mới.
- Bản bọc phục hồi dùng khóa AES nội bộ ngẫu nhiên riêng chip. Sau quản trị reset PIN hợp lệ và kiểm tra mã kích hoạt, applet bọc lại cùng DEK bằng KEK từ PIN mới. Đổi PIN bình thường kiểm tra PIN cũ rồi bọc lại DEK trong cùng transaction với OwnerPIN.
- HMAC theo `SHA256((K xor opad) || SHA256((K xor ipad) || message))`; block SHA-256 là 64 byte. `CardHmac` phục vụ khóa ứng dụng tối đa 64 byte; PIN tối đa 8 byte và MAC key 32 byte đều trong phạm vi này. Không cung cấp API HMAC tổng quát cho khóa dài hơn.
- `messageMAC = type1 || index2BE || plainLength2BE || IV16 || ciphertext`. Đọc phải xác minh toàn bộ MAC trước khi giải mã. Sai MAC/padding trả 6984.
- Profile rõ có 250 byte: maND16 + hoten64 + ngaysinh10 + quequan64 + phone32 + email64. Padding thành 256 byte; record là IV16 + ciphertext256 + tag32 = 304 byte, đặt trong slot320. Hai slot tổng640 byte; transaction chỉ đổi bank và metadata nhỏ.
- `profilePlain`, bộ đệm AES, Kenc/KEK và các pad HMAC là transient. Logout/deselect xóa khóa và dữ liệu phiên. Dữ liệu profile/ảnh bền nằm dưới dạng ciphertext. ID, revision, độ dài, trạng thái và số dư là metadata/số tiền được bảo vệ bằng quyền APDU, không được mô tả là đã mã hóa bằng record AES này.

```mermaid
flowchart LR
  PIN[PIN hợp lệ qua OwnerPIN] --> KDF[PBKDF2 + salt]
  KDF --> KEK[KEK]
  KEK --> Unwrap[Giải bọc DEK trong RAM]
  Unwrap --> ENC[Kenc AES]
  Unwrap --> MAC[Kmac HMAC]
  P[Hồ sơ / JPEG rõ trong RAM] --> AES[AES-CBC + IV mới]
  ENC --> AES
  AES --> ETM[IV + ciphertext + HMAC]
  MAC --> ETM
  ETM --> EEPROM[Bank không hoạt động trên chip]
  EEPROM --> Commit[Commit con trỏ bank + revision]
```

### 12.4. Tối ưu ảnh trong giới hạn thẻ

Browser chấp nhận nguồn JPEG/PNG/WebP tối đa10 MB; cắt vuông giữa ảnh, nền trắng, xuất JPEG160/144/128/112/96 pixel. Tìm chất lượng lớn nhất trong khoảng0,35–0,9 bằng tìm kiếm nhị phân, giới hạn4096 byte; không cắt bớt byte JPEG để ép dung lượng. Đổi thẻ hủy kết quả xử lý ảnh đang chờ. Backend kiểm tra lại JPEG thật, kích thước pixel tối đa512×512, độ dài và Base64 trước khi gửi PIN/lệnh ghi xuống thẻ.

Mỗi APDU ảnh mang tối đa128 byte rõ, vừa bộ đệm APDU tối thiểu133 byte gồm5 byte header. Ảnh4096 byte cần32 khối. Mỗi record đầy đủ là IV16 + ciphertext144 (PKCS#7 luôn thêm khối padding) + HMAC32 =192 byte. Mỗi bank6144 byte; hai bank ảnh **12.288 byte**.

Đây là đánh đổi có chủ đích: nén JPEG tiết kiệm dữ liệu nội dung, truyền128 byte giảm số APDU; MAC từng khối cho phép đọc/kiểm tra bằng RAM nhỏ; bank thứ hai bảo vệ ảnh cũ khi rút thẻ giữa chừng. Không tuyên bố đây là cấu trúc ít EEPROM nhất: MAC toàn ảnh và mã hóa theo luồng có thể giảm overhead nhưng cần thiết kế kiểm tra toàn ảnh và phục hồi khác. Thẻ phần cứng cần đủ EEPROM/RAM trước khi chọn ngân sách4 KB.

```mermaid
sequenceDiagram
  participant UI as Web
  participant BE as Backend
  participant SC as Smart Card
  UI->>UI: Cắt/nén JPEG <=4096 byte, xem trước
  UI->>BE: PUT /api/profile/photo {anh,pin}
  BE->>BE: Kiểm tra ảnh và giới hạn
  BE->>SC: RSA challenge xác thực thẻ
  SC-->>BE: Chữ ký bằng khóa riêng
  BE->>SC: VERIFY PIN
  BE->>SC: BEGIN tổng độ dài
  loop Khối <=128 byte
    BE->>SC: WRITE đúng offset
    SC->>SC: AES + HMAC vào bank phụ
  end
  BE->>SC: COMMIT SHA256(JPEG)
  SC->>SC: Kiểm tra đủ khối, hash, đổi bank nguyên tử
  BE->>SC: Đọc lại ảnh hiện hành
  SC-->>BE: JPEG sau kiểm tra MAC/giải mã
  BE->>BE: So sánh byte gửi/đọc lại, đồng bộ SQL
  BE->>SC: LOGOUT, xóa khóa phiên
  BE-->>UI: Thành công, khóa lại form
```

Hash COMMIT chứng minh tính đầy đủ trong phiên truyền; HMAC mới là cơ chế xác thực ciphertext lưu trên chip. Upload lỗi trước commit không đổi ảnh hiện hành. SQL chỉ được đồng bộ từ dữ liệu đọc lại, không thay ảnh chip bằng URL.

### 12.5. RSA đúng giao thức và tương thích JCVM

Khóa RSA2048 được sinh bởi `KeyPair.ALG_RSA` trong applet, dùng modulus/exponent thay CRT vì JCVM cục bộ trả ILLEGAL_USE khi thực hiện private primitive với khóa CRT. Public exponent được backend kiểm tra là65537. Không xuất private exponent ra API.

SDK2.2.2 không có tên hằng RSA-SHA256. Applet thử bộ máy native `Signature` algorithm40 (giá trị RSA_SHA_256_PKCS1 trong API mới); nếu runtime không có, dựng EMSA-PKCS1-v1_5 SHA256 và dùng RSA_NOPAD private primitive ở MODE_DECRYPT. **JCVM thực dùng nhánh fallback; jCardSim kiểm tra cả hai nhánh.** Bộ đệm vào/ra RSA là dữ liệu challenge/encoding/chữ ký công khai trong EEPROM, giúp dành RAM cho plaintext AES và khóa phiên. Nó không chứa private key hoặc hồ sơ rõ.

Thông điệp đúng53 byte:

```text
53 4C 34 00 | chipID8 | revision4BE | operation1 | amount4BE | nonce32
```

`operation=00` xác thực thẻ; `20` nạp; `21` thanh toán. amount=0 ở xác thực thẻ. Backend sinh nonce mới mỗi lần. Với SHA256 digest32, DigestInfo DER dài19 byte; EMSA2048 dài256 byte: `00 01 || FF×202 || 00 || DigestInfo19 || hash32`.

- Ghim public key X.509 Base64 + SHA256 fingerprint trong V9 khi hồ sơ thẻ đang PERSONALIZING. Retry chỉ chấp nhận cùng khóa. ACTIVE hoặc cùng ID mà khóa khác bị chặn, không tự ghim lại khi quét.
- Khi kết nối và trước gửi PIN/OTP/quyền quản trị ở firmware4, backend xác thực RSA bằng khóa đã ghim. Tiếp tục cấp thẻ sau gián đoạn vẫn phải xác minh chữ ký.
- Mỗi lệnh20/21 cần chứng minh mới gắn đúng số tiền và revision; applet giữ intent5 byte và signedRevision transient, chỉ cho tiêu thụ một lần. VERIFY/LOGOUT/deselect xóa quyền cũ.
- Backend xác minh `SHA256withRSA` trước khi gửi lệnh biến động số dư. Chữ ký sai/sai nonce/ID/amount/revision không được đi tiếp tới lệnh tiền.
- Đây là **xác thực thẻ một chiều**. Chưa có xác thực terminal nạp tiền hoặc secure messaging. Không coi đây là ví tiền thật đã an toàn production trước thiết bị tùy ý.

### 12.6. Bảng lệnh bổ sung và mã lỗi

| CLA80 / INS | Payload / kết quả |
|---|---|
| 0D | Phiên bản0400 |
| 0F | 8 byte: ready hoặc loại lỗi âm, stage, reason2, RAM ban đầu2, RAM còn lại2 |
| 0C P1=0/1 | RSA modulus256 / exponent |
| 0E | operation1 + amount4 + nonce32; short APDU case4 Le256; trả chữ ký256 |
| 12 FF00 | BEGIN, tổng chiều dài JPEG2BE |
| 12 offsetHi/Lo | WRITE1–128 byte đúng thứ tự |
| 12 FF01 | COMMIT digest SHA25632; tăng revision đúng1 lần |
| 12 FF02 | Hủy phiên upload, giữ ảnh cũ |
| 13 offsetHi/Lo | Đọc khối ảnh; offset chia hết128 |
| 16 | Ba độ dài1 byte + quê quán/phone/email UTF-8; cập nhật một lần |

6982 thiếu PIN/quyền giao dịch; 6983 khóa PIN; 6984 lỗi MAC/chữ ký; 6985 sai vòng đời/chưa khởi tạo; 6A80 dữ liệu/offset/hash sai. Backend che PIN, OTP, management key và dữ liệu hồ sơ/ảnh khỏi log APDU trả về web. Đường PC/SC vẫn chưa mã hóa: log che dữ liệu không thay thế secure messaging.

### 12.7. Kết quả đã chạy trên JCIDE/JCVM

Ngày11/12/2026, đầu đọc JAVACOS Virtual Contact Reader0:

- Đã sửa project từ SDK2.2.1 sang2.2.2 và Refresh để nhận CardVault/CardIdentity/CardHmac. Source cũ/CAP cũ và bản editor đã được lưu trong `jcide-applet/backups/before-crypto-v4/` trước thay.
- INS0D thực tế0400; INS0F xác nhận initialized. Từng ghi nhận RAM dành cho applet ban đầu1755 byte; bản tối ưu còn khoảng204 byte sau khởi tạo (có thể thay đổi theo engine/runtime).
- Chữ ký challenge256 byte từ JCVM được Java SHA256withRSA xác minh true. RSA private primitive khoảng40ms ở phép đo mẫu; đây là số đo simulator, không suy ra tốc độ thẻ phần cứng.
- Cấp hồ sơ/tài khoản demo mới, cấp mã **KOS2612111611054**, kích hoạt PIN, ghi và đọc lại avatar tổng hợp **1810 byte** giống từng byte.
- Sửa quê quán/phone/email giữ ảnh; đổi PIN4→6 số vẫn đọc ảnh; logout/kết nối lại xác thực RSA rồi giải mã được ảnh.
- Nạp100.000, thanh toán2.500 bằng PIN mới + RSA; số dư97.500. Reset PIN bằng quản trị + OTP giữ nguyên ảnh/hồ sơ/số dư. Khóa/mở khóa/thu hồi/khôi phục được thực hiện trên applet; quét thẻ khóa/thu hồi bị từ chối.
- Bản backend cuối đã kiểm tra thêm 3 PIN sai làm khóa chip và quản trị hiển thị BLOCKED, sau phục hồi chuyển READY; ảnh và số dư97.500 giữ nguyên.
- Tài khoản demo đăng nhập riêng thành công. PIN thẻ demo cuối cùng2468; thông tin tài khoản demo chỉ lưu cục bộ trong `backend/target/crypto-demo-state.json`, không ghi vào tài liệu mật khẩu thật.
- PBKDF2 trên JCVM: tạo PIN khoảng6,955s, verify khoảng6,373s ở một lần đo. UI cần giữ trạng thái chờ trong lúc thực thi. Nếu đổi số vòng phải benchmark lại và công bố; không tự hạ vòng để che độ trễ.
- Bản reservation demo cấp dở ở lần chẩn đoán trước đã thu hồi; không tái dùng ID hay ghi đè public key cũ. Dữ liệu hồ sơ/tài khoản/lịch sử có sẵn trước khi thử vẫn giữ trong SQL.

### 12.8. Cách chạy lại kiểm chứng

```powershell
./jcide-applet/build.ps1
mvn -f jcide-applet/tests/pom.xml test
$env:LOCKER_RUN_DB_TESTS='true'
mvn -f backend/pom.xml test
cd frontend
npm run test:pin
npm run build:backend
```

Kết quả cuối: **44 kiểm thử backend, 7 kiểm thử applet, 25 kiểm thử frontend đều đạt**, không bỏ qua ca nào; build web, JAR và converter CAP thành công.

`CardProtocolTest`: chạy source applet thực trên jCardSim, vector HMAC RFC4231, KEK PBKDF2 so với JCE, MAC sai, IV mới, ảnh4096 byte, upload dở, reset/đổi PIN, PIN khóa và cả hai nhánh ký RSA. `CardAppletIntegrationTest`: backend thật + applet thật, chỉ thay đường vận chuyển PC/SC bằng simulator; không mock thuật toán.

`CardCryptoIdentityTest`: không ghi đè khóa ghim, không nhận khóa lần đầu cho ACTIVE, chữ ký sai khóa/nonce/amount/ID/revision bị từ chối. Test SQL dùng schema locker_it_* riêng; migrationV1–V9 được kiểm tra, không sửa checksum migration cũ.

Các tool `CardProbe.java`, `CryptoProbe.java`, `RsaProbe.java` đọc trạng thái/challenge. `crypto-live-smoke.py` **có tạo hồ sơ/tài khoản demo và biến động số dư trên simulator đang chọn**; chỉ chạy khi chủ hệ thống cho phép và hiểu đúng thẻ mục tiêu. Không chạy lại tùy tiện trên thẻ thật.

## 13. Nguồn bổ sung cho HMAC và kiểm thử

- [RFC2104 — HMAC](https://www.rfc-editor.org/rfc/rfc2104): định nghĩa inner/outer pad và cấu trúc HMAC.
- [RFC4231 — Test vectors HMAC SHA2](https://www.rfc-editor.org/rfc/rfc4231): vector đối chiếu CardHmac; không tự đặt một công thức hash có khóa rồi gọi là HMAC.
