# Phân tích cơ sở dữ liệu Smart Locker

Cập nhật theo mã nguồn ngày **29/12/2026**, sau các migration **V1–V15**. Tài liệu phân tích thiết kế PostgreSQL của dự án, kết hợp sơ đồ người dùng cung cấp với các ràng buộc SQL và nghiệp vụ đang triển khai.

## 1. Mục tiêu và phạm vi lưu trữ

Cơ sở dữ liệu phục vụ quản lý hồ sơ, tài khoản đăng nhập, đăng ký thẻ, ngăn tủ, lượt thuê, thanh toán và đối soát. Các bảng liên kết bằng mã định danh thay vì chép toàn bộ thông tin người dùng vào từng giao dịch.

| Thành phần | Dữ liệu chịu trách nhiệm |
| --- | --- |
| PostgreSQL | Hồ sơ, tài khoản, phiên đăng nhập, tủ, lượt thuê, đơn thanh toán, registry thẻ và lịch sử đồng bộ |
| Java Card/applet | PIN, khóa trên chip, hồ sơ/ảnh trên thẻ và số dư ví trên chip |
| Backend | Kiểm tra quyền, điều phối PC/SC, chuyển trạng thái nghiệp vụ và đối soát giữa database, chip và cổng thanh toán |

`card_accounts.balance` là **số dư đã đồng bộ gần nhất**, có thể chưa phản ánh trạng thái chip hiện tại. Thanh toán SePay thành công chưa đồng nghĩa tiền đã được ghi vào thẻ. Sửa hồ sơ trong database cũng không tự ghi lại hồ sơ trên chip.

## 2. Sơ đồ cơ sở dữ liệu

![Sơ đồ quan hệ schema public của Smart Locker](assets/database/smart_locker_public.png)

*Hình 1. Sơ đồ gốc từ file `smart_locker - public.png` do người dùng cung cấp, được đưa vào repo nguyên trạng.*

Schema trong thiết kế có **13 bảng do ứng dụng tạo**, **1 bảng quản lý migration của Flyway** và sequence cấp mã `kiosk_card_serial`. Sơ đồ thể hiện bảng/cột và các liên kết; điều kiện của chỉ mục, `CHECK`, giá trị mặc định và quy tắc ở tầng service cần đối chiếu thêm với migration và mã nguồn.

### 2.1. Phân nhóm bảng

| Nhóm | Bảng | Vai trò |
| --- | --- | --- |
| Người dùng | `user_profiles` | Hồ sơ cá nhân và trạng thái xóa mềm |
| Người dùng | `user_accounts` | Tài khoản đăng nhập gắn với hồ sơ |
| Người dùng | `user_access_tokens` | Phiên đăng nhập bằng bearer token |
| Thẻ | `card_accounts` | Registry thẻ, dữ liệu đồng bộ và trạng thái quản trị |
| Thẻ | `card_snapshots` | Các bản chụp dữ liệu thẻ theo thời gian |
| Thẻ | `card_operations` | Nhật ký thao tác và bằng chứng phục vụ đối soát |
| Cấp mã | `card_id_reservations` | Sổ giữ chỗ mã thẻ, tránh cấp lại mã cũ |
| Cấp mã | `card_id_counters` | Bộ đếm thuộc cơ chế mã cũ, được giữ tương thích |
| Tủ và thuê | `lockers` | Danh mục ngăn tủ, kích cỡ và đơn giá |
| Tủ và thuê | `rentals` | Lượt thuê, thời gian sử dụng và chi phí |
| Thanh toán | `payment_orders` | Đơn SePay và tiến độ ghi tiền vào chip |
| Vận hành | `kiosk_settings` | Cấu hình độ lệch thời gian của kiosk |
| Vận hành | `legacy_imports` | Đánh dấu các lần nhập dữ liệu cũ |
| Hạ tầng | `flyway_schema_history` | Lịch sử migration do Flyway quản lý |

### 2.2. Quan hệ chính

```mermaid
erDiagram
    user_profiles ||--o| user_accounts : "co tai khoan"
    user_profiles o|--o{ card_accounts : "lich su cap the"
    user_accounts ||--o{ user_access_tokens : "co phien dang nhap"
    user_accounts ||--o{ payment_orders : "tao don"
    card_accounts ||--o{ payment_orders : "nhan tien"
    card_accounts ||--o{ card_snapshots : "co ban chup"
    card_accounts ||--o{ card_operations : "co nhat ky"
    card_accounts ||--o{ rentals : "thue"
    lockers ||--o{ rentals : "duoc thue"
    rentals o|--o{ card_operations : "lien quan thao tac"
```

| Quan hệ | Cột liên kết | Ý nghĩa và giới hạn |
| --- | --- | --- |
| Hồ sơ → tài khoản | `user_accounts.profile_code` → `user_profiles.profile_code` | Một hồ sơ có tối đa một tài khoản do FK kết hợp `UNIQUE`; hồ sơ cũ có thể chưa có tài khoản |
| Hồ sơ → thẻ | `card_accounts.profile_code` → `user_profiles.profile_code` | Một hồ sơ có nhiều thẻ trong lịch sử; chỉ mục có điều kiện hạn chế thẻ hiện hành chưa thu hồi |
| Tài khoản → phiên | `user_access_tokens.account_id` → `user_accounts.id` | Một tài khoản có nhiều phiên trên các thiết bị |
| Tài khoản → đơn | `payment_orders.account_id` → `user_accounts.id` | Một tài khoản tạo nhiều đơn thanh toán |
| Thẻ → đơn | `payment_orders.card_id` → `card_accounts.card_id` | Mỗi đơn chỉ định một thẻ nhận tiền |
| Thẻ → snapshot/nhật ký | `card_snapshots.card_id`, `card_operations.card_id` → `card_accounts.card_id` | Một thẻ có nhiều bản chụp và thao tác |
| Tủ → lượt thuê | `rentals.locker_id` → `lockers.id` | Một tủ có nhiều lượt thuê theo thời gian, tối đa một lượt đang mở |
| Thẻ → lượt thuê | `rentals.card_id` → `card_accounts.card_id` | Một thẻ có nhiều lượt thuê; service hiện giới hạn tối đa hai lượt đang mở |
| Lượt thuê → thao tác | `card_operations.rental_id` → `rentals.id` | Nhật ký có thể gắn với một lượt thuê; thao tác nạp tiền độc lập có thể để trống |

