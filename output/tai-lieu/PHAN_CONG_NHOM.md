# Phân công nhóm Smart Locker

Bản phân công ngày 29/12/2026 áp dụng cho phần chuẩn bị bảo vệ và nghiệm thu phiên bản hiện tại. Quân, Pháo và Phúc phụ trách toàn bộ chức năng kỹ thuật. Phong hỗ trợ ảnh, trình bày và hậu cần.

| Thành viên | Mã sinh viên | Trách nhiệm chính | Tỷ trọng |
| --- | --- | --- | ---: |
| **Bùi Thanh Quân** | CT070242 | Nhóm trưởng, backend và quản trị | **40%** |
| **Vũ Bá Pháo** | CT070238 | Java Card, mật mã và phiên PIN | **30%** |
| **Hoàng Bảo Phúc** | CT070240 | Android, kiosk và thanh toán | **25%** |
| **Hoàng Phong** | CT070239 | Hỗ trợ trình bày và minh họa | **5%** |
| **Tổng** | | | **100%** |

Tỷ lệ là đề xuất phân bổ khối lượng công việc, không dùng để xác nhận tác giả từng dòng mã hoặc quy đổi thành điểm. Các tỷ lệ chi tiết bên dưới tính trên tổng khối lượng của nhóm. Bảng này dùng cho đợt phân công mới, độc lập với bản báo cáo đã chốt.

[Ôn tập 40 câu kỹ thuật, 8 câu mở rộng và 16 câu theo thành viên](SmartLocker_QA_BaoVe.docx)

## 1. Bùi Thanh Quân (40%)

### Hồ sơ và quyền quản trị (10%)

Phụ trách API và màn hình quản trị. Tạo, tìm, sửa và xóa mềm hồ sơ, sinh tên tài khoản, cấp lại mật khẩu, thu hồi phiên và chặn xóa khi còn thẻ chưa thu hồi.

- **Mã nguồn và tài liệu** — `UserAccountService.java`, `AdminSessionInterceptor.java`, `AdminProfilesPanel.jsx`
- **Cách bàn giao** — Tạo hai hồ sơ trùng tên, cấp lại mật khẩu và chứng minh phiên cũ hết hiệu lực. Thử xóa hồ sơ khi thẻ còn hoạt động.

### PC/SC và nghiệp vụ tủ (10%)

Điều phối đầu đọc, lưu khóa công khai khi phát hành, kiểm tra RSA, ghi nhật ký thao tác, giữ ngăn, thu giờ đầu và tính phí khi lấy đồ.

- **Mã nguồn và tài liệu** — `CardSession.java`, `CardArchiveService.java`, `KioskService.java`, `RentalWorkflowService.java`
- **Cách bàn giao** — Đối chiếu trạng thái lượt thuê, số tiền và revision trước và sau giao dịch. Phối hợp Pháo khi có lỗi APDU.

### SePay và PostgreSQL (12%)

Chịu trách nhiệm ký form, xác minh đơn qua API, chặn nhận trùng, đối soát khoản chờ và bảo toàn lịch sử khi cập nhật schema. Quản lý đơn phía admin.

- **Mã nguồn và tài liệu** — `TopupService.java`, `SePayGateway.java`, `AdminTopups.jsx`, `V17__retire_legacy_payments.sql`
- **Cách bàn giao** — Dùng một mã đơn xuyên suốt. Đối chiếu payment_orders với card_operations và xác nhận lần nhận thứ hai không cộng lại.

### Tích hợp và nghiệm thu (8%)

Thống nhất hợp đồng API, rà soát phân tích 14 bảng và sơ đồ, phối hợp kiểm thử backend với applet, web và Android. Điều phối buổi bảo vệ.

- **Mã nguồn và tài liệu** — `TopupFlowTest.java`, `CardAppletIntegrationTest.java`, `docs/PHAN_TICH_CO_SO_DU_LIEU.md`
- **Cách bàn giao** — Tổng hợp ca đạt, ca chưa thử trên thiết bị thật và bằng chứng đã che thông tin nhạy cảm.

