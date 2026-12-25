# Chạy applet bằng JCIDE

Project: `jcide-applet.jcproj`. Java Card SDK **2.2.2**, UTF-8.

| Cấu hình | Giá trị |
| --- | --- |
| Package | `locker` |
| Package AID | `11223344556677` |
| Applet | `locker.LockerCardApplet` |
| Applet/instance AID | `1122334455667788` |

Đây là AID dùng cho mô phỏng của đề tài. Project có một applet và sáu lớp hỗ trợ, cùng dùng mã nguồn trong `src/main/java/locker`.

1. Khi mới clone hoặc chuyển thư mục project, đóng project trong JCIDE rồi chạy `./jcide-applet/prepare-jcide.ps1` từ thư mục gốc repository.
2. Mở `jcide-applet/jcide-applet.jcproj` trong JCIDE, không chỉ mở riêng file `.java`.
3. Nhấn **F7** (Build All Packages), sau đó **Ctrl+F8** (Run). Giữ simulator đang chạy khi dùng web/app.
4. Backend dùng `locker.pcsc.aid=1122334455667788`; chọn đầu đọc **JAVACOS Virtual Contact Reader 0**. PC/SC cần được bật trong cấu hình JCIDE.

`prepare-jcide.ps1` tạo Windows junction `src/locker` trỏ đến `src/main/java/locker`, vì JCIDE yêu cầu cấu trúc `src/<package>`. Hai đường dẫn là cùng một bộ file, không phải hai bản sao. Không xóa hay di chuyển file qua junction nếu muốn giữ mã nguồn. Khi chuyển repository, chạy lại script để tạo liên kết đúng vị trí.

CAP do JCIDE tạo: `bin/locker/javacard/locker.cap`. CAP do `./jcide-applet/build.ps1` tạo: `build/locker/javacard/locker.cap`. Cả hai dùng cùng source và AID. Build CAP không tự cập nhật applet đang chạy; cần Run lại. Việc cài lại simulator có thể tạo thẻ trắng, cần cấp thẻ lại trên admin trước khi dùng nghiệp vụ.

Kiểm tra APDU qua PC/SC (hoặc Debug Shell khi nó đang kết nối):

```text
00 A4 04 00 08 11 22 33 44 55 66 77 88  -> 90 00
80 0D 00 00 02                       -> 05 00 90 00
80 04 00 00 05                       -> 03 00 00 00 00 90 00 (thẻ trắng mới)
```

AID cũ `F001020304050600` chỉ thuộc bản cài trước. Đổi AID không chuyển dữ liệu hay danh tính RSA của thẻ cũ sang instance mới.