`card_id_reservations` không có FK tới `card_accounts`: mã phải được giữ ngay cả khi cấp phát chưa hoàn tất. `card_id_counters` và `card_id_reservations` cũng không có FK nối hai cột `date_key`. `assigned_username` và `ma_nd` là dữ liệu lưu trong bản ghi thẻ, không phải khóa ngoại tới tài khoản/hồ sơ.

## 3. Quy ước dữ liệu

- **Khóa chính (PK):** định danh duy nhất của bản ghi. **Khóa ngoại (FK):** liên kết có ràng buộc tới bản ghi cha.
- Tiền lưu bằng số nguyên, chủ yếu `BIGINT`, theo đơn vị đồng Việt Nam; không dùng số thực cho số dư và chi phí.
- Các thời điểm nghiệp vụ dùng `TIMESTAMPTZ`. Ngày sinh hiện lưu chuỗi `VARCHAR(10)` dạng `yyyy-MM-dd`, được service kiểm tra hợp lệ.
- `VARCHAR(n)` là giới hạn ký tự của PostgreSQL. Hồ sơ ghi lên thẻ còn có giới hạn **byte UTF-8** do ứng dụng kiểm tra, nên chuỗi tiếng Việt có thể đạt giới hạn trước khi đủ `n` ký tự.
- `NULL` ở số dư, revision hoặc quan sát PIN biểu thị chưa có thông tin tương ứng; không được tự diễn giải thành số dư 0, revision 0 hoặc PIN đã khóa.
- Các FK ứng dụng không khai báo `ON DELETE CASCADE`; xóa bản ghi đang được tham chiếu sẽ bị ràng buộc FK ngăn lại. Quy trình xóa hồ sơ dùng xóa mềm để giữ liên kết lịch sử.

## 4. Từ điển dữ liệu

Các trường được nhóm khi cùng kiểu hoặc cùng chức năng. Kiểu dữ liệu dưới đây là trạng thái sau V15.

### 4.1. `user_profiles` — hồ sơ người dùng

| Cột | Kiểu | Ý nghĩa/ràng buộc |
| --- | --- | --- |
| `profile_code` | `VARCHAR(16)` | PK; mã hồ sơ do backend tạo |
| `full_name` | `VARCHAR(64)` | Bắt buộc; họ tên, dùng làm cơ sở sinh tên đăng nhập khi tạo tài khoản |
| `date_of_birth` | `VARCHAR(10)` | Bắt buộc, mặc định chuỗi rỗng; ngày sinh nếu được khai báo |
| `hometown` | `VARCHAR(64)` | Bắt buộc, mặc định chuỗi rỗng; quê quán |
| `phone` | `VARCHAR(32)` | Bắt buộc, mặc định chuỗi rỗng; service yêu cầu đúng 10 chữ số khi có giá trị |
| `email` | `VARCHAR(128)` | Bắt buộc, mặc định chuỗi rỗng; API hiện kiểm tra tối đa 64 byte UTF-8 để phù hợp dữ liệu thẻ |
| `created_at` | `TIMESTAMPTZ` | Bắt buộc; mặc định thời điểm tạo |
| `deleted_at` | `TIMESTAMPTZ` | Có giá trị khi đã xóa mềm; V14 bổ sung |

Hồ sơ là dữ liệu quản lý người dùng. Đổi họ tên hồ sơ không đổi tên đăng nhập đã cấp, không thay chữ ký registry và không ghi lại thẻ đã phát hành.

### 4.2. `user_accounts` — tài khoản đăng nhập

| Cột | Kiểu | Ý nghĩa/ràng buộc |
| --- | --- | --- |
| `id` | `UUID` | PK |
| `profile_code` | `VARCHAR(16)` | Bắt buộc, FK tới hồ sơ và `UNIQUE` |
| `username` | `VARCHAR(64)` | Bắt buộc, `UNIQUE`; chuẩn hóa chữ thường khi đăng nhập |
| `password_hash` | `VARCHAR(256)` | Bắt buộc; giá trị băm mật khẩu, không lưu mật khẩu rõ |
| `failed_attempts` | `INTEGER` | Bắt buộc, mặc định 0; số lần đăng nhập sai |
| `locked_until` | `TIMESTAMPTZ` | Mốc hết khóa đăng nhập tạm |
| `enabled` | `BOOLEAN` | Bắt buộc, mặc định `TRUE`; chuyển `FALSE` khi xóa hồ sơ |
| `password_change_required` | `BOOLEAN` | Bắt buộc, mặc định `FALSE`; tài khoản tự tạo mới được service đặt `TRUE` |
| `created_at` | `TIMESTAMPTZ` | Bắt buộc; thời điểm tạo |

Tên tài khoản mới được sinh từ tên hồ sơ, ví dụ `Nguyễn Văn An` → `nguyenvanan`; trùng tên sẽ thêm số. Ràng buộc `UNIQUE(username)` bảo vệ tính duy nhất ở database. Bản ghi tài khoản được giữ khi xóa mềm, vì vậy tên đăng nhập cũ vẫn được giữ chỗ.

### 4.3. `user_access_tokens` — phiên đăng nhập