## 2. Vũ Bá Pháo (30%)

### Applet và vòng đời thẻ (8%)

Phụ trách giao thức v5, cấp phát và khóa định danh, bắt buộc đổi PIN mặc định, giới hạn số lần thử, khóa, thu hồi và phục hồi trên chip.

- **Mã nguồn và tài liệu** — `LockerCardApplet.java`, `CardProtocol.java`, `CardAdminCommands.java`
- **Cách bàn giao** — Trình bày trạng thái trước và sau kích hoạt. Phân biệt hết lượt PIN với khóa quản trị và báo mất tại DB.

### Khóa và dữ liệu trên chip (9%)

Giải thích và kiểm tra khóa chính, KEK, bản bọc phục hồi, AES-CBC, HMAC, ảnh theo đoạn, ví và thao tác chốt revision.

- **Mã nguồn và tài liệu** — `CardVault.java`, `CardHmac.java`, `CardData.java`, `CardWallet.java`
- **Cách bàn giao** — Đối chiếu dữ liệu sau đổi và phục hồi PIN. Trình bày ca bản ghi lỗi bị từ chối trên trình mô phỏng.

### Chứng minh RSA (7%)

Chịu trách nhiệm phần ký trên thẻ và quy ước thông điệp. Cùng Quân đối chiếu khóa đã ghim, nonce, mã thao tác, số tiền và revision ở phía máy chủ.

- **Mã nguồn và tài liệu** — `CardIdentity.java`, `CardCrypto.java`, `CardCryptoIdentityTest.java`
- **Cách bàn giao** — Mô tả gói 37 byte, thông điệp v5 65 byte, chữ ký 256 byte và kết quả khi nội dung không khớp.

### Phiên PIN xuyên suốt (6%)

Phụ trách quy tắc phiên trên chip, backend và web, gồm cờ giao dịch, thao tác gia hạn, hết hạn sau 120 giây, đăng xuất và xử lý đổi thẻ. Chuẩn bị CAP và phép thử trên JCardSim.

- **Mã nguồn và tài liệu** — `PinSessionLease.java`, `useCardIdleTimeout.js`, `cardIdleTimer.js`, `CardProtocolTest.java`
- **Cách bàn giao** — Chứng minh tải trạng thái nền không kéo dài phiên. Bàn giao điều kiện yêu cầu PIN cho Phúc tích hợp màn hình kiosk.

## 3. Hoàng Bảo Phúc (25%)

### Đăng nhập và dữ liệu Android (7%)

Phụ trách cấu hình server, đăng nhập, bắt buộc đổi mật khẩu tạm, bảo vệ phiên, chọn thẻ, tải số dư đồng bộ và phân trang lịch sử.

- **Mã nguồn và tài liệu** — `LockerRepository.kt`, `SecureSessionStorage.kt`, `LockerViewModel.kt`
- **Cách bàn giao** — Chứng minh tài khoản tạm chưa được xem thẻ, đăng xuất xóa phiên và đổi thẻ không hiển thị nhầm lịch sử.

### Tạo và kiểm tra đơn (7%)

Quản lý mã yêu cầu, chặn bấm lặp, mở checkout đúng nguồn, cập nhật giao diện khi kiểm tra đơn và phân biệt trạng thái thanh toán với trạng thái ghi chip.

- **Mã nguồn và tài liệu** — `TopupPanel.kt`, `LockerApi.kt`, `SePayCheckoutActivity.kt`, `CheckoutDialog.kt`
- **Cách bàn giao** — Trình bày đơn PENDING, PAID/WAITING và CREDITED. Chỉ ra khách hàng cần làm gì ở từng bước.

### Kiosk và nhận tiền (8%)

Phụ trách màn hình sử dụng thẻ, sửa liên hệ và ảnh, ví, gửi và lấy đồ, nhập PIN theo quy tắc Pháo bàn giao, hiển thị khoản chờ và nhận tiền trên đúng thẻ.

