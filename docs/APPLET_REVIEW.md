# Rà soát chức năng applet — 24/12/2026

Đây là báo cáo trước đợt viết lại. Bản v5 đã sửa lỗi phiên PIN/xóa bộ nhớ lặp và tách lớp; xem [thiết kế và triển khai hiện tại](APPLET_V5.md). Phần đánh giá bên dưới giữ làm bằng chứng phát hiện ban đầu.

Phạm vi: `jcide-applet/LockerCardApplet.java`, các lớp hỗ trợ và tương thích với `SmartCardService`. Bản source hiện tại công bố giao thức 4. Đây là đánh giá chức năng, trạng thái phiên, tài nguyên và kiểm thử; không phải chứng nhận an toàn mật mã hoặc nghiệm thu thẻ vật lý.

## Phát hiện

### 1. Trung bình — trạng thái phiên không nhất quán sau yêu cầu đổi sang cùng PIN

Vị trí: `LockerCardApplet.java:250`, `:282–285`.

`changePin()` gọi `checkOrFail()` trước khi kiểm tra PIN mới trùng PIN cũ. `checkOrFail()` xóa dữ liệu phiên rồi xác thực PIN; nhánh từ chối sau đó không khôi phục trạng thái phiên nhất quán.

Đã tái hiện trên applet simulator với fixture thử nghiệm riêng:

```text
samePin=6A80 validated=1 profile=6982 balance=9000 profileAfterVerify=9000
```

Lệnh đổi PIN bị từ chối nhưng INS 04 vẫn báo đã xác thực. Đọc hồ sơ không thành công; xác thực PIN lại thì đọc được. Backend hiện kiểm tra hai PIN bằng nhau trước khi gửi APDU (`SmartCardService.changePin()`), nên đường app/backend hiện tại tránh được trường hợp này. Client APDU khác vẫn gặp.

Đề xuất: quy định rõ sau lỗi đổi PIN thì giữ phiên hợp lệ hoặc đóng phiên hoàn toàn; bổ sung regression test cho trạng thái PIN và khả năng đọc hồ sơ sau lỗi. Chưa sửa source trong lượt đánh giá.

### 2. Thấp — xóa lặp cùng vùng nhớ khi kết thúc phiên

Vị trí: `LockerCardApplet.java:102–104`, `:512–517`.

`info`, `extInfo` và `profilePlain` trỏ cùng một mảng 250 byte. `clearSession()` xóa lần lượt 154 byte, 96 byte rồi lại toàn bộ 250 byte. Có thể giữ một lần xóa toàn bộ mảng, vẫn giữ các bước dọn vùng nhớ khác. Chưa benchmark nên không gán tỷ lệ tăng tốc.

### 3. Cần đo trên thẻ đích — bộ đệm làm việc nằm trong bộ nhớ persistent

Vị trí: `CardIdentity.java:25–26`.

Hai mảng làm việc `new byte[544]` và `new byte[256]` được ghi trong quá trình tạo phản hồi. Cần đo độ trễ và đặc tính bộ nhớ trên thẻ đích trước khi quyết định chuyển chúng sang RAM transient; không chuyển máy móc vì RAM trên thẻ bị giới hạn. Đây là điểm cần tối ưu theo phần cứng, chưa phải lỗi đã đo được trên thiết bị thật.

## Tài nguyên và cấu trúc

- Ảnh tối đa 4.096 byte, mỗi chunk 128 byte. Hai bank ảnh chiếm 12.288 byte.
- Hai bank hồ sơ chiếm 640 byte. Cộng hai mảng làm việc nêu trên, riêng các mảng này đã là 13.728 byte; chưa tính khóa, đối tượng và overhead runtime. Không dùng kích thước CAP để suy ra tổng bộ nhớ cài đặt.
- Cập nhật số dư và revision đặt trong cùng transaction. Ảnh đang ghi được tách khỏi bank ảnh đang sử dụng, chỉ chuyển bank sau khi hoàn tất kiểm tra nội dung.
- Cập nhật quê quán/điện thoại/email có lệnh gộp. Luồng nhận tiền ZaloPay tái sử dụng thao tác nạp thẻ và tham chiếu nhật ký của backend, chưa cần mở rộng giao thức applet.
- Source còn nhiều dòng gộp, hằng trạng thái dạng số và một số comment tiếng Anh. Có thể chuẩn hóa sau khi bổ sung kiểm thử trạng thái; giữ tương thích cú pháp Java cũ của bộ build Java Card 2.2.2.

## Kiểm chứng đã thực hiện

| Kiểm tra | Kết quả |
| --- | --- |
| `mvn -f jcide-applet/tests/pom.xml test` | 7/7 đạt |
| `mvn -f backend/pom.xml -Dtest=CardAppletIntegrationTest test` | 4/4 đạt |
| `jcide-applet/build.ps1` | Compile/convert CAP thành công, 0 lỗi/0 cảnh báo từ converter |
| Probe trạng thái đổi cùng PIN | Tái hiện sự không nhất quán như trên |

CAP đã được sinh lại tại `jcide-applet/build/locker/javacard/locker.cap`. Không sửa source applet, không cài lại lên JCVM/thẻ và chưa xác nhận firmware nào đang được nạp trên thiết bị.

## Khoảng trống trước nghiệm thu

- Bộ kiểm thử hiện tại chưa ngắt nguồn giữa thao tác ghi persistent hoặc commit transaction; reset sau khi hoàn thành thao tác không thay thế kiểm thử này.
- Chưa đo độ trễ xác thực, cập nhật hồ sơ và ghi/đọc ảnh trên đầu đọc/thẻ đích.
- Cần bổ sung ca biên số dư (0, tối đa, tràn, thiếu tiền), các chuyển trạng thái quản trị và tính nhất quán phiên sau lỗi.

Ưu tiên tiếp theo: xử lý phát hiện 1 và regression test, bỏ thao tác xóa trùng, sau đó đo tài nguyên/độ trễ và kiểm tra gián đoạn nguồn trên môi trường kiểm thử phù hợp.
