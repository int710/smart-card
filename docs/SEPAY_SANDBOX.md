# SePay Sandbox cho Smart Locker

## Dùng chung tài khoản Sandbox của nhóm

1. Cài PostgreSQL trên máy của bạn. Nếu chưa có `backend/application-local.properties`, tạo từ `backend/application-local.properties.example`, điền DB và đặt mật khẩu quản trị riêng theo [README](../README.md). Giữ nguyên file local nếu đã cấu hình.
2. Mở [sepay-sandbox.zip](../backend/sepay-sandbox.zip) bằng 7-Zip hoặc WinRAR. Nhận mật khẩu giải nén qua kênh riêng của nhóm. Giải nén trực tiếp vào `backend/` để có `backend/application-sepay-local.properties`. Gói chỉ chứa Merchant ID, Secret Key và URL của SePay Sandbox.
3. Nếu chạy trên máy khác, đặt `locker.sepay.public-url` trong `backend/application-local.properties` trùng địa chỉ backend mà Android truy cập. Ví dụ máy ảo dùng `http://10.0.2.2:7816`, điện thoại thật dùng IP LAN của máy chạy backend. Máy dùng cấu hình cũ cần bỏ hai dòng `locker.sepay.merchant-id` và `locker.sepay.secret-key` trong file local nếu muốn lấy hai giá trị từ gói chung. File local luôn ưu tiên, kể cả giá trị trống.
4. Khởi động lại backend từ thư mục gốc hoặc `backend/`. Tạo đơn thử trên chính máy này. Mỗi máy lưu đơn và số dư đồng bộ trong DB riêng dù nhóm cùng dùng một tài khoản Sandbox.

Không đưa mật khẩu ZIP, file đã giải nén hay ảnh chụp khóa lên Git. Nếu khóa bị lộ, thay khóa tại cổng rồi phát hành gói mới với mật khẩu mới. Nhóm chỉ dùng gói này để thử nghiệm.

## Cấu hình bằng tài khoản Sandbox riêng

Đăng ký tại https://my.sepay.vn/register. Mở Cổng thanh toán → Đăng ký → Bắt đầu ngay → Sandbox → Bắt đầu hướng dẫn tích hợp. Sao chép Merchant ID và Secret Key vào cấu hình local. Secret Key chỉ hiện một lần, không gửi vào chat hoặc commit.

Thêm vào backend/application-local.properties

```properties
locker.sepay.merchant-id=MERCHANT_ID_SANDBOX
locker.sepay.secret-key=SECRET_KEY_SANDBOX
locker.sepay.public-url=http://IP_MAY_TINH:7816
```

Dùng địa chỉ máy tính mà điện thoại truy cập được, cùng địa chỉ server đã cấu hình trên Android. Nếu chạy hoàn toàn trên máy tính có thể dùng http://localhost:7816. Không dùng localhost cho điện thoại thật.

## Kiểm tra thanh toán

Khởi động lại backend, cài APK mới. Đăng nhập, chọn thẻ đã kích hoạt, nhập 1.000đ và tạo đơn SePay. Bấm Mở trang thanh toán, tiếp tục đến SePay để xem QR và thực hiện mô phỏng trên Sandbox. Trở về app, bấm Kiểm tra đơn. Khi đã thanh toán, đến kiosk, kết nối đúng thẻ và nhập PIN để nhận tiền.

Backend dùng API Basic Auth của SePay để kiểm tra trạng thái CAPTURED, giao dịch PAYMENT/APPROVED, tiền tệ VND và số tiền khớp. Trang quay về chỉ hướng dẫn kiểm tra đơn. Chưa triển khai IPN, server kiểm tra định kỳ hoặc khi bấm Kiểm tra đơn. Không cần tunnel cho cơ chế truy vấn này.

Lịch sử thanh toán cũ được giữ dưới provider LEGACY. Không truy vấn nhà cung cấp đã dừng; khoản đã PAID vẫn nhận/đối soát theo quy tắc hiện hành. Nhật ký dùng tham chiếu TOPUP:<mã đơn>.

Trang checkout của Smart Locker dùng token ngẫu nhiên, hết hạn sau 15 phút. Đây là liên kết mở form, không phải mã VietQR để quét bằng ngân hàng thật. QR thanh toán do trang SePay cung cấp.

Ngày 29/12/2026 đã dùng cấu hình Sandbox của người dùng để tạo một đơn thử độc lập 1.000 VND từ SePayGateway.form, mở trang SePay qua trình duyệt và bấm Giả lập thanh toán. API xác thực trả kết quả thành công; SePayGateway.query xác nhận status=PAID và amount=1000. Đơn thử không gắn vào hồ sơ hay thẻ nên không cộng số dư chip. Backend JAR đã khởi động với cấu hình local và trang quay về trả HTTP 200. Chưa kiểm thử toàn bộ Android tạo đơn → nhận tiền trên thẻ trong lượt này. Không dùng khóa API biến động số dư thay cho Secret Key Cổng thanh toán.

Tài liệu chính thức
- https://developer.sepay.vn/vi/cong-thanh-toan/bat-dau
- https://developer.sepay.vn/vi/cong-thanh-toan/sandbox
- https://developer.sepay.vn/vi/cong-thanh-toan/API/don-hang/chi-tiet-don-hang

## Mở thanh toán trên Android khi backend dùng HTTP local

APK dùng cửa sổ WebView riêng cho bước checkout để giữ đúng giao thức HTTP trong phòng lab. Form chuyển sang SePay qua HTTPS, kiểm tra chứng chỉ TLS mặc định. Bản release chỉ cho checkout server HTTPS. Cửa sổ có nút Quay lại Smart Locker. Không bật chế độ bỏ qua lỗi chứng chỉ. Log Tomcat có byte đầu 0x16 0x03 khi có máy khách gửi TLS vào cổng HTTP thường.