| Cột | Kiểu | Ý nghĩa/ràng buộc |
| --- | --- | --- |
| `token_hash` | `VARCHAR(64)` | PK; SHA-256 của bearer token, không lưu token rõ |
| `account_id` | `UUID` | Bắt buộc; FK tới tài khoản |
| `expires_at` | `TIMESTAMPTZ` | Bắt buộc; thời điểm hết hạn |
| `created_at` | `TIMESTAMPTZ` | Bắt buộc; thời điểm tạo |

Một tài khoản có thể có nhiều phiên. Service chỉ chấp nhận token chưa hết hạn và tài khoản đang bật. Đổi mật khẩu thu hồi các phiên cũ rồi tạo phiên mới; xóa hồ sơ xóa toàn bộ token liên quan.

Admin có thể cấp lại mật khẩu tạm khi chưa bàn giao hoặc người dùng quên mật khẩu. Trong cùng transaction, service cập nhật `password_hash`, đặt `password_change_required=TRUE`, xóa khóa đăng nhập tạm (`failed_attempts=0`, `locked_until=NULL`) và xóa toàn bộ token của tài khoản. Tên đăng nhập và liên kết thẻ giữ nguyên; tài khoản đã bị vô hiệu hóa hoặc hồ sơ đã xóa không được kích hoạt lại qua chức năng này. Mật khẩu tạm mới chỉ trả trong phản hồi cấp lại, không có cột lưu mật khẩu rõ.

### 4.4. `card_accounts` — registry và bản đồng bộ thẻ

| Cột/nhóm cột | Kiểu | Ý nghĩa/ràng buộc |
| --- | --- | --- |
| `card_id` | `VARCHAR(32)` | PK; mã hiển thị, hỗ trợ cả mã cũ và mã `KIOSK` mới |
| `chip_id` | `VARCHAR(64)` | Biểu diễn định danh chip; `UNIQUE` khi khác `NULL` |
| `profile_code` | `VARCHAR(16)` | FK tùy chọn tới hồ sơ; dữ liệu thẻ cũ có thể chưa gắn hồ sơ |
| `ma_nd` | `VARCHAR(16)` | Mã người dùng lưu trong dữ liệu thẻ |
| `ho_ten`, `que_quan` | `VARCHAR(64)` | Họ tên và quê quán trong bản thẻ đã đồng bộ |
| `ngay_sinh` | `VARCHAR(10)` | Ngày sinh trong bản thẻ |
| `issued_hometown` | `VARCHAR(64)` | Quê quán lúc cấp phát, giữ riêng để kiểm tra chữ ký registry |
| `photo_base64` | `TEXT` | Ảnh đồng bộ ở dạng biểu diễn Base64 |
| `phone`, `email` | `VARCHAR(32)`, `VARCHAR(128)` | Thông tin liên hệ đã đồng bộ |
| `balance` | `BIGINT` | Số dư đồng bộ; `NULL` hoặc không âm |
| `card_revision` | `BIGINT` | Revision thẻ đồng bộ; `NULL` hoặc không âm |
| `last_seen_at`, `last_synced_at` | `TIMESTAMPTZ` | Lần thấy thẻ và lần đồng bộ gần nhất |
| `lifecycle_status` | `VARCHAR(24)` | Trạng thái cấp phát/quản trị; SQL hiện không có `CHECK` danh sách trạng thái này |
| `assigned_username` | `VARCHAR(64)` | Tên tài khoản được gắn lúc cấp phát; không phải FK |
| `admin_lock_signature` | `VARCHAR(128)` | Chữ ký kiểm tra tính toàn vẹn dữ liệu cấp phát trong registry |
| `management_key` | `VARCHAR(32)` | Khóa quản trị dạng hex; dữ liệu bí mật phục vụ thao tác đúng thẻ |
| `rsa_public_key`, `rsa_fingerprint` | `TEXT`, `VARCHAR(64)` | Khóa RSA công khai đã đăng ký và dấu vân tay của khóa |
| `crypto_protocol` | `INTEGER` | Phiên bản giao thức được ghi nhận khi đăng ký khóa |
| `pin_tries_remaining` | `INTEGER` | Số lượt thử PIN đọc từ chip; `CHECK` từ 0 đến 3 khi có giá trị |
| `pin_created`, `pin_change_required` | `BOOLEAN` | Đã tạo PIN và yêu cầu đổi PIN mặc định |
| `pin_checked_at` | `TIMESTAMPTZ` | Thời điểm quan sát trạng thái PIN |
| `created_at`, `activated_at`, `extended_updated_at` | `TIMESTAMPTZ` | Các mốc cấp phát, kích hoạt và cập nhật dữ liệu mở rộng |
| `reported_unusable_at` | `TIMESTAMPTZ` | Thời điểm báo mất/hỏng, thu hồi tại server |
| `deleted_at` | `TIMESTAMPTZ` | Ẩn bản ghi thẻ khỏi danh sách mặc định |
| `activation_otp`, `pin_salt`, `pin_hash` | `VARCHAR(16)`, `VARCHAR(64)`, `VARCHAR(128)` | Các cột cũ được giữ tương thích; không dùng để thay thế quyết định PIN trên chip |
| `failed_pin_attempts` | `INTEGER` | Bộ đếm cũ trong database; không phải nguồn xác định số lượt PIN còn lại |
| `temp_address`, `emergency_contact` | `VARCHAR(255)`, `VARCHAR(128)` | Các trường cũ, không thuộc nhóm thông tin liên hệ đang hỗ trợ |

Mỗi hồ sơ có thể có nhiều thẻ đã thu hồi. Chỉ mục `uq_profile_current_card` áp dụng cho `profile_code IS NOT NULL AND lifecycle_status <> 'REVOKED'`, ngăn một hồ sơ có hai bản ghi thẻ chưa thu hồi với trạng thái khác `NULL`. Vì đây là điều kiện SQL, hàng có `lifecycle_status IS NULL` không nằm trong chỉ mục; kiểm tra nghiệp vụ vẫn cần thiết.