- **Mã nguồn và tài liệu** — `KioskPage.jsx`, `useKioskController.js`, `TopupClaims.jsx`, `CardPinModal.jsx`
- **Cách bàn giao** — Thử lấy đồ không phát sinh phí và nhận khoản chờ. Đổi thẻ phải xóa danh sách cũ. Đối chiếu số dư với Quân.

### Bản cài và kiểm thử phía khách (3%)

Chuẩn bị APK, kiểm tra địa chỉ server và hành vi WebView, kiểm thử trạng thái giao diện và phối hợp demo điện thoại tới kiosk.

- **Mã nguồn và tài liệu** — `LockerViewModelTest.kt`, `SePayNavigationTest.kt`, `ApiContractTest.kt`
- **Cách bàn giao** — Ghi phiên bản APK, điểm kiểm tra kết nối và kết quả thực tế. Nêu rõ phần nào mới chạy mô phỏng.

## 4. Hoàng Phong (5%)

### Ảnh minh họa (2%)

Sắp xếp ảnh giao diện theo thứ tự demo, đặt tên, rà chú thích và kiểm tra ảnh dùng dữ liệu mẫu đã che thông tin riêng tư.

- **Tư liệu cần có** — Ảnh minh họa do ba thành viên phụ trách chức năng bàn giao.
- **Cách bàn giao** — Đánh dấu bước nào có ảnh và bước nào còn thiếu. Không dùng ảnh màn hình thay cho bằng chứng ghi chip.

### Rà soát hiển thị (2%)

Đọc lại nội dung tiếng Việt, tên nút, lỗi chính tả, chữ tràn hoặc bị che. Ghi màn hình, thao tác và kết quả quan sát để người phụ trách xử lý.

- **Tư liệu cần có** — Danh sách nhận xét về màn hình quản trị, kiosk và Android.
- **Cách bàn giao** — Chuyển lỗi quản trị cho Quân, vấn đề quy tắc PIN cho Pháo và lỗi hiển thị ứng dụng cho Phúc.

### Hậu cần buổi demo (1%)

Kiểm tra thứ tự trình chiếu, khả năng đọc trên máy chiếu, liên kết tài liệu và mốc chuyển người trình bày.

- **Tư liệu cần có** — Kịch bản demo và danh sách tệp đã được nhóm duyệt.
- **Cách bàn giao** — Báo tệp thiếu hoặc khó đọc để nhóm bổ sung. Không quản lý khóa, thao tác dữ liệu thật hay quyết định kết quả nghiệm thu.

## Phối hợp trong buổi bảo vệ

| Tình huống | Người trình bày | Điểm cần đối chiếu |
| --- | --- | --- |
| Hồ sơ trùng tên và mất mật khẩu tạm | Quân | Tên đăng nhập riêng, thu hồi phiên cũ và bắt đổi mật khẩu |
| Cấp thẻ, đổi PIN lần đầu và mở phiên | Quân → Pháo | Cùng mã thẻ ở sổ cấp phát và chip, khóa RSA được ghim, trạng thái đã kích hoạt |
| Chứng minh AES và RSA | Pháo → Quân | Bản ghi được bảo vệ trong trình mô phỏng và chữ ký được backend xác minh |
| Đơn SePay 50.000 đồng trên ví có 20.000 đồng | Phúc → Quân → Pháo → Phúc | Tạo đơn, xác nhận PAID, ghi đúng một lần và đọc lại 70.000 đồng |
| Thuê ngăn 5.000 đồng/giờ trong 61 phút | Phúc → Quân | Thu trước 5.000 đồng, thu thêm 5.000 đồng khi lấy, ví còn 60.000 đồng |
| Minh họa và chuyển phần | Phong | Xếp đúng tài liệu, kiểm tra khả năng đọc, đánh dấu bước chưa có ảnh |

Số tiền và thời gian trên là ví dụ với một thẻ, không phát sinh giao dịch khác. Mỗi người phụ trách kỹ thuật tự xác nhận kết quả phần mình và phân biệt kiểm thử tự động, mô phỏng Sandbox với chạy trên thiết bị thật.
