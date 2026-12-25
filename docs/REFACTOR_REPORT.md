# Kết quả refactor toàn dự án

Ngày kiểm tra: 24/12/2026. Cấu trúc và cách phát triển hiện hành ở [ARCHITECTURE.md](ARCHITECTURE.md).

## Thay đổi

- Backend chuyển từ các package theo loại lớp sang feature `card`, `kiosk`, `payment`, `user`, `admin`; trong mỗi feature tách API, nghiệp vụ, domain, lưu trữ và tích hợp khi cần.
- Tách service PC/SC thành facade, session và các nhóm lệnh PIN, hồ sơ/ảnh, ví, quản trị, danh tính. Vẫn giữ một khóa đồng bộ cho toàn phiên đầu đọc.
- Đổi tên các lớp/component `VirtualCard` sang trách nhiệm thẻ thực; giữ alias HTTP cũ để tương thích.
- Gom lỗi API qua `ApiExceptionHandler`; JSON sai trả 400, thiếu phiên 401, sai chủ thẻ 403, lỗi PIN giữ SW/số lần thử. Chi tiết lỗi nội bộ nằm trong log server.
- Tách khóa ký sổ đăng ký host vào `CardRegistrySigner`; cấu hình riêng dev/sandbox/prod và guard từ chối prod thiếu bí mật hoặc dùng cấu hình demo. Không đổi khóa, AID, thuật toán hay giao thức chip trong đợt refactor này.
- Web chuyển sang `app/core/features`, đổi hook kiosk cho đúng tên chức năng, dùng chung xử lý phản hồi HTTP và tải trang admin riêng. Sửa nội dung chẩn đoán cũ chưa phản ánh AES/RSA v5.
- Android chia màn hình Compose, state/actions, ViewModel, repository, API adapter, transport, session storage và design system. Domain/core không kéo phụ thuộc ngược lên UI/app.
- Applet chuyển về `src/main/java`, test về `src/test/java`. Root Maven reactor dùng module applet làm dependency kiểm thử backend, loại bỏ cách kéo thư mục source applet vào compiler backend.
- Web build nằm ở `frontend/dist`; Maven dọn riêng thư mục static đã sinh rồi đóng gói bundle hiện tại. Không giữ bundle sinh ra trong `backend/src/main/resources`.
- Thêm kiểm tra cấu trúc và `scripts/verify.ps1`, định dạng source Java/Kotlin/web và cập nhật hướng dẫn. `BTTHLMS`/`tmp` được bỏ khỏi phạm vi Git/build; không di chuyển hoặc xóa dữ liệu của hai thư mục.

Axios được cập nhật riêng lên 1.22.0 để xử lý cảnh báo dependency đã phát hiện; bản vá được xác nhận trong [GitHub Advisory](https://github.com/advisories/GHSA-26pv-57r2-4g6r). `npm install` sau cập nhật báo 0 lỗ hổng trong cây dependency web tại thời điểm kiểm tra. Không suy ra kết quả tương tự cho dependency Java/Android.

## Kết quả xác minh

Đã chạy tại root:

```powershell
./scripts/verify.ps1 -Database -Android -Package -CardKit C:/JavaCardKit
```

| Phần | Kết quả |
| --- | --- |
| Cấu trúc source | 152 file, package/import và ranh giới core/domain hợp lệ |
| Format web | Prettier đạt |
| Frontend | 32/32 bài đạt, Vite production build thành công |
| Applet simulator | 13/13 bài đạt |
| Backend | 78 bài đạt, 0 lỗi; 1 bài gọi ZaloPay thật không bật |
| PostgreSQL integration | Bao gồm trong backend; chạy schema riêng và migration tới V12 |
| Android unit | 14/14 bài đạt |
| Android lint | 0 lỗi, 35 cảnh báo; không tắt detector để vượt qua gate |
| Android instrumentation | Biên dịch thành công; không chạy trên thiết bị trong đợt này |
| CAP converter | 0 lỗi, 0 cảnh báo |
| Proxy sandbox | 1/1 bài đạt |

Sau khi thêm bước dọn bundle cũ, chạy lại Maven package để kiểm tra đóng gói. So sánh nội dung JAR với `frontend/dist`: khớp toàn bộ file, không còn bundle cũ; không chứa module applet, JCardSim, cấu hình local hay package service cũ.

Đã khởi động lại backend sandbox từ JAR và kiểm tra HTTP: kiosk/admin/status trả 200, API user/admin chưa đăng nhập trả 401, JSON sai trả 400 đúng envelope, callback sai trả `return_code=2`, trang return công khai trả 200 và `/admin` qua tunnel bị chặn 404. Không tạo đơn thanh toán mới hoặc ghi dữ liệu xuống chip trong smoke check này.

Log local tại `.sandbox/refactor/verify-all.log`, `package-final.log`, `runtime-http-checks.log`. Đây là file sinh trên máy phát triển, không phải dependency của project.

## Artifact

| Artifact | Đường dẫn | Byte |
| --- | --- | ---: |
| Android debug | `app/app/build/outputs/apk/debug/app-debug.apk` | 12.963.266 |
| Backend + web | `backend/target/smart-locker-pcsc-1.0.jar` | 48.359.447 |
| CAP | `jcide-applet/build/locker/javacard/locker.cap` | 14.223 |

SHA-256 của bản vừa build:

```text
APK 896167dcd10a57b0ab5368dd1b2dcea9cb3a6c8464f7e426c4cabf562f6b398c
JAR 3374cb4a8468d356690723877fda0a37f59b4097fd966544e5f25a4c56b54093
CAP a0736ce9394741d06591f2dacca657ebd432cdbe4ddccd1cfb10150daa37c599
```

Chưa cài CAP lên instance/thẻ đang có dữ liệu, chưa thực hiện thanh toán ví sandbox hoàn chỉnh, kiểm thử cắt nguồn vật lý hoặc nghiệm thu production. Các giới hạn bảo mật/phần cứng của bản mô phỏng v5 vẫn được ghi trong tài liệu applet. Không cam kết mức tăng hiệu năng ngoài việc tách tải trang admin và loại bundle thừa; cần đo trên thiết bị triển khai để đánh giá thêm.