### 4.5. `card_snapshots` — lịch sử bản chụp

| Cột/nhóm cột | Kiểu | Ý nghĩa/ràng buộc |
| --- | --- | --- |
| `id` | `BIGINT IDENTITY` | PK; database sinh tăng dần |
| `card_id` | `VARCHAR(32)` | Bắt buộc; FK tới thẻ |
| `ma_nd`, `ho_ten`, `ngay_sinh`, `que_quan` | `VARCHAR(16/64/10/64)` | Dữ liệu hồ sơ tại thời điểm chụp |
| `photo_base64` | `TEXT` | Ảnh tại thời điểm chụp |
| `balance`, `card_revision` | `BIGINT` | Trạng thái đã đồng bộ; `NULL` hoặc không âm |
| `captured_at` | `TIMESTAMPTZ` | Bắt buộc; thời điểm chụp |

Snapshot được thêm khi service ghi nhận dữ liệu hồ sơ/số dư thay đổi và trong các luồng hoàn tất thao tác có số dư. Đây là lịch sử quan sát của host, không phải cam kết lưu mọi thay đổi từng xảy ra trên chip.

### 4.6. `card_operations` — nhật ký thao tác

| Cột/nhóm cột | Kiểu | Ý nghĩa/ràng buộc |
| --- | --- | --- |
| `id` | `UUID` | PK; mã thao tác |
| `card_id` | `VARCHAR(32)` | Bắt buộc; FK tới thẻ |
| `operation_type` | `VARCHAR(32)` | Bắt buộc; loại thao tác, ví dụ `TOPUP` |
| `status` | `VARCHAR(16)` | Bắt buộc; `CHECK` trong `PENDING`, `SUCCEEDED`, `FAILED`, `UNKNOWN` |
| `amount` | `BIGINT` | Số tiền liên quan nếu có |
| `before_balance`, `after_balance` | `BIGINT` | Số dư quan sát trước/sau thao tác |
| `before_revision`, `after_revision` | `BIGINT` | Revision trước/sau, phục vụ đối soát |
| `rental_id` | `BIGINT` | FK tùy chọn tới lượt thuê |
| `details` | `VARCHAR(160)` | Thông tin liên kết nghiệp vụ; đơn nạp dùng `TOPUP:<mã đơn>` |
| `error_status` | `VARCHAR(64)` | Mã/trạng thái lỗi phục vụ kiểm tra |
| `created_at`, `completed_at` | `TIMESTAMPTZ` | Thời điểm bắt đầu bắt buộc; thời điểm hoàn tất có thể trống |

`UNKNOWN` biểu thị kết quả chưa xác định, chẳng hạn mất kết nối trong lúc ghi thẻ. Không được coi trạng thái này là thất bại để tự chạy lại giao dịch tiền. Liên kết đơn thanh toán qua `details` hiện là quy ước của service, chưa có FK `payment_order_id` trong bảng này.

### 4.7. `lockers` — danh mục tủ

| Cột | Kiểu | Ý nghĩa/ràng buộc |
| --- | --- | --- |
| `id` | `INTEGER` | PK; số ngăn tủ |
| `size_code` | `VARCHAR(1)` | Bắt buộc; `CHECK` trong `S`, `M`, `L` |
| `hourly_rate` | `BIGINT` | Bắt buộc, lớn hơn 0; đơn giá hiện hành |

V1 tạo 12 ngăn tủ mẫu. Trạng thái bận/rảnh được suy ra từ lượt thuê đang mở, không lưu thêm một cờ `occupied` dễ lệch khỏi lịch sử thuê.

### 4.8. `rentals` — lượt thuê

| Cột/nhóm cột | Kiểu | Ý nghĩa/ràng buộc |
| --- | --- | --- |
| `id` | `BIGINT IDENTITY` | PK |
| `locker_id` | `INTEGER` | Bắt buộc; FK tới ngăn tủ |
| `card_id` | `VARCHAR(32)` | Bắt buộc; FK tới thẻ sử dụng |
| `status` | `VARCHAR(24)` | Bắt buộc; `CHECK` năm trạng thái ở mục 6 |
| `start_at`, `end_at` | `TIMESTAMPTZ` | Bắt đầu bắt buộc; kết thúc có thể chưa xác định |
| `hourly_rate` | `BIGINT` | Bắt buộc, lớn hơn 0; đơn giá chốt cho lượt thuê |
| `paid` | `BIGINT` | Bắt buộc, không âm; số tiền đã thanh toán |
| `minutes`, `hours`, `total` | `BIGINT` | Thời lượng và tổng tiền tính được; có thể trống khi chưa kết thúc |
| `created_at` | `TIMESTAMPTZ` | Bắt buộc; thời điểm tạo bản ghi |

Lưu riêng `rentals.hourly_rate` bảo toàn đơn giá của lượt thuê khi quản trị thay đổi giá trong `lockers`. SQL hiện chưa đặt `CHECK` cho mọi quan hệ giữa thời gian, thời lượng và tổng tiền; việc tính toán/chuyển trạng thái thuộc service.

### 4.9. `payment_orders` — đơn nạp SePay

