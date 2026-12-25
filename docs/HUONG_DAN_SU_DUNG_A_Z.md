# Hướng dẫn sử dụng Smart Locker PC/SC từ A–Z

Cập nhật theo mã nguồn ngày **26/12/2026**, applet **v5**. Dành cho người cài đặt, quản trị viên, người dùng và nhóm trình diễn dự án trên Windows. Các lệnh PowerShell chạy từ thư mục gốc `smart-locker-pcsc`, trừ nơi có ghi khác.

## Mục lục

1. [Hiểu hệ thống và chọn cách chạy](#1-hiểu-hệ-thống-và-chọn-cách-chạy)
2. [Chuẩn bị công cụ](#2-chuẩn-bị-công-cụ)
3. [Thiết lập database và cấu hình](#3-thiết-lập-database-và-cấu-hình)
4. [Đặt mật khẩu quản trị](#4-đặt-mật-khẩu-quản-trị)
5. [Build và khởi động lần đầu](#5-build-và-khởi-động-lần-đầu)
6. [Chuẩn bị Java Card, JCIDE và đầu đọc](#6-chuẩn-bị-java-card-jcide-và-đầu-đọc)
7. [Tạo hồ sơ, tài khoản và cấp thẻ](#7-tạo-hồ-sơ-tài-khoản-và-cấp-thẻ)
8. [Đổi PIN và sử dụng kiosk](#8-đổi-pin-và-sử-dụng-kiosk)
9. [Thuê và trả tủ](#9-thuê-và-trả-tủ)
10. [Cài và sử dụng Android](#10-cài-và-sử-dụng-android)
11. [Nạp ZaloPay demo khi chưa có merchant](#11-nạp-zalopay-demo-khi-chưa-có-merchant)
12. [Các chức năng quản trị](#12-các-chức-năng-quản-trị)
13. [Khởi động và kết thúc mỗi ngày](#13-khởi-động-và-kết-thúc-mỗi-ngày)
14. [Kiểm thử, cập nhật và build lại](#14-kiểm-thử-cập-nhật-và-build-lại)
15. [Sao lưu và chuyển máy](#15-sao-lưu-và-chuyển-máy)
16. [Xử lý lỗi thường gặp](#16-xử-lý-lỗi-thường-gặp)
17. [Kịch bản thực hành hoàn chỉnh](#17-kịch-bản-thực-hành-hoàn-chỉnh)
18. [Tra cứu nhanh](#18-tra-cứu-nhanh)

## 1. Hiểu hệ thống và chọn cách chạy

### 1.1. Thành phần nào làm gì?

| Thành phần | Vai trò | Cần mở khi nào? |
|---|---|---|
| Java Card/applet | Giữ dữ liệu thẻ, kiểm tra PIN, quyết định số dư | Khi cấp thẻ hoặc thực hiện nghiệp vụ trên chip |
| JCIDE/JCVM | Chạy thẻ mô phỏng có giao diện PC/SC | Khi dùng mô phỏng thay thẻ vật lý |
| Đầu đọc PC/SC | Kết nối máy tính với thẻ | Khi kiosk cần đọc/ghi thẻ |
| Backend Spring Boot | Điều phối đầu đọc, tài khoản, tủ và thanh toán | Luôn cần khi dùng web hoặc Android |
| PostgreSQL | Lưu hồ sơ, tài khoản, registry thẻ, lịch sử và đơn thanh toán | Luôn cần cho backend |
| Web kiosk | Kết nối thẻ, PIN, hồ sơ thẻ, ví và thuê/trả tủ | Mở trên máy trạm |
| Web quản trị | Cấp thẻ, quản lý hồ sơ, tủ, lịch sử và đối soát | Khi làm nghiệp vụ quản trị |
| Android | Xem thẻ/số dư đồng bộ, lịch sử, tạo đơn nạp ZaloPay | Khi người dùng sử dụng điện thoại |
| Proxy và tunnel HTTPS | Nhận callback ZaloPay từ Internet | Khi chạy demo ZaloPay bằng script |

**Chạy backend không tự khởi động Android hay thẻ mô phỏng.** Web đã build được đóng gói trong JAR nên không cần mở thêm Vite khi sử dụng bình thường.

Chip là nơi quyết định số dư. Số dư trên Android là bản đã đồng bộ qua backend; làm mới app không đọc chip từ xa. Hình mở/đóng cửa tủ trên web là minh họa giao diện, không phải bằng chứng có chốt khóa hoặc cảm biến vật lý.

### 1.2. Chọn nhu cầu

| Nhu cầu | Phần cần chuẩn bị |
|---|---|
| Xem web và đăng nhập tài khoản | PostgreSQL + backend/web đã build |
| Cấp thẻ, đổi PIN, nạp ví chip, thuê/trả tủ | Thêm JCVM/Java Card và PC/SC |
| Dùng Android | Thêm APK và kết nối từ điện thoại đến backend |
| Thanh toán ZaloPay demo trọn luồng | Thêm Internet, cloudflared, ví ZaloPay Sandbox trên điện thoại và đúng thẻ để nhận tiền |

### 1.3. Phân biệt các loại mật khẩu

| Loại | Dùng ở đâu? | Cách tạo/đổi |
|---|---|---|
| Mật khẩu PostgreSQL | Cấu hình kết nối database | Do người cài PostgreSQL quản lý |
| Mật khẩu quản trị | Trang `/admin` | Script `set-admin-password.ps1` |
| Tài khoản/mật khẩu người dùng | Android và tab Tài khoản trên web | Tự sinh cùng hồ sơ; chủ tài khoản bắt buộc đổi mật khẩu tạm khi đăng nhập lần đầu |
| PIN thẻ | Các hộp thoại thao tác chip tại kiosk | Cấp PIN mặc định rồi chủ thẻ đổi PIN |

Mật khẩu admin và mật khẩu tài khoản người dùng dài **10–128 ký tự**. PIN cá nhân là **4–8 chữ số**; PIN mặc định được cấp ngẫu nhiên **6 chữ số**. Android không yêu cầu nhập PIN thẻ.

## 2. Chuẩn bị công cụ

| Công cụ | Yêu cầu trong dự án |
|---|---|
| JDK | Java 17 trở lên cho backend; Gradle Android dùng JDK tương thích của Android Studio |
| Maven | Có `mvn.cmd` trong PATH |
| Node.js và npm | Phiên bản đáp ứng `engines` của Vite trong dependency đã khóa; dùng `npm ci` theo lockfile |
| PostgreSQL | Có dịch vụ đang chạy và tài khoản tạo database |
| Trình duyệt | Dùng để mở kiosk và admin |
| JavaCardKit/JCIDE | Khi chạy mô phỏng hoặc build CAP; script mặc định dùng `C:/JavaCardKit` |
| Android Studio/SDK | Khi build/chạy Android; project khai báo compileSdk 37, targetSdk 36, minSdk 24 |
| ADB | Khi cài APK/kết nối điện thoại qua USB |
| cloudflared | Có `cloudflared.exe` trong PATH khi dùng script ZaloPay sandbox |

Mở PowerShell và vào thư mục dự án. Thay đường dẫn nếu máy khác:

```powershell
Set-Location 'C:\Users\Admin\Desktop\SmartCard\Project\smart-locker-pcsc'
java -version
mvn.cmd -version
node --version
npm.cmd --version
```

Nếu dùng các phần tùy chọn:

```powershell
adb version
cloudflared --version
```

Không nhận diện được lệnh thì kiểm tra cài đặt/PATH và mở PowerShell mới. Cấu hình Java Card SDK và Android SDK theo phần riêng bên dưới; chỉ có JDK cho backend chưa đủ để build CAP hoặc Android.

## 3. Thiết lập database và cấu hình

### 3.1. Chuẩn bị PostgreSQL; backend tự tạo database lần đầu

Cài và khởi động dịch vụ PostgreSQL trên máy mới. Bạn chỉ cần cấu hình host/cổng, tên database, username và password ở mục 3.2; với profile mặc định `dev` hoặc `zalopay-sandbox`, backend tự tạo database đích nếu chưa tồn tại, sau đó Flyway tự tạo schema/bảng và 12 ngăn tủ mặc định. Không cần chạy SQL tạo database trước nếu tài khoản PostgreSQL có quyền `CREATEDB`.

Tài khoản `postgres` thường dùng khi cài máy lab có đủ quyền; với tài khoản riêng, người quản trị PostgreSQL cần cấp quyền tạo database hoặc tự tạo database một lần. Backend không tự cài PostgreSQL, không khởi động dịch vụ PostgreSQL và không tự đoán mật khẩu kết nối.

Nếu không muốn backend tự tạo database, đặt `locker.database.auto-create=false` trong file local (hoặc `DB_AUTO_CREATE=false`), rồi tạo thủ công bằng pgAdmin/psql:

```sql
CREATE DATABASE smart_locker;
```

Database đã có được dùng lại, không bị xóa, tạo lại hoặc reset dữ liệu. Profile `prod` mặc định tắt tự tạo; khi triển khai thật nên chuẩn bị database/quyền riêng theo quy trình vận hành.

### 3.2. Tạo file cấu hình local

Chỉ sao chép mẫu khi chưa có file thật:

```powershell
if (!(Test-Path -LiteralPath 'backend/application-local.properties')) {
    Copy-Item -LiteralPath 'backend/application-local.properties.example' -Destination 'backend/application-local.properties'
}
notepad backend/application-local.properties
```

Điền tài khoản và mật khẩu PostgreSQL của máy:

```properties
spring.datasource.url=jdbc:postgresql://localhost:5432/smart_locker
spring.datasource.username=postgres
spring.datasource.password=MAT_KHAU_POSTGRES_CUA_BAN
locker.admin.password-hash=
```

`MAT_KHAU_POSTGRES_CUA_BAN` là chỗ thay thế, không phải mật khẩu mặc định. Nếu PostgreSQL chạy ở host/cổng khác, sửa URL tương ứng. File local đã được Git bỏ qua; không đưa mật khẩu thật vào README hoặc mã nguồn.

Để chạy local chưa có ZaloPay, có thể để trống AppID/keys. Khi demo chưa có merchant riêng, dùng script ở mục 11; không cần tự điền khóa vào frontend hay Android.

### 3.3. Schema được tạo thế nào?

Khi backend khởi động, bước bootstrap chạy trước DataSource/Flyway: kết nối database có sẵn hoặc tạo database còn thiếu qua database quản trị `postgres`. Sau đó Flyway áp dụng các migration trong `backend/src/main/resources/db/migration`, sau đó Hibernate kiểm tra schema. Không cần tự tạo từng bảng. Migration hiện tại đến V13; V13 thêm cờ bắt buộc đổi mật khẩu tài khoản mới và giữ mật khẩu tài khoản cũ. Migration ban đầu tạo 12 ngăn tủ mặc định. Nếu tài khoản không có CREATEDB và database đích chưa tồn tại, backend báo rõ để bạn cấp quyền hoặc tạo thủ công, không tự nâng quyền.

Không sửa nội dung migration đã áp dụng để cập nhật database đang dùng. Khi phát triển schema, thêm migration mới. Bản sao database không thay thế dữ liệu đang nằm trên chip.

## 4. Đặt mật khẩu quản trị

### 4.1. Đặt lần đầu hoặc reset khi quên mật khẩu

Không cần biết mật khẩu admin cũ. Bạn cần quyền truy cập máy backend và file cấu hình đang được backend sử dụng. Thao tác này chỉ đặt lại mật khẩu đăng nhập trang quản trị, không đặt lại mật khẩu PostgreSQL, tài khoản người dùng hoặc PIN thẻ.

**Bước 1 - Dừng backend.** Tại terminal chạy JAR hoặc script ZaloPay, nhấn Ctrl+C và chờ backend dừng. Nếu backend do IDE hoặc service khởi động, dừng đúng tiến trình qua IDE/service đó. Không chạy thêm một backend song song.

**Bước 2 - Mở PowerShell tại root dự án:**

```powershell
Set-Location 'C:\Users\Admin\Desktop\SmartCard\Project\smart-locker-pcsc'
Test-Path -LiteralPath 'backend/application-local.properties'
```

Đổi đường dẫn theo máy của bạn. Lệnh kiểm tra cần trả True. Nếu cài lần đầu chưa có file, làm mục 3.2 và điền cấu hình DB trước; khi reset, giữ nguyên file thật hiện có, không sao chép mẫu đè lên.

**Bước 3 - Chạy script reset:**

```powershell
./scripts/set-admin-password.ps1
```

Nếu PowerShell chặn thực thi script trên máy lab cá nhân, có thể chạy trong tiến trình riêng:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\set-admin-password.ps1
```

Nhập mật khẩu mới tại lời nhắc `Mật khẩu admin mới (10-128 ký tự)`, rồi nhập lại. Ký tự không hiện khi gõ là bình thường. Hai lần phải giống nhau. Chờ thông báo đã lưu bản băm. Không truyền mật khẩu rõ qua tham số dòng lệnh hoặc gõ mật khẩu thay cho hash trong file.

**Bước 4 - Khởi động lại theo đúng chế độ cần sử dụng:**

```powershell
# Chọn một trong hai cách, không chạy đồng thời.
java -jar backend/target/smart-locker-pcsc-1.0.jar
# Hoặc: ./scripts/start-zalopay-sandbox.ps1 -SkipBuild
```

**Bước 5 - Kiểm tra đăng nhập.** Mở `http://localhost:7816/admin`, đăng xuất phiên cũ nếu trình duyệt còn giữ phiên, rồi đăng nhập bằng mật khẩu vừa đặt. Không dùng PIN thẻ hoặc mật khẩu PostgreSQL ở trang này.

### 4.2. Script thực sự sửa file nào?

Mặc định script ghi `locker.admin.password-hash` trong `backend/application-local.properties`, giữ nguyên cấu hình DB và các trường khác. Mật khẩu được băm; không có chức năng đọc lại mật khẩu cũ từ hash.

Nếu backend đang dùng một file local khác, truyền đúng file đó:

```powershell
./scripts/set-admin-password.ps1 -ConfigPath 'C:\duong-dan-thuc-te\application-local.properties'
```

Đường dẫn trên là minh họa, phải thay trước khi chạy. Backend import cả file `backend/application-local.properties` và `application-local.properties` tại thư mục làm việc nếu chúng tồn tại; cấu hình trùng ở file được nạp sau hoặc tham số `--locker.admin.password-hash=...` có thể ghi đè hash bạn vừa đổi. Giữ một nguồn cấu hình rõ ràng, chạy backend từ root như hướng dẫn và kiểm tra cấu hình khởi chạy nếu reset xong vẫn không đăng nhập được. Nếu cấu hình triển khai lấy hash từ biến môi trường, phải cập nhật đúng nguồn cấu hình có hiệu lực thay vì chỉ sửa file khác.

### 4.3. Nếu reset không thành công

| Hiện tượng | Cách xử lý |
|---|---|
| Báo chưa có file cấu hình | Tạo file từ example theo mục 3.2 hoặc dùng đúng `-ConfigPath` |
| Hai mật khẩu không khớp | Chạy lại script, nhập lại đúng hai lần |
| Mật khẩu ngoài giới hạn | Dùng 10-128 ký tự |
| Access denied/không ghi được | Kiểm tra quyền ghi vào file cấu hình và thư mục; không sửa vào JAR |
| Đổi xong vẫn dùng mật khẩu cũ | Dừng đúng backend, kiểm tra file/hash bị nguồn cấu hình khác ghi đè, khởi động lại |
| Admin tạm khóa | Sai 5 lần bị khóa 5 phút; đọc thời gian chờ, phân biệt với khóa PIN trên chip |

Đặt lại mật khẩu admin không tự reset dữ liệu, số dư hay trạng thái tủ. Nếu không biết mật khẩu người dùng hoặc quên PIN, đây là các nghiệp vụ khác, không dùng script admin để thay thế.

## 5. Build và khởi động lần đầu

### 5.1. Cài dependency và build web/backend

Tại root:

```powershell
npm.cmd --prefix frontend ci
npm.cmd --prefix frontend run build
mvn.cmd -B package
```

Chờ từng lệnh kết thúc thành công. Maven root build cả module applet phục vụ kiểm thử và backend, tránh lỗi thiếu dependency `locker-applet` chưa được phát hành lên Maven Central.

Kết quả chính:

| Artifact | Đường dẫn từ root |
|---|---|
| Web build | `frontend/dist/` |
| Backend kèm web | `backend/target/smart-locker-pcsc-1.0.jar` |
| APK debug, sau khi build Android | `app/app/build/outputs/apk/debug/app-debug.apk` |
| CAP, sau khi build bằng script | `jcide-applet/build/locker/javacard/locker.cap` |

Maven package không tự build APK hoặc CAP. Các phần đó có lệnh riêng.

### 5.2. Chạy local thông thường

```powershell
java -jar backend/target/smart-locker-pcsc-1.0.jar
```

Giữ cửa sổ này mở. Khi log báo server đã khởi động trên cổng 7816, truy cập:

| Màn hình | Địa chỉ |
|---|---|
| Kiosk | `http://localhost:7816/` |
| Quản trị | `http://localhost:7816/admin` |

Header kiosk đã ẩn link Quản trị, nên nhập trực tiếp `/admin`. Trang quản trị vẫn yêu cầu đăng nhập.

Kiểm tra trạng thái chỉ đọc trong cửa sổ PowerShell khác:

```powershell
Invoke-RestMethod http://localhost:7816/api/status
Invoke-RestMethod http://localhost:7816/api/readers
```

Web mở được chưa có nghĩa đã có thẻ kết nối. Để sử dụng chip, tiếp tục mục 6.

### 5.3. Khi phát triển giao diện

Giữ backend chạy ở 7816, mở terminal khác:

```powershell
npm.cmd --prefix frontend run dev
```

Vite dùng cổng cấu hình 5173 và proxy `/api` đến backend 7816; dùng URL thực tế terminal in ra. Bản JAR vẫn phục vụ web đã đóng gói, không tự cập nhật theo source frontend.

## 6. Chuẩn bị Java Card, JCIDE và đầu đọc

### 6.1. Mô phỏng bằng JCIDE

1. Sau khi clone hoặc chuyển thư mục repo, đóng project JCIDE cũ và chạy `./jcide-applet/prepare-jcide.ps1` từ root.
2. Mở **project** `jcide-applet/jcide-applet.jcproj` trong JCIDE, thay vì chỉ mở một file Java.
3. Kiểm tra cấu hình trong bảng dưới.
4. Bật tùy chọn **Enable PC/SC/PCSC Interface** trong cấu hình JCIDE.
5. Nhấn **F7** để build và **Ctrl+F8** để Run. Cho JCVM tiếp tục nếu đang dừng ở breakpoint.
6. Giữ simulator đang chạy; tại web, làm mới danh sách và chọn reader thực tế. Tên thường gặp là `JAVACOS Virtual Contact Reader 0`.

| Thuộc tính | Giá trị |
|---|---|
| Java Card API | 2.2.2 |
| Package | `locker` |
| Applet class | `locker.LockerCardApplet` |
| Package AID | `11223344556677` |
| Applet/instance AID | `1122334455667788` |
| CLA | `80` |
| Protocol hiện tại | `05 00` |

Đường dẫn JCIDE đã dùng trên máy phát triển: `C:\JavaCardKit\SDK\Tools\JCIDE\JCIDE.exe`; máy khác cần dùng vị trí cài thực tế.

Script chuẩn bị tạo junction `jcide-applet/src/locker` đến source chuẩn `src/main/java/locker`. Đây là hai đường dẫn đến cùng file. Đừng sửa/xóa qua junction với suy nghĩ đó là bản sao.

### 6.2. Build CAP và dùng thẻ vật lý

```powershell
./jcide-applet/build.ps1 -CardKit C:/JavaCardKit
```

CAP của script nằm ở `jcide-applet/build/locker/javacard/locker.cap`; CAP do JCIDE tạo nằm ở `jcide-applet/bin/locker/javacard/locker.cap`. Dùng công cụ quản lý thẻ tương thích để load/install vào thẻ thử nghiệm hỗ trợ applet, đúng instance AID. Quy trình load phụ thuộc thẻ và công cụ; repo không tự cài CAP lên thẻ khi backend chạy.

Build mới không cập nhật instance đang chạy. Cài lại applet hoặc tạo simulator trắng có thể làm mất danh tính, dữ liệu và số dư của thẻ cũ; chỉ thực hiện khi đã chủ động chuẩn bị thẻ thử nghiệm mới.

### 6.3. Kiểm tra kết nối

Với thẻ trắng, vào **Admin → Cấp phát thẻ → Chẩn đoán thẻ trong đầu đọc**. Kiosk có thể từ chối thẻ chưa cấp vì chưa có registry; không dùng lỗi đó để kết luận thẻ trắng bị hỏng.

Nếu biết sử dụng Debug Shell, có thể kiểm tra chỉ đọc trước khi backend giữ reader:

```text
SELECT applet : 00 A4 04 00 08 11 22 33 44 55 66 77 88
Đọc protocol : 80 0D 00 00 02
Kết quả      : 05 00 90 00
```

Đóng kết nối Debug Shell trước khi thao tác trên web để tránh tranh reader. JCardSim dùng trong kiểm thử JVM không tự tạo reader PC/SC cho backend.

## 7. Tạo hồ sơ, tài khoản và cấp thẻ

### 7.1. Tạo hồ sơ người dùng

1. Mở `/admin`, đăng nhập bằng mật khẩu quản trị đã đặt.
2. Chọn **Hồ sơ người dùng**.
3. Nhập họ tên; thêm ngày sinh, quê quán, số điện thoại và email nếu có.
4. Bấm **Tạo hồ sơ**; hệ thống đồng thời tạo tài khoản và mật khẩu tạm.

Quy tắc nhập liệu:

| Trường | Quy tắc |
|---|---|
| Họ tên | Bắt buộc; tối đa 64 byte UTF-8 |
| Quê quán | Tối đa 64 byte UTF-8 |
| Ngày sinh | Ngày hợp lệ, không ở tương lai |
| Điện thoại | Được để trống; nếu nhập phải đúng **10 chữ số**, giữ số 0 đầu, không có `+84`, dấu cách hay chữ |
| Email | Đúng định dạng; dữ liệu dùng trên thẻ tối đa 64 byte UTF-8 |

Ký tự tiếng Việt có thể chiếm nhiều byte; 64 byte không đồng nghĩa 64 ký tự tiếng Việt. Khi thực hành, dùng dữ liệu ngắn, ví dụ `Nguyễn Văn An`, `Hà Nội`, `0912345678`, `demo@example.com`.

### 7.2. Nhận tài khoản tự tạo và bàn giao mật khẩu tạm

Ngay khi bấm **Tạo hồ sơ**, backend tạo cả hồ sơ và tài khoản trong cùng một giao dịch. Admin không nhập lại tên đăng nhập, mật khẩu hoặc xác nhận mật khẩu.

1. Xem khung **Bàn giao tài khoản** xuất hiện sau khi tạo hồ sơ thành công.
2. Tên đăng nhập lấy từ mã hồ sơ chuyển thành chữ thường, ví dụ mã `U...` có tên đăng nhập tương ứng `u...`.
3. Mật khẩu tạm là chuỗi ngẫu nhiên riêng cho tài khoản, không phải mật khẩu mặc định dùng chung.
4. Bàn giao tên đăng nhập và mật khẩu tạm trực tiếp, riêng tư cho chủ tài khoản. Mật khẩu chỉ hiển thị ở kết quả tạo; danh sách hồ sơ không cho xem lại.
5. Bấm **Đã bàn giao - ẩn mật khẩu** để xóa mật khẩu khỏi màn hình. Tránh chuyển trang hoặc tải lại trước khi bàn giao xong.
6. Có thể bấm **Cấp / kiểm tra thẻ** để sang bước cấp chip ngay.

Hồ sơ cũ chưa có tài khoản vẫn có nút **Tạo tài khoản** trong danh sách: bấm một lần để hệ thống tự sinh, không có form nhập tay. Hồ sơ đã có tài khoản sẽ không tạo trùng.

### 7.2.1. Người dùng đổi mật khẩu trong lần đăng nhập đầu

1. Cài APK mới, cấu hình địa chỉ API theo mục 10.
2. Đăng nhập bằng tên đăng nhập và mật khẩu tạm được bàn giao.
3. App chuyển sang **Đổi mật khẩu lần đầu**, chưa mở trang chủ/thẻ/nạp tiền.
4. Nhập mật khẩu tạm, mật khẩu mới dài 10-128 ký tự và xác nhận mật khẩu mới.
5. Mật khẩu mới phải khác mật khẩu tạm. Bấm **Đổi mật khẩu và tiếp tục**.
6. Khi thành công, app vào màn hình sử dụng. Lần đăng nhập sau dùng mật khẩu mới.

Mật khẩu tài khoản khác PIN thẻ. Đổi mật khẩu tài khoản không đổi PIN, số dư hoặc dữ liệu trên chip. Nếu thoát app trước khi đổi thành công, lần mở lại vẫn yêu cầu đổi. Backend chặn API thẻ, lịch sử và thanh toán khi chưa đổi, không chỉ ẩn màn hình. Mọi phiên cũ bị thu hồi khi đổi thành công; app nhận phiên mới.

Tab Tài khoản trên web cũng hỗ trợ màn hình bắt buộc đổi mật khẩu. Tài khoản cũ có trước bản cập nhật vẫn giữ mật khẩu và không bị buộc đổi chỉ vì nâng cấp; quy tắc này áp dụng cho tài khoản mới tự sinh.

### 7.3. Cấp thẻ

1. Đặt thẻ trắng v5 vào reader hoặc chuẩn bị đúng instance mô phỏng trắng.
2. Trong admin, chọn **Cấp phát thẻ** hoặc **Cấp / kiểm tra thẻ** của hồ sơ.
3. Chọn reader và đúng hồ sơ đã có tài khoản.
4. Chẩn đoán thẻ, kiểm tra không nhầm với thẻ đang sử dụng.
5. Bấm cấp và chờ hoàn tất; giữ kết nối trong lúc ghi.
6. Ghi nhận ID và PIN mặc định được bàn giao; chủ thẻ cần đổi PIN ở bước tiếp theo.

ID mới có dạng `KIOSK` + ngày `yyyyMMdd` + 7 chữ số thứ tự. Backend cấp ID; không nhập ID tùy ý hoặc sửa bằng SQL. Hồ sơ đã có thẻ còn hiệu lực sẽ bị giới hạn cấp thêm.

Nếu cấp phát dở ở trạng thái `PERSONALIZING`, giữ đúng thẻ/hồ sơ và sử dụng chức năng tiếp tục cấp. Không đổi chip hoặc xóa reservation để cố hoàn tất cùng phiên.

## 8. Đổi PIN và sử dụng kiosk

### 8.1. Đổi PIN lần đầu

1. Mở kiosk, chọn reader và kết nối đúng thẻ đã cấp.
2. Trong phần PIN, chọn **Đổi PIN lần đầu** khi hệ thống yêu cầu.
3. Nhập PIN mặc định 6 chữ số, PIN cá nhân mới 4–8 chữ số và xác nhận PIN mới.
4. PIN mới phải khác PIN mặc định. Chờ kết quả thành công.
5. Xác minh lại bằng PIN mới khi cần đọc hồ sơ hoặc thực hiện giao dịch.

Thẻ đang chờ đổi PIN chưa được dùng các chức năng bình thường. Sau đổi PIN, phiên cũ đóng; việc phải xác minh lại là hành vi dự kiến.

### 8.2. Đọc và cập nhật thông tin

1. Vào **Thông tin thẻ**, xác minh PIN theo yêu cầu và đọc dữ liệu.
2. Kiểm tra ID, họ tên, ngày sinh, thông tin liên hệ, ảnh và số dư được trả về.
3. Khi cần sửa, chỉ cập nhật các trường được cho phép: quê quán, điện thoại và email.
4. Nhập PIN xác nhận lưu, sau đó đọc lại để đối chiếu.

ID, mã hồ sơ, họ tên và ngày sinh được khóa sau cấp phát. Ảnh có luồng cập nhật riêng; dữ liệu ảnh ghi xuống chip phải là JPEG tối đa 4.096 byte. Giao diện có xử lý ảnh đầu vào, nhưng vẫn phải chờ kết quả lưu và đọc lại để xác nhận.

Khi cập nhật đồng thời các trường liên hệ, dùng dữ liệu ngắn: đường APDU hiện giới hạn 128 byte, bao gồm phần mô tả độ dài; không suy ra rằng có thể dùng tất cả trường cùng lúc ở mức byte tối đa.

### 8.3. Ví trên thẻ

1. Vào **Ví trên thẻ**.
2. Đọc số dư bằng PIN khi được yêu cầu.
3. Để thực hành nạp trực tiếp, nhập số tiền, chọn nạp, nhập PIN và chờ kết quả.
4. Để thanh toán thủ công, nhập số tiền cần trừ, xác nhận bằng PIN và đọc lại số dư.

Nạp trực tiếp là nghiệp vụ demo tại trạm, không chứng minh đã thu tiền qua ZaloPay. Khi giao dịch báo chưa rõ kết quả, kiểm tra lịch sử và trạng thái đối soát trước khi lặp lại.

### 8.4. Sai hoặc quên PIN

Chip có 3 lượt nhập sai PIN. Hết lượt thì bị khóa; tháo/cắm lại không khôi phục lượt. Khi quên PIN hoặc bị khóa, quản trị thực hiện **Đặt lại PIN** trên đúng chip, bàn giao PIN mặc định mới, rồi chủ thẻ đổi PIN lần đầu lại.

Khóa vòng đời quản trị và khóa do sai PIN là hai trạng thái khác nhau. **Mở khóa** vòng đời không thay thế **Đặt lại PIN** khi chip đã hết lượt.

## 9. Thuê và trả tủ

### 9.1. Thuê tủ

1. Kết nối thẻ đã đổi PIN và có đủ số dư.
2. Vào **Thuê & trả tủ**, chọn ngăn còn trống.
3. Xem kích cỡ, đơn giá và phí giờ đầu.
4. Xác nhận bằng PIN. Hệ thống thu trước giờ đầu khi thuê thành công.
5. Theo hướng dẫn minh họa cất đồ/đóng cửa sau khi giao dịch thành công.
6. Kiểm tra ngăn được đánh dấu đang thuê và lịch sử phát sinh.

Mỗi thẻ được có tối đa **2 ngăn đang mở lượt thuê** cùng lúc. Giá thực tế lấy từ cấu hình tủ; không mặc định mọi ngăn cùng một mức.

### 9.2. Trả tủ

1. Dùng đúng thẻ đã thuê, chọn ngăn của mình.
2. Xem thời gian thuê, tổng phí, khoản đã trả và phí thu thêm.
3. Xác nhận bằng PIN theo yêu cầu.
4. Khi giao dịch thành công, thực hiện minh họa lấy đồ/đóng cửa.
5. Kiểm tra ngăn trở lại trống, lượt thuê hoàn tất và số dư sau giao dịch.

Quy tắc tính giờ:

```text
Giờ tính phí = max(1, ceil(số phút / 60))
Tổng phí = giờ tính phí × đơn giá đã chốt của lượt thuê
Thu thêm khi trả = tổng phí − khoản đã trả
```

Ví dụ ngăn giá 5.000đ/giờ: trả trong giờ đầu tổng 5.000đ; nếu thời gian tính phí là 61–120 phút, tổng 10.000đ và thu thêm 5.000đ sau khi đã trả trước 5.000đ. Nếu không phát sinh khoản bổ sung thì không thực hiện thanh toán bằng 0.

### 9.3. Mô phỏng thời gian để demo

Admin → **Mô phỏng hệ thống** có các nút **+1 giờ, +3 giờ, +10 giờ**. Chúng thay đổi đồng hồ mô phỏng dùng tính phí. Muốn minh họa sang giờ thứ hai, chờ ít nhất 65 giây sau khi thuê rồi bấm +1 giờ một lần và trả ngay trong khoảng dự kiến.

**Đặt lại trạng thái tủ** hủy các lượt mở, đặt lại cấu hình/offset và giữ lịch sử; không hoàn tiền và không reset ví chip. Đây không phải cách xử lý giao dịch tiền chưa rõ kết quả.

## 10. Cài và sử dụng Android

### 10.1. Build APK

Trong Android Studio, mở thư mục **`app/`** có `settings.gradle.kts`, đồng bộ Gradle và cài SDK mà project yêu cầu. Có thể build từ root:

```powershell
Push-Location app
try {
    ./gradlew.bat :app:assembleDebug
} finally {
    Pop-Location
}
```

APK: `app/app/build/outputs/apk/debug/app-debug.apk`. Cài qua Android Studio, hoặc với thiết bị đã bật USB debugging và xác nhận quyền ADB:

```powershell
adb devices
adb install -r app/app/build/outputs/apk/debug/app-debug.apk
```

Có nhiều thiết bị thì dùng `adb -s <SERIAL>` với serial thực tế thay cho `adb` trong các lệnh tương ứng.

### 10.2. Đặt địa chỉ máy chủ

Mở app, bấm bánh răng ở màn hình đăng nhập, hoặc **Cá nhân → Kết nối máy chủ**:

| Cách chạy | Địa chỉ API |
|---|---|
| Android Emulator của Android Studio | `http://10.0.2.2:7816/` |
| Điện thoại qua USB/thiết bị có ADB reverse | Chạy lệnh bên dưới, dùng `http://127.0.0.1:7816/` |
| Điện thoại cùng Wi-Fi | `http://<IP_LAN_MAY_BACKEND>:7816/`, thay bằng IP thật |
| Release | HTTPS có chứng chỉ hợp lệ; cấu hình endpoint trước khi đăng nhập |

```powershell
adb reverse tcp:7816 tcp:7816
```

Chạy lại reverse nếu kết nối ADB bị mất. `localhost` trên điện thoại là chính điện thoại; nó không tự trỏ về PC. Với MuMu hoặc emulator khác, ưu tiên ADB reverse trên đúng serial, không mặc định `10.0.2.2` hoạt động giống Android Studio.

Kết nối Wi-Fi cần backend truy cập được qua LAN và firewall cho phép cổng cần dùng. Không tắt toàn bộ firewall để xử lý lỗi. HTTP chỉ được bật cho APK debug; bản release yêu cầu HTTPS.

### 10.3. Sử dụng hằng ngày

Đăng nhập bằng tài khoản tự sinh được admin bàn giao. Với tài khoản mới, hoàn tất màn hình đổi mật khẩu lần đầu ở mục 7.2.1 trước khi dùng các màn hình sau:

| Màn hình | Cách dùng |
|---|---|
| Trang chủ | Chọn thẻ, ẩn/hiện số dư, xem thời điểm đồng bộ và hoạt động gần đây |
| Thẻ | Xem các thẻ sở hữu, chi tiết, trạng thái và sao chép ID |
| Lịch sử | Lọc hoạt động/biến động ví/nạp/thanh toán, tải thêm và xem chi tiết |
| Cá nhân | Xem hồ sơ tài khoản, hướng dẫn, cấu hình máy chủ và đăng xuất |
| Nạp online | Tạo đơn ZaloPay, mở thanh toán và kiểm tra đơn |

Đổi máy chủ làm mất phiên đăng nhập cũ. Khi app báo chưa đồng bộ, đưa thẻ về trạm đọc/đồng bộ trước rồi làm mới app. Số dư chưa đồng bộ không phải số dư 0.

Tab **Tài khoản** trên web cũng cho đăng nhập xem các thẻ và lịch sử của mình; hiện không có màn hình tạo đơn ZaloPay như Android. Các việc ghi chip, đổi PIN, sửa ảnh/hồ sơ thẻ và nhận tiền vào chip thực hiện tại kiosk.

## 11. Nạp ZaloPay demo khi chưa có merchant

### 11.1. Chuẩn bị

Dự án có profile dùng merchant thử nghiệm công khai **AppID 2554**, theo [hướng dẫn ZaloPay, mục merchant dùng thử](https://developer.zalopay.vn/v2/start/). Không cần merchant riêng để bắt đầu demo bằng bộ cấu hình này. Chỉ dùng môi trường sandbox và tiền thử nghiệm.

Cần:

- Node.js, Java, Maven, dependency frontend đã cài, PostgreSQL đã cấu hình.
- `cloudflared.exe` trong PATH và Internet.
- Thẻ ACTIVE đã đổi PIN, gắn đúng tài khoản Android.
- Ví **ZaloPay Sandbox** trên điện thoại thật theo [hướng dẫn ví thử nghiệm chính thức](https://docs.zalopay.vn/docs/developer-tools/test-instructions/test-wallets/).

Đăng ký/đăng nhập ví sandbox, làm bước xác minh nếu ứng dụng yêu cầu và nạp tiền thử theo tài liệu chính thức. Hướng dẫn bắt đầu công bố OTP thử nghiệm `111111`. Tài khoản ví Sandbox, tài khoản Smart Locker và merchant là ba khái niệm riêng.

### 11.2. Chạy backend với tunnel

Dừng phiên backend local cũ bằng Ctrl+C ở đúng cửa sổ, rồi chạy từ root:

```powershell
./scripts/start-zalopay-sandbox.ps1
```

Script tự build web, chạy Maven package, mở proxy 7817, tạo tunnel HTTPS và chạy backend 7816 với cấu hình sandbox/URL mới. Nếu vừa build xong và muốn dùng artifact đó:

```powershell
./scripts/start-zalopay-sandbox.ps1 -SkipBuild
```

Giữ terminal mở. Không chạy thêm một backend khác trên 7816. Script báo lỗi nếu 7816/7817 đã bị chiếm; không tự tắt ứng dụng khác.

Chỉ callback và trang quay về được công khai qua tunnel. Android vẫn dùng địa chỉ local/LAN/USB ở mục 10, **không lấy URL tunnel làm base URL toàn bộ API**. URL phiên được ghi tại `.sandbox/endpoints.json` và thay đổi sau mỗi lần chạy.

Chạy JAR thông thường hoặc chỉ bật profile sandbox chưa tự tạo hai URL HTTPS. Khi thiếu cấu hình, ZaloPay sẽ báo chưa sẵn sàng; dùng script thay vì nhập URL minh họa `YOUR_PUBLIC_BACKEND`.

### 11.3. Thanh toán và nhận tiền vào thẻ

1. Trên Android, đăng nhập tài khoản sở hữu thẻ, chọn đúng thẻ ACTIVE.
2. Tạo đơn thử **1.000đ**, ghi nhận mã đơn.
3. Bấm **Mở thanh toán**, thực hiện thanh toán bằng ví Sandbox.
4. Quay lại Smart Locker và bấm **Kiểm tra đơn**.
5. Khi đơn đã thanh toán, mang **đúng thẻ của đơn** đến kiosk.
6. Vào **Ví trên thẻ → Kiểm tra khoản chờ nạp**, nhập PIN và chọn đơn.
7. Bấm nhận tiền, nhập PIN theo yêu cầu và giữ thẻ kết nối đến khi hoàn tất.
8. Đọc lại số dư chip, làm mới Android và đối chiếu đơn đã nhận.

Thanh toán online thành công **chưa tự cộng vào chip**. Bước nhận tại trạm mới ghi tiền lên chip. Danh sách khoản chờ và bước nhận có thể yêu cầu PIN riêng.

### 11.4. Hiểu trạng thái

| Nhóm | Trạng thái | Ý nghĩa |
|---|---|---|
| Thanh toán | `PENDING` | Đang chờ xác nhận kết quả từ cổng |
| Thanh toán | `PAID` | Backend đã xác nhận thanh toán |
| Thanh toán | `FAILED` | Đơn đã được ghi nhận thất bại |
| Nhận vào chip | `WAITING` | Chưa nhận; chỉ nhận khi thanh toán đã PAID |
| Nhận vào chip | `PROCESSING` | Đang xử lý ghi thẻ |
| Nhận vào chip | `CREDITED` | Đã xác nhận nhận vào chip |
| Nhận vào chip | `REVIEW` | Cần đối soát vì chưa rõ kết quả |

`PAID / WAITING` nghĩa là đã trả online, chưa vào chip. `PAID / CREDITED` nghĩa là đã hoàn tất cả hai bước. Không nhận lại hoặc nạp bù khi đang `PROCESSING/REVIEW` mà chưa xác định chip đã ghi hay chưa. Không sửa SQL hoặc giả callback để biến đơn thử thành đã thanh toán.

### 11.5. Kiểm tra API mà chưa thanh toán

Khi tunnel đang chạy, mở PowerShell khác tại root:

```powershell
$endpoints = Get-Content .sandbox/endpoints.json -Raw | ConvertFrom-Json
$env:ZALOPAY_CALLBACK_URL = $endpoints.callbackUrl
$env:ZALOPAY_RETURN_URL = $endpoints.returnUrl
$env:ZALOPAY_RUN_SANDBOX_TEST = 'true'
try {
    mvn.cmd -B '-Dtest=ZaloPaySandboxSmokeTest' '-Dsurefire.failIfNoSpecifiedTests=false' test
} finally {
    Remove-Item Env:ZALOPAY_RUN_SANDBOX_TEST -ErrorAction SilentlyContinue
    Remove-Item Env:ZALOPAY_CALLBACK_URL -ErrorAction SilentlyContinue
    Remove-Item Env:ZALOPAY_RETURN_URL -ErrorAction SilentlyContinue
}
```

Bài kiểm tra tạo đơn probe 1.000đ và truy vấn trên cổng sandbox thật, không liên kết tài khoản/thẻ của hệ thống. **Không thanh toán đơn probe.** Kết quả ở `backend/target/zalopay-sandbox-probe.json`. Kiểm tra này không thay cho thử thanh toán ví → callback → nhận vào thẻ.

## 12. Các chức năng quản trị

| Mục | Mục đích sử dụng |
|---|---|
| Tổng quan | Theo dõi hoạt động, số liệu hệ thống |
| Cấu hình tủ | Sửa kích cỡ và đơn giá từng ngăn |
| Lịch sử thuê | Tra cứu lượt thuê, phí và trạng thái |
| Hồ sơ người dùng | Tạo hồ sơ kèm tài khoản tự sinh, bàn giao mật khẩu tạm, chuyển sang cấp thẻ |
| Lưu trữ thẻ | Xem thông tin đồng bộ, thao tác, trạng thái và lịch sử thẻ |
| Cấp phát thẻ | Chẩn đoán, cấp/tiếp tục cấp đúng chip |
| Mô phỏng hệ thống | Tăng giờ thử nghiệm và đặt lại trạng thái tủ |
| Nạp ZaloPay | Tra cứu đơn, kiểm tra thanh toán/nhận tiền |

Các nghiệp vụ thẻ cần lưu ý:

- **Khóa/mở khóa:** quản lý quyền sử dụng thẻ theo luồng quản trị; kiểm tra đúng thẻ trước khi thao tác.
- **Đặt lại PIN:** dùng khi quên/hết lượt, tạo PIN mặc định mới và yêu cầu chủ thẻ đổi lại.
- **Thu hồi/khôi phục:** giải quyết các lượt thuê đang mở trước; việc khôi phục còn phụ thuộc có thẻ thay thế còn hiệu lực hay chưa.
- **Báo mất/hỏng:** khi không đọc được chip, chỉ thay đổi quyền chấp nhận phía server, không ghi trạng thái từ xa lên chip mất.
- **Cấp thay thế:** cần chip trắng khác và danh tính mới; không tự chuyển số dư snapshot hay đơn chờ của thẻ mất.
- **Ẩn/hiện trong lưu trữ:** thay đổi khả năng hiển thị theo luồng cho phép, không xóa lịch sử giao dịch.

Xem kỹ thông báo xác nhận trước thao tác hủy/thu hồi/reset. Đăng xuất admin sau khi bàn giao máy trạm.

## 13. Khởi động và kết thúc mỗi ngày

### 13.1. Khi đã cài và build xong

1. Bật máy, kiểm tra dịch vụ PostgreSQL và cấu hình local. Máy mới chưa có database được backend tự khởi tạo theo mục 3.
2. Nếu dùng mô phỏng, mở đúng project JCIDE và instance cần sử dụng; bật PC/SC, cho JCVM chạy.
3. Chọn **một** cách chạy: JAR local ở mục 5 hoặc script ZaloPay ở mục 11.
4. Mở kiosk và `/admin` khi cần quản trị.
5. Chọn reader, kết nối thẻ, kiểm tra ID và trạng thái trước thao tác.
6. Nếu dùng Android, mở app, kiểm tra máy chủ, thiết lập lại ADB reverse nếu cần và đăng nhập.

Không cần tạo lại database, hồ sơ, tài khoản hoặc cấp lại thẻ sau mỗi lần mở máy nếu vẫn giữ dữ liệu và instance thẻ cũ.

### 13.2. Kết thúc

1. Hoàn tất lượt thuê và thao tác ghi thẻ đang chạy. Ghi lại mã đơn/thẻ nếu còn cần đối soát.
2. Kết thúc xác minh/ngắt reader theo giao diện, đăng xuất Android và admin.
3. Dùng Ctrl+C tại terminal chạy backend hoặc script sandbox. Script sandbox dọn proxy/tunnel do nó tạo.
4. Lưu trạng thái JCVM theo khả năng môi trường nếu cần dùng lại; giữ database và cấu hình local.

Dừng tunnel khi còn đơn thanh toán có thể làm callback/redirect của đơn đó không truy cập được. Sau khi chạy lại, dùng kiểm tra đơn để backend truy vấn cổng, thay vì mặc định đơn cũ thất bại.

## 14. Kiểm thử, cập nhật và build lại

### 14.1. Kiểm tra từng phần

```powershell
npm.cmd --prefix frontend test
npm.cmd --prefix frontend run format:check
node scripts/check-architecture.mjs
node --test scripts/zalopay-public-proxy.test.mjs
mvn.cmd -B test
```

Các bài tích hợp PostgreSQL và bài gọi ZaloPay thật cần bật riêng. Không suy ra mọi kiểm thử đã chạy khi Maven có bài bị bỏ qua.

Script kiểm tra tổng hợp:

```powershell
./scripts/verify.ps1
```

Khi máy đã đủ database, Android SDK và JavaCardKit, có thể chạy đầy đủ:

```powershell
./scripts/verify.ps1 -Database -Android -Package -CardKit C:/JavaCardKit
```

`-Database` bật kiểm thử PostgreSQL dùng schema riêng; `-Android` chạy các tác vụ Android trong script; `-Package` dùng Maven verify để đóng gói; `-CardKit` thêm build CAP. Script này không tự hoàn tất thanh toán ví hay chạy nghiệm thu thẻ vật lý. Kiểm thử Android cần thiết bị dùng lệnh riêng `:app:connectedDebugAndroidTest` trong thư mục `app`.

### 14.2. Cần build gì sau khi sửa?

| Phần thay đổi | Cách áp dụng |
|---|---|
| Frontend | Dừng backend, `npm.cmd --prefix frontend run build`, `mvn.cmd -B package`, chạy JAR mới |
| Backend | Dừng backend, `mvn.cmd -B package`, chạy JAR mới |
| Cấu hình local/mật khẩu admin | Khởi động lại backend |
| Android | Build/cài APK mới |
| Applet | Build CAP hoặc JCIDE và cập nhật đúng môi trường thử nghiệm; xem xét dữ liệu trước khi cài lại |

Nếu build riêng trong `backend/` bị thiếu `locker-applet`, quay về root và build toàn workspace. Khi cần làm riêng có thể `mvn.cmd -f jcide-applet/pom.xml install` từ root trước, rồi build backend; lặp lại sau khi sửa source applet.

## 15. Sao lưu và chuyển máy

Cần giữ đồng thời database, cấu hình/khóa ứng dụng liên quan và trạng thái chip. Sao chép JAR hoặc APK không mang theo tài khoản, registry, số dư chip hoặc lịch sử.

Trước khi chuyển máy, ngừng phát sinh giao dịch và chờ các thao tác ghi đang chạy kết thúc. Ví dụ sao lưu PostgreSQL bằng công cụ đã cài trong PATH:

```powershell
New-Item -ItemType Directory -Path backups -Force | Out-Null
$backupFile = Join-Path 'backups' ('smart_locker_' + (Get-Date -Format 'yyyyMMdd_HHmmss') + '.dump')
pg_dump -h localhost -p 5432 -U postgres -W -Fc -f $backupFile smart_locker
```

Nhập mật khẩu khi được hỏi, kiểm tra lệnh thành công và file backup tồn tại. Thư mục `backups` là vị trí minh họa do người vận hành tạo, không phải cơ chế backup tự động của dự án; lưu bản sao ở nơi riêng có kiểm soát quyền truy cập.

Lưu riêng file `backend/application-local.properties`, các biến môi trường/khóa đã tùy chỉnh và thông tin phiên bản artifact. Không chia sẻ file cấu hình thật cùng tài liệu công khai.

Ở máy mới:

1. Cài công cụ, lấy source/artifact đúng phiên bản.
2. Tạo database đích trống, cấu hình kết nối và khôi phục bản dump bằng pgAdmin hoặc `pg_restore`.
3. Chuyển cấu hình/khóa riêng một cách có kiểm soát; cập nhật URL và mật khẩu DB theo máy mới.
4. Chạy `prepare-jcide.ps1` nếu dùng JCIDE ở vị trí mới; chuẩn bị đúng thẻ/instance cũ cần sử dụng.
5. Khởi động backend và kiểm tra đăng nhập, registry, ID thẻ và số dư trước khi phát sinh giao dịch.

Không restore đè database đang vận hành để thử nghiệm. Mất database không tự khôi phục đầy đủ niềm tin cấp phát chỉ bằng đọc chip; mất chip cũng không thể lấy snapshot database rồi coi là số dư đã có trên chip mới.

## 16. Xử lý lỗi thường gặp

| Hiện tượng | Cách kiểm tra/xử lý |
|---|---|
| PowerShell không nhận lệnh | Kiểm tra công cụ đã cài/PATH, mở terminal mới; npm/Maven dùng `npm.cmd`, `mvn.cmd` |
| Script `.ps1` bị chặn bởi policy | Đọc thông báo policy của máy; trên máy lab cá nhân có thể mở PowerShell với `-NoProfile -ExecutionPolicy Bypass -File <DUONG_DAN_SCRIPT>`, thay đường dẫn thật; máy tổ chức theo policy quản trị |
| Lỗi kết nối database | PostgreSQL đang chạy, đúng host/cổng/database, username/password trong file local; database chưa có cần CREATEDB hoặc tạo thủ công |
| Backend báo port 7816/7817 đã dùng | Xem tiến trình sở hữu cổng và dừng đúng phiên cũ, không chạy hai backend |
| Không mở được web | Xem log startup, database, migration và đúng URL/cổng |
| Web vẫn là bản cũ | Build FE, đóng gói JAR lại, chạy đúng JAR mới rồi tải lại trang |
| Không thấy link Quản trị | Đây là giao diện hiện tại; nhập `http://localhost:7816/admin` |
| Admin chưa cấu hình mật khẩu | Tạo file local, chạy script đặt mật khẩu, khởi động lại backend |
| Admin báo chờ đăng nhập | Đã vượt giới hạn sai; chờ thời gian hiển thị và kiểm tra lại mật khẩu |
| Thiếu dependency `locker-applet` | Build Maven từ root hoặc install module applet trước khi build riêng backend |
| Không có reader | Driver, PC/SC đã bật trong JCIDE, JCVM đang chạy; làm mới danh sách |
| Có reader nhưng không có thẻ | Kiểm tra thẻ đã insert/instance đã chạy và có applet; reader không đồng nghĩa luôn có thẻ |
| SELECT trả `6A82` | Applet chưa cài hoặc sai AID; phân biệt package AID và applet/instance AID |
| Protocol không phải v5 | Kiểm tra source/CAP/instance đang chạy, không cấp mới bằng bản cũ |
| Thẻ trắng bị kiosk từ chối | Dùng luồng chẩn đoán/cấp phát admin; thẻ chưa có registry chưa dùng được nghiệp vụ |
| Hồ sơ không cấp thêm thẻ được | Kiểm tra đã có tài khoản, còn thẻ hiệu lực hoặc phiên cấp dở chưa xử lý |
| Timeout APDU/reader bận | JCVM có đang pause; Debug Shell hoặc app khác giữ reader; kiểm tra kết nối |
| Không đọc hồ sơ/ví được | Còn yêu cầu đổi PIN, thẻ không ACTIVE, chưa xác minh hoặc PIN đã khóa |
| Điện thoại bị từ chối | Nếu nhập phải đủ 10 chữ số, không `+84`/dấu cách/chữ; không dùng kiểu số làm mất số 0 đầu |
| PIN `6983`/hết lượt | Dùng luồng admin đặt lại PIN trên đúng chip; rút cắm không cấp lại lượt |
| Android không đăng nhập/kết nối | Kiểm tra base URL, backend, ADB reverse/LAN, firewall; debug HTTP và release HTTPS |
| Số dư Android chưa thay đổi | Đọc/đồng bộ chip tại kiosk trước rồi refresh; app không đọc chip từ xa |
| ZaloPay chưa sẵn sàng | Chạy script sandbox, kiểm tra tunnel/profile và hai URL HTTPS; JAR local không tự tạo tunnel |
| cloudflared không chạy/tunnel lỗi | Kiểm tra PATH, Internet, log `.sandbox/tunnel.log` và `.sandbox/tunnel-out.log` |
| Đã trả online nhưng ví chip chưa tăng | Kiểm tra `PAID / WAITING`, nhận bằng đúng chip/PIN tại trạm |
| Đơn chưa nhận được callback | Bấm kiểm tra đơn để backend truy vấn cổng; kiểm tra tunnel của phiên tạo đơn |
| `UNKNOWN`, `REVIEW` hoặc tiền chưa rõ | Giữ ID thẻ/mã đơn, ngừng thử lại lệnh tiền và đối chiếu lịch sử/revision |
| Phí khác ví dụ | Kiểm tra giá đã chốt, phút thực tế và offset mô phỏng |

Xem tiến trình chiếm cổng bằng lệnh chỉ đọc:

```powershell
Get-NetTCPConnection -LocalPort 7816,7817 -State Listen -ErrorAction SilentlyContinue |
    Select-Object LocalAddress,LocalPort,OwningProcess
```

Log backend nằm ở terminal đang chạy, trừ khi người vận hành chủ động chuyển hướng ra file. Log/tệp phiên sandbox nằm trong `.sandbox/`; báo cáo Maven ở `backend/target/surefire-reports/` và `jcide-applet/target/surefire-reports/`. Khi gửi log hỗ trợ, che PIN, mật khẩu, token và khóa cấu hình.

## 17. Kịch bản thực hành hoàn chỉnh

Chuẩn bị một hồ sơ mới và thẻ thử nghiệm trắng. Đây là kết quả **dự kiến**, không phải số dư đã có sẵn trên mọi máy.

| Bước | Thao tác | Kết quả cần quan sát |
|---|---|---|
| 1 | Chạy PostgreSQL, JCVM và backend | Web/API mở được, thấy đúng reader |
| 2 | Admin tạo hồ sơ, bàn giao tài khoản tự sinh; người dùng đổi mật khẩu lần đầu | Không cần nhập tay tài khoản; đăng nhập lại bằng mật khẩu mới |
| 3 | Cấp thẻ trắng v5 | Có ID KIOSK và PIN mặc định, yêu cầu đổi PIN |
| 4 | Đổi PIN lần đầu ở kiosk | Thẻ sẵn sàng sử dụng, PIN mới xác minh được |
| 5 | Đọc hồ sơ, cập nhật điện thoại/ảnh | Đọc lại đúng dữ liệu vừa lưu |
| 6 | Nạp trực tiếp 100.000đ | Số dư 100.000đ nếu bắt đầu từ 0 |
| 7 | Thanh toán thủ công 10.000đ | Số dư 90.000đ |
| 8 | Thuê ngăn giá 5.000đ/giờ | Trả trước 5.000đ, còn 85.000đ |
| 9 | Trả trong khoảng tính phí 61–120 phút | Thu thêm 5.000đ, còn 80.000đ |
| 10 | Android xem thẻ và lịch sử | Hiển thị đúng chủ và số dư đồng bộ |
| 11 | Tạo và thanh toán đơn sandbox 1.000đ | Đơn PAID/WAITING, chip vẫn 80.000đ |
| 12 | Đúng chip nhận khoản chờ tại kiosk | PAID/CREDITED, số dư 81.000đ |
| 13 | Refresh app và xem admin | Số dư/đơn/lịch sử khớp, không nhận trùng |
| 14 | Hoàn tất và đăng xuất | Không còn thao tác ghi đang chạy |

Nếu muốn trình diễn sai PIN, làm sau chuỗi chính để tránh khóa thẻ giữa buổi. Nếu chưa thanh toán được ví sandbox, ghi rõ đã dừng ở tạo/truy vấn đơn, không báo hoàn tất bước 11–13.

Ngày 26/12/2026 đã kiểm tra tạo/truy vấn đơn trên cổng sandbox và callback sai chữ ký qua tunnel; chưa nghiệm thu cùng một lần thanh toán ví trên điện thoại → callback hợp lệ → nhận tiền lên chip thật. Xem chi tiết bằng chứng tại [ZALOPAY_SANDBOX.md](ZALOPAY_SANDBOX.md).

## 18. Tra cứu nhanh

### 18.1. Lệnh dùng nhiều

| Việc cần làm | Lệnh tại root |
|---|---|
| Cài dependency web | `npm.cmd --prefix frontend ci` |
| Build web | `npm.cmd --prefix frontend run build` |
| Build backend/workspace | `mvn.cmd -B package` |
| Chạy local | `java -jar backend/target/smart-locker-pcsc-1.0.jar` |
| Chạy ZaloPay demo | `./scripts/start-zalopay-sandbox.ps1` |
| Đặt/reset mật khẩu admin | `./scripts/set-admin-password.ps1` rồi khởi động lại backend |
| Chuẩn bị JCIDE | `./jcide-applet/prepare-jcide.ps1` |
| Build CAP | `./jcide-applet/build.ps1 -CardKit C:/JavaCardKit` |
| Kết nối API qua USB | `adb reverse tcp:7816 tcp:7816` |
| Kiểm tra tổng hợp | `./scripts/verify.ps1` |

### 18.2. Tài liệu chuyên sâu

- [README dự án](../README.md): tổng quan, cấu trúc và artifact.
- [Kịch bản demo](DEMO_SCRIPT.md): trình tự trình diễn và tiêu chí quan sát.
- [Applet v5](APPLET_V5.md): giao thức và vòng đời thẻ hiện tại.
- [JCIDE](../jcide-applet/README.md): source, junction, AID và CAP.
- [Luồng hồ sơ/tài khoản/thẻ](../backend/USER_CARD_FLOW.md): quy trình và API liên quan.
- [Android](../app/README.md): cấu hình app và kiểm thử.
- [ZaloPay Sandbox](ZALOPAY_SANDBOX.md): vận hành sandbox và kết quả kiểm tra.
- [Kiến trúc](ARCHITECTURE.md): tổ chức mã nguồn và ranh giới các thành phần.

### 18.3. Ranh giới của bản demo

Các lệnh trong hướng dẫn ưu tiên môi trường local/dev và sandbox. Không dùng profile dev, merchant thử nghiệm hay APK debug để vận hành tiền thật. Khi triển khai thật cần cấu hình prod, HTTPS, thông tin merchant được cấp riêng, thiết bị và quy trình vận hành được nghiệm thu. Profile prod có kiểm tra cấu hình riêng; hướng dẫn này không thay thế quy trình triển khai production.