| Cột/nhóm cột | Kiểu | Ý nghĩa/ràng buộc |
| --- | --- | --- |
| `id` | `VARCHAR(40)` | PK; mã đơn |
| `account_id` | `UUID` | Bắt buộc; FK tới tài khoản tạo đơn |
| `card_id` | `VARCHAR(32)` | Bắt buộc; FK tới thẻ nhận tiền |
| `request_key` | `UUID` | Bắt buộc; khóa chống tạo đơn lặp, duy nhất trong phạm vi tài khoản |
| `amount` | `BIGINT` | Bắt buộc; `CHECK` từ 1.000 đến 5.000.000 đồng |
| `payment_status` | `VARCHAR(16)` | Bắt buộc, mặc định `PENDING`; `PENDING`, `PAID`, `FAILED` |
| `credit_status` | `VARCHAR(16)` | Bắt buộc, mặc định `WAITING`; `WAITING`, `PROCESSING`, `CREDITED`, `REVIEW` |
| `provider`, `checkout_token` | `VARCHAR(16)`, `UUID` | SEPAY cho đơn mới; token checkout duy nhất, thời hạn mở 15 phút |
| `order_url` | `TEXT` | Liên kết checkout của backend, không chứa Secret Key |
| `qr_code` | `TEXT` | Cột lịch sử, luồng SePay hiện tại không sử dụng |
| `gateway_error_code` | `INTEGER` | Cột lịch sử, luồng SePay hiện tại không sử dụng |
| `provider_transaction` | `VARCHAR(64)` | Mã giao dịch cổng, `UNIQUE` khi có giá trị |
| `created_at` | `TIMESTAMPTZ` | Bắt buộc; thời điểm tạo |
| `paid_at`, `credited_at`, `checked_at` | `TIMESTAMPTZ` | Các mốc xác nhận thanh toán, ghi tiền vào chip và truy vấn trạng thái |

Hai trạng thái thanh toán và ghi thẻ được lưu riêng vì giao dịch qua cổng và lệnh APDU không diễn ra trong cùng một transaction PostgreSQL. Các FK đảm bảo tài khoản và thẻ tồn tại; việc tài khoản có sở hữu đúng thẻ hay không được backend kiểm tra thêm.

### 4.10. Cấp mã thẻ

| Bảng/đối tượng | Cột | Kiểu và vai trò |
| --- | --- | --- |
| `card_id_reservations` | `card_id` | `VARCHAR(32)`, PK; mã đã giữ chỗ |
| `card_id_reservations` | `chip_id` | `VARCHAR(64)`, `UNIQUE`; biểu diễn mã chip tương ứng |
| `card_id_reservations` | `date_key` | `VARCHAR(8)`; mã mới dùng ngày `yyyyMMdd` |
| `card_id_reservations` | `serial_number` | `INTEGER`; số thứ tự; cặp `(date_key, serial_number)` duy nhất |
| `card_id_reservations` | `reserved_at` | `TIMESTAMPTZ`, bắt buộc, mặc định thời điểm giữ chỗ |
| `card_id_counters` | `date_key` | `VARCHAR(6)`, PK, `CHECK` sáu chữ số; cấu trúc mã cũ |
| `card_id_counters` | `last_value` | `INTEGER`, bắt buộc, `CHECK` từ 0 đến 9.999.999 |
| `kiosk_card_serial` | Giá trị sequence | `BIGINT`, từ 1 đến 9.999.999; cơ chế cấp số hiện tại |

Mã mới có dạng `KIOSK` + `yyyyMMdd` + số thứ tự 7 chữ số, ví dụ `KIOSK202612280000001`. Sequence hiện dùng chung, **không đặt lại theo ngày**. `CardIdAllocator` giữ chỗ trong transaction riêng (`REQUIRES_NEW`); số đã lấy không được hoàn lại chỉ vì lần cấp phát sau đó thất bại. Không xóa sổ giữ chỗ khi thu hồi/ẩn thẻ.

### 4.11. Bảng vận hành và migration

| Bảng | Cột | Kiểu và ý nghĩa |
| --- | --- | --- |
| `kiosk_settings` | `id` | `SMALLINT`, PK, `CHECK(id = 1)`; một bản ghi cấu hình |
| `kiosk_settings` | `offset_minutes` | `BIGINT`, bắt buộc, mặc định 0; độ lệch thời gian mô phỏng kiosk |
| `legacy_imports` | `import_key` | `VARCHAR(64)`, PK; định danh lần nhập dữ liệu cũ |
| `legacy_imports` | `source_path` | `TEXT`, bắt buộc; đường dẫn nguồn đã nhập |
| `legacy_imports` | `imported_at` | `TIMESTAMPTZ`, bắt buộc; thời điểm nhập |
| `flyway_schema_history` | `installed_rank`, `version`, `description`, `type`, `script` | Thứ tự, phiên bản và mô tả migration; Flyway tự tạo/quản lý cấu trúc |
| `flyway_schema_history` | `checksum`, `installed_by`, `installed_on`, `execution_time`, `success` | Thông tin kiểm tra và kết quả áp dụng migration |

`flyway_schema_history` không phải bảng giao dịch của người dùng. Không sửa tay checksum hoặc xóa lịch sử để ép một migration đã áp dụng chạy lại.

## 5. Khóa, chỉ mục và toàn vẹn dữ liệu

| Ràng buộc/chỉ mục | Tác dụng |
| --- | --- |
| PK của mỗi bảng | Ngăn trùng định danh, hỗ trợ truy cập bản ghi |
| `UNIQUE(user_accounts.profile_code)` | Tối đa một tài khoản cho mỗi hồ sơ |
| `UNIQUE(user_accounts.username)` | Ngăn trùng tên đăng nhập kể cả hai request cùng tạo |
| `uq_profile_current_card` | Tối đa một thẻ chưa thu hồi có trạng thái khác `NULL` cho mỗi hồ sơ |
| `uq_card_chip_id` | Tránh đăng ký trùng mã chip khi đã có mã |
| `ux_rentals_open_locker` | Một ngăn tủ chỉ có một lượt `PAYMENT_PENDING`, `ACTIVE` hoặc `RETRIEVAL_PENDING` |
| `ix_rentals_open_card` | Hỗ trợ tìm lượt thuê đang mở của thẻ; V2 đã thay chỉ mục duy nhất cũ bằng chỉ mục thường |
| `ix_rentals_history`, `ix_rentals_card_history` | Hỗ trợ đọc lịch sử theo thời gian và theo thẻ |
| `ix_card_snapshots_card_time`, `ix_card_operations_card_time` | Hỗ trợ xem lịch sử/snapshot của thẻ theo thời gian |
| `idx_cards_profile`, `idx_user_tokens_expiry` | Hỗ trợ tra cứu thẻ theo hồ sơ và dọn phiên hết hạn |
| `UNIQUE(payment_orders.account_id, request_key)` | Chống tạo đơn lặp do nhấn lại hoặc gửi lại request |
| `UNIQUE(payment_orders.provider_transaction)` | Tránh gắn cùng giao dịch cổng vào nhiều đơn |
| `ix_payment_orders_account`, `ix_payment_orders_card` | Hỗ trợ danh sách đơn theo tài khoản/thẻ và thời điểm |
| `CHECK` ở đơn thanh toán | Tiến trình ghi tiền khác `WAITING` phải có `payment_status='PAID'`; đơn `PAID` phải có `provider_transaction` |

Ràng buộc database và quy tắc service bổ trợ nhau. Ví dụ: tối đa hai tủ đang thuê trên một thẻ là quy tắc trong `RentalWorkflowService`, không phải một `CHECK` đếm các hàng trong SQL. `lifecycle_status` cũng được chuyển bởi service thay vì một enum/check PostgreSQL.

## 6. Phân tích luồng nghiệp vụ và trạng thái

### 6.1. Tạo hồ sơ, tài khoản và cấp thẻ

1. Tạo `user_profiles`, tự sinh tài khoản trong `user_accounts` và mật khẩu tạm; hai bước nằm trong transaction của service.
2. Khi cấp thẻ, giữ chỗ mã trong `card_id_reservations` trước khi ghi chip; registry có trạng thái `PERSONALIZING` để có thể tiếp tục lần cấp dở.
3. Ghi đúng thẻ thành công, backend cập nhật `ISSUED_INACTIVE` và yêu cầu đổi PIN mặc định.
4. Sau khi chủ thẻ đổi PIN mặc định, thẻ được kích hoạt `ACTIVE`.
5. Ở luồng đăng nhập tài khoản, người dùng phải đổi mật khẩu tạm; `password_change_required` chuyển `FALSE` và các phiên cũ bị thu hồi. Đây là bước độc lập với đổi PIN thẻ; service cấp thẻ không yêu cầu đã đổi mật khẩu tài khoản trước đó.

`LOCKED` là khóa quản trị; `REVOKED` là thu hồi. Khóa quản trị và khóa do hết lượt thử PIN là hai loại trạng thái riêng. Các cột quan sát PIN chỉ có giá trị khi đã đọc thực tế từ chip.

### 6.2. Thuê và trả tủ

| Trạng thái `rentals.status` | Ý nghĩa |
| --- | --- |
| `PAYMENT_PENDING` | Đã giữ lượt thuê, chờ hoàn tất thao tác thanh toán trên thẻ |
| `ACTIVE` | Lượt thuê đang sử dụng |
| `RETRIEVAL_PENDING` | Đang xử lý lấy đồ và thanh toán phần còn lại |
| `COMPLETED` | Hoàn tất lượt thuê |
| `CANCELLED` | Lượt thuê đã hủy |

Luồng thông thường là `PAYMENT_PENDING → ACTIVE → RETRIEVAL_PENDING → COMPLETED`. Khi xác định thao tác bắt đầu thuê thất bại có thể hủy lượt chờ; khi lấy đồ thất bại có thể trả về `ACTIVE`. Nếu kết quả ghi tiền chưa rõ thì cần đối soát nhật ký/revision trước khi tiếp tục.

Service khóa bản ghi tủ/lượt thuê khi chuyển trạng thái; chỉ mục duy nhất trên ngăn tủ đang mở ngăn hai lượt giữ cùng một tủ. Một thẻ hiện được thuê tối đa **hai ngăn cùng lúc** theo quy tắc ứng dụng.

### 6.3. Thanh toán SePay và ghi tiền vào thẻ

1. Tạo đơn theo `(account_id, request_key)`; request lặp nhận lại đơn tương ứng thay vì tạo thêm đơn mới.
2. Backend xác minh kết quả truy vấn API SePay và chuyển `payment_status` sang `PAID` khi đủ điều kiện. Lúc này `credit_status` có thể vẫn là `WAITING`.
3. Người dùng mang đúng thẻ tới trạm, xác thực thẻ/PIN. Câu lệnh cập nhật có điều kiện chỉ cho một lần chuyển `WAITING → PROCESSING` khi đơn đã `PAID`.
4. Backend ghi tiền lên chip và lưu `card_operations`. Thành công thì đơn chuyển `CREDITED`.
5. Gặp lỗi trong lúc ghi, đơn chuyển `REVIEW` thay vì cho nhận tiền lại ngay. Đối soát tìm thao tác `TOPUP` thành công cùng thẻ, cùng số tiền và `details='TOPUP:' || payment_orders.id` để xác nhận đã ghi tiền.

Không có transaction ACID chung bao trùm PostgreSQL, SePay và chip. Thiết kế dùng khóa chống lặp, trạng thái trung gian, nhật ký và revision để phục hồi khi một thành phần mất kết nối.

### 6.4. Thu hồi thẻ và xóa hồ sơ

| Thao tác | Điều kiện/cập nhật |
| --- | --- |
| Thu hồi thẻ bình thường | Với thẻ đã cấp có khóa quản trị, cần đúng thẻ ở đầu đọc; backend ghi `REVOKED` xuống applet rồi cập nhật registry |
| Hủy cấp dở hoặc bản ghi cũ chưa có khóa quản trị | Có nhánh xử lý registry mà không ghi thu hồi xuống chip |
| Báo mất/hỏng | Không cần thẻ; server đặt `REVOKED`, ghi `reported_unusable_at`; không giả định chip đã được cập nhật |
| Thu hồi/báo mất khi còn thuê | Bị chặn nếu còn lượt `PAYMENT_PENDING`, `ACTIVE`, `RETRIEVAL_PENDING` |
| Xóa hồ sơ còn thẻ chưa thu hồi | Bị chặn HTTP 409; phải thu hồi **tất cả** thẻ liên quan, kể cả thẻ đang ẩn khỏi danh sách |
| Xóa hồ sơ đủ điều kiện | Ghi `user_profiles.deleted_at`, đặt `user_accounts.enabled=FALSE`, xóa các `user_access_tokens` trong một transaction |

Hồ sơ không có thẻ có thể xóa ngay. Hồ sơ đã xóa không xuất hiện trong danh sách mặc định; API đọc/sửa/cấp tài khoản/cấp thẻ cho mã đó trả 404. Thẻ thuộc hồ sơ đã xóa không được khôi phục. Registry, snapshot, nhật ký, lượt thuê và đơn thanh toán vẫn giữ nguyên liên kết FK.

Hai thao tác thu hồi bình thường và báo mất/hỏng cùng dẫn tới `REVOKED` tại server, nên đều đáp ứng phần kiểm tra trạng thái khi xóa hồ sơ. Thu hồi/xóa hồ sơ không tự hoàn tiền hoặc chuyển số dư. Đặc biệt, tài khoản đã bị vô hiệu hóa không còn đáp ứng điều kiện nhận tiền của đơn cũ; khoản đã thanh toán nhưng chưa ghi thẻ cần được quản trị xử lý/đối soát trước khi quyết định xóa.

## 7. Chuẩn hóa và dữ liệu lưu lặp có chủ đích

Hồ sơ, tài khoản, phiên đăng nhập, danh mục tủ, lượt thuê và đơn thanh toán được tách theo trách nhiệm. Cách tách này giảm lặp thông tin đăng nhập và tránh một bảng lớn chứa cả dữ liệu cá nhân, tủ và thanh toán.

Một số dữ liệu được lưu lặp để bảo toàn lịch sử:

- `card_accounts` giữ dữ liệu thẻ đã cấp/đồng bộ, còn `user_profiles` giữ hồ sơ hiện tại. Hai bản có thể khác nhau sau khi sửa hồ sơ hoặc cập nhật trực tiếp trên thẻ.
- `card_snapshots` cố ý lưu nhiều bản cùng thông tin ở các thời điểm khác nhau.
- `rentals.hourly_rate` giữ giá lúc thuê, độc lập với giá hiện tại trong `lockers`.
- `card_operations` giữ số dư/revision trước và sau thao tác để giải thích kết quả giao dịch.

Đây là các bản ghi phục vụ lịch sử/đối soát, không nên loại bỏ chỉ để giảm trùng cột. Tài liệu không khẳng định toàn bộ schema đạt một dạng chuẩn hình thức nếu chưa chứng minh đầy đủ các phụ thuộc hàm.

## 8. Truy vấn tra cứu mẫu

Các câu lệnh dưới đây chỉ đọc dữ liệu. Khi thao tác trên hệ thống thật, giới hạn quyền truy cập theo vai trò và không xuất khóa quản trị, token hay thông tin cá nhân không cần thiết.

### 8.1. Hồ sơ chưa xóa và số thẻ còn phải thu hồi

```sql
SELECT p.profile_code, p.full_name, a.username,
       COUNT(c.card_id) AS total_cards,
       COUNT(c.card_id) FILTER (
           WHERE c.lifecycle_status IS DISTINCT FROM 'REVOKED'
       ) AS cards_to_revoke
FROM user_profiles p
LEFT JOIN user_accounts a ON a.profile_code = p.profile_code
LEFT JOIN card_accounts c ON c.profile_code = p.profile_code
WHERE p.deleted_at IS NULL
GROUP BY p.profile_code, p.full_name, a.username
ORDER BY p.full_name;
```

### 8.2. Các ngăn tủ đang có lượt thuê mở

```sql
SELECT r.id, r.locker_id, r.card_id, r.status,
       r.start_at, r.hourly_rate, r.paid
FROM rentals r
WHERE r.status IN ('PAYMENT_PENDING', 'ACTIVE', 'RETRIEVAL_PENDING')
ORDER BY r.start_at;
```

### 8.3. Đơn đã thanh toán nhưng chưa ghi tiền hoàn tất

```sql
SELECT id, card_id, amount, payment_status, credit_status, paid_at
FROM payment_orders
WHERE payment_status = 'PAID' AND credit_status <> 'CREDITED'
ORDER BY created_at;
```

### 8.4. Nhật ký cần đối soát

```sql
SELECT id, card_id, operation_type, status,
       before_revision, after_revision, created_at
FROM card_operations
WHERE status IN ('PENDING', 'UNKNOWN')
ORDER BY created_at;
```

### 8.5. Phiên bản migration đã áp dụng

```sql
SELECT installed_rank, version, description, installed_on, success
FROM flyway_schema_history
ORDER BY installed_rank;
```

Đối chiếu lịch sử Flyway trước khi truy vấn các cột bổ sung ở V14 và V15 nếu backend chưa khởi động lại.

## 9. Lưu ý vận hành và khả năng mở rộng

| Nội dung | Phân tích |
| --- | --- |
| Sao lưu | Cần sao lưu đồng bộ dữ liệu nghiệp vụ, sổ giữ mã, sequence và cấu hình khóa ký registry của host; phục hồi database không tự phục hồi dữ liệu chip |
| Thay đổi schema | Tạo migration mới, giữ nguyên V1–V15 đã áp dụng. Hibernate hiện dùng `validate`, Flyway quản lý DDL |
| Dữ liệu nhạy cảm | Mật khẩu dùng hash, token lưu hash; `management_key` và thông tin cá nhân trong database vẫn cần được bảo vệ bằng quyền truy cập và quy trình sao lưu |
| Dung lượng | Base64 ảnh cùng snapshot có thể tăng dung lượng; cần đo kích thước và tần suất ghi trước khi chọn chính sách lưu trữ |
| Đối soát thanh toán | Liên kết đơn qua `card_operations.details` là quy ước ứng dụng; có thể cân nhắc FK chuyên biệt trong một migration tương lai nếu cần truy vấn/báo cáo chặt hơn |
| Toàn vẹn trạng thái | Có thể cân nhắc `CHECK` cho `lifecycle_status` sau khi rà soát dữ liệu cũ; hiện không có ràng buộc này trong migration |
| Nhiều trạm | PostgreSQL bảo vệ FK, chỉ mục duy nhất và khóa hàng trong các transaction được triển khai; khóa `synchronized` của đầu đọc chỉ có phạm vi một tiến trình backend |
| Hiệu năng | Chọn chỉ mục bổ sung dựa trên truy vấn thực tế và kế hoạch thực thi, không suy đoán từ số lượng bảng |

Các đề xuất trong bảng là hướng cải tiến, không phải những thay đổi đã được triển khai trong lần bổ sung tài liệu này.

## 10. Đối chiếu migration và mã nguồn

### 10.1. Lịch sử thiết kế

| Migration | Nội dung |
| --- | --- |
| [V1](../backend/src/main/resources/db/migration/V1__create_locker_archive.sql) | Tủ, cấu hình kiosk, registry/snapshot/nhật ký thẻ, thuê tủ, đánh dấu nhập dữ liệu cũ |
| [V2](../backend/src/main/resources/db/migration/V2__allow_multiple_open_rentals_per_card.sql) | Cho phép nhiều lượt thuê đang mở trên một thẻ ở mức schema |
| [V3](../backend/src/main/resources/db/migration/V3__virtual_card_lifecycle.sql) | Các trường vòng đời thẻ và dữ liệu quản trị/thông tin mở rộng |
| [V4](../backend/src/main/resources/db/migration/V4__user_profiles_and_accounts.sql) | Hồ sơ, tài khoản, token và liên kết hồ sơ–thẻ |
| [V5](../backend/src/main/resources/db/migration/V5__card_management.sql) | Khóa quản trị và ẩn bản ghi thẻ |
| [V6](../backend/src/main/resources/db/migration/V6__kos_card_identifiers.sql) | Định danh chip, sổ giữ mã và bộ đếm mã cũ |
| [V7](../backend/src/main/resources/db/migration/V7__card_contact_policy.sql) | Giữ quê quán lúc cấp phát và chính sách thông tin liên hệ |
| [V8](../backend/src/main/resources/db/migration/V8__observed_card_pin_state.sql) | Trạng thái PIN quan sát từ chip |
| [V9](../backend/src/main/resources/db/migration/V9__card_crypto_identity.sql) | Khóa công khai RSA, fingerprint và phiên bản giao thức |
| V10 | Tạo đơn thanh toán và ràng buộc chống lặp (migration lịch sử) |
| [V11](../backend/src/main/resources/db/migration/V11__kiosk_identifiers_and_initial_pin.sql) | Nới độ dài mã `KIOSK`, sequence cấp số và yêu cầu đổi PIN mặc định |
| [V12](../backend/src/main/resources/db/migration/V12__unusable_card_reporting.sql) | Ghi nhận báo mất/hỏng |
| [V13](../backend/src/main/resources/db/migration/V13__user_password_change_required.sql) | Yêu cầu đổi mật khẩu đăng nhập lần đầu |
| [V14](../backend/src/main/resources/db/migration/V14__user_profile_deletion.sql) | Xóa mềm hồ sơ để giữ nguyên liên kết lịch sử |
| V15 | Cột QR và mã lỗi truy vấn lịch sử, hiện không sử dụng |
| V16 | Provider, token checkout và mã giao dịch 64 ký tự |
| V17 | Chuyển tham chiếu nhật ký sang TOPUP, provider cũ sang LEGACY, mặc định SEPAY |

### 10.2. Các service dùng để đối chiếu nghiệp vụ

- [UserAccountService](../backend/src/main/java/locker/features/user/application/UserAccountService.java): tạo/sửa/xóa hồ sơ, sinh tài khoản, đăng nhập và token.
- [CardLifecycleService](../backend/src/main/java/locker/features/card/application/CardLifecycleService.java): cấp phát, trạng thái thẻ, thu hồi/báo mất và khôi phục.
- [CardArchiveService](../backend/src/main/java/locker/features/card/application/CardArchiveService.java): đồng bộ dữ liệu, snapshot và nhật ký đối soát.
- [CardIdAllocator](../backend/src/main/java/locker/features/card/application/CardIdAllocator.java): giữ chỗ mã bằng sequence và transaction riêng.
- [RentalWorkflowService](../backend/src/main/java/locker/features/kiosk/application/RentalWorkflowService.java): giữ lượt thuê, khóa hàng và giới hạn hai ngăn/thẻ.
- [TopupService](../backend/src/main/java/locker/features/payment/application/TopupService.java): tạo đơn, xác nhận cổng, nhận tiền vào chip và đối soát.
- [Cấu hình backend](../backend/src/main/resources/application.properties): PostgreSQL, Flyway và chế độ kiểm tra schema của Hibernate.

Xem thêm [kiến trúc hệ thống](ARCHITECTURE.md), [hướng dẫn vận hành](HUONG_DAN_SU_DUNG_A_Z.md) và [báo cáo tích hợp SePay](SEPAY_SANDBOX.md).

## Bổ sung SePay ở V16

Bảng payment_orders dùng provider SEPAY cho đơn mới; lịch sử cũ chuyển LEGACY. checkout_token là UUID duy nhất để mở form trong 15 phút. provider_transaction có giới hạn 64 ký tự. Secret Key chỉ nằm trong cấu hình backend.
