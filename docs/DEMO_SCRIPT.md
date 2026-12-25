# Kịch bản demo Smart Locker từ khởi động đến kết thúc

Đối chiếu mã nguồn và artifact ngày 25/12/2026. Đây là kịch bản thao tác và tiêu chí cần quan sát, không phải biên bản xác nhận mọi bước đã chạy thành công trên thẻ thật. Giao thức mục tiêu là applet v5. Khi tài liệu lịch sử mô tả KOS, giao thức 4 hoặc tạo PIN từ thẻ chưa có PIN, dùng quy trình v5 trong tài liệu này và [APPLET_V5.md](APPLET_V5.md).

## 1. Chỉ chạy backend có đủ không

**Đủ để phục vụ web đã build và API cho Android, khi PostgreSQL đã chạy và cấu hình kết nối đúng.** Android vẫn phải được cài, mở và cấu hình địa chỉ API. Các thao tác trên chip còn cần JCVM/Java Card và đầu đọc PC/SC.

| Thành phần | Khi demo cần làm gì | Có chạy cùng JAR không |
|---|---|---|
| PostgreSQL | Chạy dịch vụ, giữ database `smart_locker` và cấu hình local | Không |
| Backend | Chạy JAR bằng Java 17 trở lên | Là tiến trình chính |
| Web kiosk và admin | Mở trình duyệt tới backend | Có, frontend build được đóng gói trong JAR |
| Android | Cài APK, mở app, đặt địa chỉ API | Không; APK chạy trên điện thoại/emulator |
| Applet | Chạy trong JCVM hoặc được cài trên chip | Không |
| JCIDE và đầu đọc ảo | Bật khi demo thẻ mô phỏng qua PC/SC | Không |
| Proxy và tunnel ZaloPay | Cần khi demo callback online theo script sandbox | Script sandbox mở riêng các tiến trình này |

Kiểm tra artifact hiện có: cả **6 file** trong `frontend/dist` đã có trong `BOOT-INF/classes/static/` của JAR và khớp SHA-256. JAR không đóng gói thư viện JCardSim hoặc module applet để chạy thay chip. Kết quả này áp dụng cho bản JAR kiểm tra tại thời điểm viết; nếu sửa frontend, phải build và đóng gói lại.

## 2. File nào dùng để chạy

Các đường dẫn bên dưới tính từ thư mục gốc `smart-locker-pcsc`.

| Mục đích | File hoặc thư mục |
|---|---|
| Chạy backend và web | `backend/target/smart-locker-pcsc-1.0.jar` |
| Cài ứng dụng Android debug | `app/app/build/outputs/apk/debug/app-debug.apk` |
| CAP để nạp vào môi trường Java Card phù hợp | `jcide-applet/build/locker/javacard/locker.cap` |
| Entry point của applet | `jcide-applet/src/main/java/locker/LockerCardApplet.java` |
| Build CAP | `jcide-applet/build.ps1` |
| Cấu hình DB và quản trị local | `backend/application-local.properties` |
| Bật toàn bộ backend, proxy và tunnel sandbox | `scripts/start-zalopay-sandbox.ps1` |

Không chạy các file trong `jcide-applet/backups`, file `.bak` hoặc CAP sao lưu. Mở project `jcide-applet/jcide-applet.jcproj`; lần đầu clone hoặc di chuyển thư mục, chạy `./jcide-applet/prepare-jcide.ps1` trước. Xem `jcide-applet/README.md` để biết cách dùng chung source giữa JCIDE và Maven.

`LockerCardApplet` không có `main()` để chạy bằng `java LockerCardApplet`. JCRE gọi `install()` khi cài instance, rồi gọi `process(APDU)` khi nhận lệnh. Bảy lớp Java được biên dịch chung thành **một package, một applet**:

| Lớp | Vai trò khi trình bày |
|---|---|
| `LockerCardApplet` | Nhận APDU, PIN, vòng đời và điều phối |
| `CardProtocol` | Hằng giao thức, kiểm tra dữ liệu, revision |
| `CardData` | Hồ sơ, liên hệ, ảnh |
| `CardWallet` | Số dư, nạp và thanh toán |
| `CardVault` | Master key, bọc khóa và record AES |
| `CardHmac` | HMAC và thành phần phục vụ PBKDF2 |
| `CardIdentity` | RSA, public key, chữ ký và intent giao dịch |

Giá trị cấu hình phải thống nhất:

```text
Java Card API : 2.2.2
Package       : locker
Applet class  : locker.LockerCardApplet
Package AID   : 11223344556677
Applet AID    : 1122334455667788
CLA nghiệp vụ : 80
Protocol      : 05 00
```

## 3. Chuẩn bị trước buổi demo

Chuẩn bị một thẻ thử nghiệm trắng hoặc một môi trường JCVM dành riêng cho lần cấp mới; tài khoản quản trị; Android đã cài APK; một ảnh JPEG nhỏ không quá 4.096 byte; mạng Internet và ví sandbox nếu có phần ZaloPay. Nếu muốn diễn giải thẻ sai chủ hoặc cấp thẻ thay thế, chuẩn bị thêm thẻ/môi trường riêng và hồ sơ thứ hai.

Một applet đã cài có trạng thái riêng. Bảy lớp Java không tương đương bảy thẻ. Không cài lại applet đang giữ tiền/dữ liệu giữa buổi để giả lập rút cắm; cài lại có thể mất ID, khóa và dữ liệu cũ. Với JCVM, phải biết cách môi trường đó giữ trạng thái khi dừng hoặc khởi động lại.

Tạo một hồ sơ mới để diễn tập cấp phát; một hồ sơ đã có thẻ còn hiệu lực không được cấp thêm tùy ý. Dùng tài khoản demo của mình, không dùng bản ghi SQL dựng cho ảnh báo cáo. Schema `report42_20261224_2345` và các đơn `REPORT-UI-*` chỉ là dữ liệu minh họa giao diện, không chứng minh có chip tương ứng hay có thanh toán cổng.

Mở sẵn hai tab trình duyệt: kiosk và admin. Có thể chia vai người dẫn, người thao tác web, người thao tác Android và người quan sát nhật ký; nhóm tự phân công tên thành viên.

## 4. Khởi động hệ thống

### 4.1 Kiểm tra bản build

Mở PowerShell tại thư mục gốc:

```powershell
Set-Location 'C:\Users\Admin\Desktop\SmartCard\Project\smart-locker-pcsc'
Test-Path backend/target/smart-locker-pcsc-1.0.jar
Test-Path app/app/build/outputs/apk/debug/app-debug.apk
Test-Path jcide-applet/build/locker/javacard/locker.cap
```

Cả ba lệnh cần trả `True`. Không cần build lại mỗi lần mở máy. Khi có thay đổi, chọn đúng phần:

| Phần vừa sửa | Việc phải làm |
|---|---|
| Frontend | `npm.cmd --prefix frontend run build`, rồi `mvn.cmd package` tại root, sau đó khởi động lại JAR |
| Backend | `mvn.cmd package` tại root, sau đó khởi động lại JAR |
| Android | Build APK mới trong project `app`, rồi cài APK mới lên thiết bị |
| Applet | Build CAP mới và chuẩn bị cài/chạy đúng instance thử nghiệm; build không tự cập nhật chip |

Lệnh build CAP khi cần:

```powershell
./jcide-applet/build.ps1 -CardKit C:/JavaCardKit
```

Lệnh build APK khi cần:

```powershell
Push-Location app
./gradlew.bat :app:assembleDebug
Pop-Location
```

Gradle cần JDK/Android SDK đã cấu hình cho project. Nếu vừa sửa FE mà chỉ khởi động lại JAR cũ thì web vẫn là bản cũ; tải lại trang không đóng gói lại frontend.

### 4.2 PostgreSQL

Đảm bảo PostgreSQL chạy, cấu hình local có đúng URL, tài khoản, mật khẩu DB và mật khẩu admin. Profile dev/sandbox tự tạo database `smart_locker` còn thiếu nếu tài khoản có CREATEDB; database đã có được giữ nguyên. Khởi động backend sẽ áp dụng migration chưa chạy và kiểm tra schema. Giữ nguyên database/registry giữa các buổi nếu muốn dùng lại đúng thẻ đã cấp.

Mật khẩu admin lưu ở dạng băm trong `locker.admin.password-hash`. Khi cần đặt mới, chạy `./scripts/set-admin-password.ps1` và khởi động lại backend; không sửa hash thành mật khẩu rõ. Admin sai 5 lần sẽ khóa đăng nhập 5 phút, khác với giới hạn 3 lần sai PIN trên chip.

### 4.3 Chọn một trong hai cách chạy backend

**Cách A: demo local, không thực hiện vòng thanh toán ZaloPay đầy đủ.**

```powershell
java -jar backend/target/smart-locker-pcsc-1.0.jar
```

**Cách B: demo có ZaloPay sandbox và callback.** Chuẩn bị `cloudflared`, Node.js và Internet, rồi chạy:

```powershell
./scripts/start-zalopay-sandbox.ps1
```

Script B đã khởi động backend ở cổng 7816, proxy ở 7817 và tunnel HTTPS; không chạy thêm lệnh `java -jar` ở cửa sổ khác. Nếu backend cũ đang chiếm 7816, dừng đúng phiên backend đó trước. Script không tự tắt tiến trình khác.

Proxy chỉ công khai callback và trang quay về. Android tiếp tục dùng local/LAN/USB, không lấy URL tunnel này làm base URL cho toàn bộ API. Giữ cửa sổ script hoạt động đến khi xử lý xong các đơn demo. URL tunnel thay đổi sau mỗi lần mở lại; thông tin phiên nằm ở `.sandbox/endpoints.json`.

Mở:

```text
Kiosk: http://localhost:7816/
Admin: http://localhost:7816/admin
```

Kiểm tra nhanh, chỉ đọc trạng thái:

```powershell
Invoke-RestMethod http://localhost:7816/api/status
Invoke-RestMethod http://localhost:7816/api/readers
```

Web mở được chưa có nghĩa chip đã kết nối. Danh sách reader xuất hiện cũng chưa chứng minh đang có thẻ trong reader.

### 4.4 Chuẩn bị applet trên JCIDE và PC/SC

JCIDE ở máy hiện tại: `C:\JavaCardKit\SDK\Tools\JCIDE\JCIDE.exe`.

1. Với môi trường trắng, chạy `./jcide-applet/prepare-jcide.ps1` rồi mở `jcide-applet/jcide-applet.jcproj`. Project đã khai báo đủ bảy lớp trong package `locker` và dùng chung mã nguồn `src/main/java/locker` qua junction `src/locker`.
2. Cấu hình API, applet class và hai AID đúng bảng ở mục 2. Nếu dùng project JCIDE cũ ngoài repo, kiểm tra đường dẫn source; mở được một file `.java` chưa chứng minh project đang build đúng source đó.
3. Nhấn **F7** để build, **Ctrl+F8** để Run. Trong cấu hình IDE, bật **Enable PC/SC**; tài liệu tutorial cài kèm JCIDE mô tả tùy chọn này tại IDEConfig. Giữ simulator chạy để ứng dụng PC/SC truy cập reader ảo.
4. Cho JCVM chạy tiếp nếu đang dừng ở breakpoint. Chọn reader tương ứng ở web, thường có tên `JAVACOS Virtual Contact Reader 0`; tên thực tế lấy từ danh sách, không gõ cứng nếu máy khác.
5. Dùng **Admin → Cấp phát thẻ → Chẩn đoán thẻ trong đầu đọc** để kiểm tra môi trường trước khi cấp. Thẻ trắng chưa có registry có thể bị kiosk từ chối nhận diện nghiệp vụ; đây là lúc phải dùng luồng cấp phát admin.
6. Nếu dùng thẻ vật lý, dùng công cụ quản lý thẻ tương thích để load/install `locker.cap` lên đúng thẻ thử nghiệm và đăng ký đúng applet AID. Không chạy CAP bằng `java -jar` và không tự cài đè thẻ đang dùng.

CAP build bằng script và project Run/Debug trong JCIDE là hai cách chuẩn bị artifact/môi trường; phải xác nhận instance đang chạy thực sự là v5. Repo không tự động import source vào JCIDE hoặc install CAP khi backend mở.

Nếu quen Debug Shell, có thể kiểm tra chỉ đọc trước khi host giữ kết nối:

```text
SELECT applet : 00 A4 04 00 08 11 22 33 44 55 66 77 88
Đọc protocol : 80 0D 00 00 02
Mong đợi     : 05 00 90 00
```

`90 00` là status word thành công. Nếu trả giao thức khác, dừng bước cấp mới và kiểm tra instance/source. Không để Debug Shell hoặc công cụ khác tranh cùng kết nối PC/SC khi thao tác ở kiosk. JCardSim dùng cho test JVM không tự tạo reader PC/SC để backend sử dụng.

### 4.5 Android

Cài `app/app/build/outputs/apk/debug/app-debug.apk`, mở ứng dụng và bấm bánh răng ở màn hình đăng nhập để đặt API.

| Thiết bị | Địa chỉ/cách kết nối |
|---|---|
| Android Emulator của Android Studio | `http://10.0.2.2:7816/` |
| Điện thoại qua USB hoặc emulator có ADB | Chạy `adb reverse tcp:7816 tcp:7816`, sau đó dùng `http://127.0.0.1:7816/` |
| Điện thoại cùng Wi-Fi | Dùng IP LAN thật của máy backend và cổng 7816; kiểm tra firewall/mạng |
| MuMu | Không mặc định coi `10.0.2.2` giống Android Studio; ưu tiên ADB reverse với đúng serial |

Ví dụ cho MuMu instance 0 đã được quan sát tại máy này; cổng ADB có thể khác ở máy/instance khác:

```powershell
adb connect 127.0.0.1:16384
adb devices
adb -s 127.0.0.1:16384 reverse tcp:7816 tcp:7816
adb -s 127.0.0.1:16384 install -r app/app/build/outputs/apk/debug/app-debug.apk
```

Nếu `adb` chưa nằm trong PATH, dùng `adb.exe` trong `C:\Users\Admin\AppData\Local\Android\Sdk\platform-tools`. Đăng nhập app bằng tài khoản người dùng được admin tạo, không nhập mật khẩu admin hay PIN thẻ. Các địa chỉ HTTP trên dùng cho APK debug; release yêu cầu HTTPS. App không tự mở chỉ vì backend đã bật.

## 5. Lời mở đầu khi trình bày

> Hệ thống gồm applet trên smart card, host PC/SC, backend, web và Android. Thẻ quyết định PIN, hồ sơ được bảo vệ và số dư. Backend điều phối thao tác, quản lý tủ và lưu lịch sử. Android hiển thị dữ liệu đã đồng bộ, đồng thời tạo đơn nạp online; muốn ghi tiền vào chip vẫn phải mang đúng thẻ đến trạm.

Chỉ rõ trên màn hình đâu là JCIDE/JCVM, đâu là terminal backend, web kiosk, admin và Android. Tránh gọi điện thoại hoặc database là smart card.

## 6. Cấp thẻ mới và đổi PIN bắt buộc

1. Vào admin, đăng nhập bằng mật khẩu quản trị đã cấu hình.
2. Mở **Hồ sơ người dùng**, tạo hồ sơ demo với ngày sinh hợp lệ và dữ liệu liên hệ ngắn. Ví dụ tên “Người dùng demo”, quê quán “Hà Nội”, điện thoại 10 chữ số và email demo của nhóm.
3. Hồ sơ mới đã tự có tài khoản và mật khẩu tạm trong khung Bàn giao tài khoản. Bàn giao một lần cho chủ tài khoản; đăng nhập APK mới và bắt buộc đổi mật khẩu trước khi dùng app. Mật khẩu mới dài 10–128 ký tự, khác mật khẩu tạm và khác với PIN thẻ về mục đích sử dụng.
4. Mở **Cấp phát thẻ**, chọn đúng reader và hồ sơ vừa tạo; chẩn đoán thẻ trắng v5 trước khi cấp.
5. Bấm cấp và chờ kết quả. Không tháo thẻ hoặc bấm lặp lúc đang ghi.
6. Quan sát mã do backend cấp: `KIOSK` + ngày `yyyyMMdd` + bảy chữ số thứ tự toàn hệ thống. Ngày thực tế lấy theo lần cấp; không bắt buộc mã demo phải đúng ví dụ trong báo cáo.
7. Quan sát PIN mặc định ngẫu nhiên sáu chữ số được bàn giao qua admin và trạng thái chờ đổi PIN. Ghi PIN đúng chỗ riêng để thao tác; không đọc nhầm mật khẩu tài khoản sang đây.
8. Tại kiosk, quét đúng thẻ. Chứng minh rằng chưa đổi PIN thì chưa được dùng hồ sơ/ví; chuyển sang **Đổi PIN lần đầu**.
9. Nhập PIN mặc định, PIN cá nhân mới 4–8 chữ số khác PIN mặc định và xác nhận khớp. PIN tại kiosk dùng bàn phím số trong modal.
10. Kiểm tra trạng thái ACTIVE. Đổi PIN đóng phiên cũ, nên xác minh lại bằng PIN mới khi cần đọc dữ liệu hoặc giao dịch.

Lời dẫn: “Thẻ không được giao ở trạng thái chưa có PIN. Mỗi lần cấp có PIN mặc định riêng; chủ thẻ bắt buộc đổi trước khi sử dụng.”

Nếu cấp phát dở ở `PERSONALIZING`, giữ đúng thẻ/hồ sơ và dùng tiếp tục cấp. Không xóa reservation, sửa ID bằng SQL hoặc đổi sang chip khác để cố hoàn tất cùng phiên.

## 7. Xác thực thẻ và cập nhật thông tin

1. Quan sát kết nối, ID, trạng thái và revision. Host đối chiếu registry rồi kiểm tra proof RSA bằng public key đã ghim lúc cấp phát.
2. Xác minh PIN, đọc hồ sơ/số dư. Chỉ rõ ID, mã hồ sơ, họ tên và ngày sinh đã khóa sau cấp.
3. Đổi quê quán, điện thoại hoặc email trong **Thông tin thẻ**, nhập PIN xác nhận và lưu. Đọc lại để đối chiếu giá trị và revision mới.
4. Thử một email sai định dạng hoặc điện thoại chứa chữ để minh họa validation. Đầu vào không hợp lệ phải bị từ chối; không lấy lỗi này làm một lần nhập sai PIN nếu chưa phát lệnh VERIFY.
5. Chọn JPEG thật không quá 4.096 byte để cập nhật ảnh qua chức năng riêng; đọc lại ảnh sau khi hoàn tất. Không chỉ đổi phần mở rộng file thành `.jpg`.
6. Kết thúc xác minh, ngắt/kết nối lại đúng thẻ đang giữ trạng thái, xác minh lại và đọc dữ liệu để thấy dữ liệu bền vững còn trên chip.

Giữ dữ liệu liên hệ demo ngắn. Hiện hàm nhận APDU giới hạn 128 byte, tính cả ba byte độ dài của lệnh cập nhật liên hệ; chưa nghiệm thu đồng thời mọi trường ở độ dài cực đại. Không dùng giá trị vượt giới hạn này để diễn đạt rằng luồng đã hỗ trợ toàn bộ trường hợp biên.

Lời dẫn: “AES bảo vệ dữ liệu lưu trên chip; PIN mở quyền sử dụng và khóa phiên. RSA giúp host xác thực thẻ, còn validation bảo vệ cấu trúc dữ liệu ở giao diện, backend và APDU.”

## 8. Nạp và thanh toán bằng ví trên chip

Với thẻ mới và số dư ban đầu bằng 0, chọn một ví dụ số liệu thống nhất:

| Bước | Tiền thay đổi | Số dư dự kiến |
|---|---:|---:|
| Ban đầu | 0 | 0 |
| Nạp trực tiếp tại kiosk | +100.000 | 100.000 |
| Thanh toán thủ công | −10.000 | 90.000 |
| Thuê tủ S, trả trước giờ đầu | −5.000 | 85.000 |
| Trả tủ trong giờ tính phí thứ hai | −5.000 | 80.000 |
| Nhận đơn ZaloPay sandbox 1.000 đồng | +1.000 | 81.000 |

Đây là phép tính dự kiến cho đúng chuỗi thao tác, không phải số dư đã đo sẵn. Nếu có thêm thao tác hoặc giá khác mặc định, tính lại từ số dư thực.

1. Vào **Ví trên thẻ**, nạp trực tiếp 100.000 đồng, nhập đúng PIN và chờ kết quả.
2. Đọc số dư lại; đối chiếu nhật ký, trạng thái `SUCCEEDED`, số dư trước/sau và revision. Nạp trực tiếp là nghiệp vụ demo tại trạm, không gọi ZaloPay.
3. Thanh toán 10.000 đồng bằng PIN; kiểm tra còn 90.000 đồng.
4. Nếu muốn thử số tiền không hợp lệ hoặc không đủ số dư, ghi nhận bị từ chối và số dư không đổi; không tự coi mọi lỗi đều là sai PIN.

Lời dẫn: “Mỗi giao dịch tiền được ràng buộc với loại thao tác, số tiền, revision và nonce trong proof RSA. Một dòng SQL hoặc giao diện báo đã gửi request chưa đủ kết luận chip đã ghi tiền.”

## 9. Thuê tủ, tính phí và trả tủ

1. Ở **Thuê & trả tủ**, chọn ngăn S còn trống và giá 5.000 đồng/giờ. Quét đúng thẻ, nhập PIN và xác nhận gửi đồ.
2. Chỉ sau khi backend xác nhận thành công mới theo minh họa mở cửa, cất đồ và đóng cửa. Đây là hướng dẫn bằng hình, không khẳng định có chốt khóa/cảm biến thật.
3. Kiểm tra lượt ACTIVE, ngăn được đánh dấu của mình, số dư còn 85.000 đồng theo ví dụ.
4. Trong lúc chờ ít nhất 65 giây kể từ thời điểm thuê, chuyển qua Android để giới thiệu các màn hình ở mục 10. Không thao tác thêm giao dịch tiền trong đoạn này nếu muốn giữ ví dụ số dư.
5. Admin mở **Mô phỏng hệ thống**, bấm **+1 giờ** đúng một lần. UI hiện có các nút +1, +3 và +10 giờ; không có ô nhập tùy ý 61 phút.
6. Trở lại kiosk và trả tủ ngay, khi tổng thời gian tính phí nằm trong khoảng 61–120 phút. Hệ thống tính hai giờ, tổng 10.000 đồng, đã trả 5.000 đồng nên chỉ thu thêm 5.000 đồng.
7. Nhập PIN, chờ thành công, thực hiện minh họa lấy đồ/đóng cửa. Kiểm tra ngăn trống, lượt COMPLETED, lịch sử phí và số dư 80.000 đồng.

Giờ tính phí = `max(1, ceil(số_phút / 60))`. Nếu thời gian thực đã vượt khoảng dự kiến, dùng phí thực tế thay vì khẳng định luôn thu thêm 5.000 đồng. Trả trong giờ đầu không có khoản bổ sung thì không gửi PAY bằng 0.

Phần mở rộng, tách khỏi bảng số dư chính: thuê tối đa hai ngăn bằng cùng thẻ rồi thử ngăn thứ ba; dùng thẻ khác thử trả ngăn không thuộc mình. Không được chiếm thêm ngăn hoặc trừ tiền cho yêu cầu bị từ chối. Hoàn tất các lượt mở sau thử nghiệm.

## 10. Trình bày đầy đủ ứng dụng Android và tài khoản web

Đăng nhập Android bằng tài khoản vừa tạo; nếu thẻ chưa đổi PIN, có thể giới thiệu thông báo yêu cầu đến trạm và việc chặn tạo đơn. Sau kích hoạt, làm mới để nhận trạng thái mới.

| Màn hình/nhóm | Thao tác cần trình bày |
|---|---|
| Trang chủ | Chọn thẻ, ẩn/hiện số dư, thời điểm đồng bộ, hoạt động gần đây và tổng thu/chi trong dữ liệu đã tải |
| Thẻ | Danh sách sở hữu, trạng thái, chi tiết hồ sơ thẻ, sao chép ID, mở lịch sử đúng thẻ |
| Lịch sử | Bốn bộ lọc, nhóm ngày, tải thêm nếu có, mở chi tiết và số dư trước/sau |
| Cá nhân | Hồ sơ tài khoản, hướng dẫn, cấu hình máy chủ, đăng xuất |
| Phiên | Nêu lựa chọn ghi nhớ, token hết hạn và việc đổi server/đăng xuất xóa ngữ cảnh tài khoản |
| Nạp online | Tạo đơn, mở thanh toán, kiểm tra trạng thái và hướng dẫn nhận tại trạm theo mục 11 |

Làm mới sau khi kiosk đã đọc/đồng bộ chip. App refresh chỉ tải API, không đọc chip từ xa; số dư chưa đồng bộ không được hiểu là 0. Giao diện sáng/tối theo hệ thống, không trình bày một nút đổi theme riêng không tồn tại.

Mở thêm tab **Tài khoản** trên web: đăng nhập, xem thẻ sở hữu, lịch sử phân trang và hướng dẫn đổi PIN lần đầu khi có đúng chip tại trạm. Web tài khoản hiện không có màn hình tạo đơn ZaloPay như Android. Các chức năng sửa hồ sơ/ảnh chip, đổi PIN và dùng ví chip thực hiện tại kiosk; Android không nhập PIN, không đọc NFC/PCSC và không giữ khóa thẻ.

## 11. Nạp ZaloPay sandbox từ đầu đến cuối

Thực hiện khi đã chọn cách khởi động B, có Internet, thẻ ACTIVE và ví sandbox chuẩn bị sẵn. Dùng ứng dụng ví thử nghiệm theo [hướng dẫn Test wallets chính thức](https://docs.zalopay.vn/docs/developer-tools/test-instructions/test-wallets/), đã đối chiếu ngày 25/12/2026; lấy bộ cài và quy trình đăng ký từ trang đó, không dùng ví tiền thật để thay môi trường thử.

1. Android chọn đúng thẻ, tạo đơn nạp 1.000 đồng. Ghi nhận mã đơn thật được backend trả về.
2. Quan sát `PENDING / WAITING`; mở trang thanh toán và người trình diễn tự hoàn tất trong ví sandbox.
3. Quay về app, bấm kiểm tra đơn. Backend xác minh callback hoặc truy vấn cổng trước khi xác nhận `PAID`.
4. Khi thấy `PAID / WAITING`, đối chiếu số dư chip: vẫn chưa được cộng 1.000 đồng chỉ từ việc trả tiền online.
5. Tại kiosk, đặt đúng chip, vào **Ví trên thẻ → Kiểm tra khoản chờ nạp**, nhập PIN và chọn đúng đơn.
6. Bấm nhận tiền và nhập PIN theo yêu cầu. Bước kiểm tra danh sách và bước ghi tiền có thể yêu cầu xác minh riêng; không hiểu rằng nhập PIN một lần cho phép mọi thao tác sau đó.
7. Host thực hiện proof RSA và TOPUP; khi đã xác nhận ghi chip, kiểm tra `PAID / CREDITED`, số dư tăng đúng một lần và TOPUP trong lịch sử.
8. Làm mới Android. Với ví dụ chính, số dư sau đồng bộ là 81.000 đồng.
9. Tải lại khoản chờ hoặc thử nhận lại cùng đơn: hệ thống phải chặn nhận trùng/không còn đưa đơn đã nhận vào danh sách chờ.
10. Admin mở **Nạp ZaloPay** để đối chiếu mã đơn, mã cổng và hai nhóm trạng thái.

Lời dẫn: “Thanh toán online và nhận vào chip là hai giai đoạn. Chỉ khi đúng thẻ trở lại trạm và chip xác nhận thì tiền mới thành số dư dùng được trên thẻ.”

Nếu chưa trả được bằng ví sandbox, chỉ ghi nhận đã tạo đơn/chưa thanh toán. Không sửa SQL sang PAID, không tạo callback giả rồi giới thiệu là thanh toán thật của cổng. Nếu có `PROCESSING`, `REVIEW` hoặc nhật ký `UNKNOWN`, dừng thao tác nhận lại và đối soát; không dùng nút nạp thủ công để bù khi chưa biết chip đã ghi hay chưa.

## 12. Sai PIN, rút cắm và quên PIN

Đặt đoạn này sau các giao dịch chính để việc khóa PIN không làm gián đoạn phần trình bày.

1. Ghi nhận ID, số dư, ảnh và revision hiện tại. Đảm bảo không còn lượt thuê cần xử lý.
2. Chọn một PIN biết chắc khác PIN cá nhân, xác minh sai một lần. Quan sát còn hai lượt.
3. Ngắt/kết nối lại cùng chip, giữ nguyên trạng thái persistent, rồi chẩn đoán lại: vẫn còn hai lượt. Không cài lại hoặc tạo JCVM trắng để làm bước này.
4. Nhập sai thêm hai lần: số lượt về 0, PIN khóa, có thể quan sát SW `6983`. Sau đó rút cắm không khôi phục lượt và nhập PIN đúng cũng không tự mở khóa.
5. Admin chọn đúng thẻ và **Đặt lại PIN**. Backend xác thực quản trị với chip, cấp PIN mặc định ngẫu nhiên mới và đưa thẻ về chờ đổi PIN.
6. Người dùng đổi PIN mặc định mới sang PIN cá nhân mới, xác minh lại, đọc hồ sơ, ảnh và ví.
7. Đối chiếu ID, dữ liệu và số dư vẫn giữ; revision có thể tăng do thao tác quản trị/đổi PIN. Không khẳng định revision phải giữ nguyên.

Lời dẫn: “Bộ đếm sai nằm trên chip nên tháo thẻ không cấp lại lượt. Khi quên PIN mà chip còn đọc được, quản trị đặt PIN mới bằng bản bọc phục hồi, giữ cùng master key và dữ liệu; hệ thống không tìm lại PIN cũ.”

Khóa quản trị của vòng đời và khóa do hết lượt OwnerPIN là hai trạng thái khác nhau. Nút **Mở khóa** vòng đời không thay cho **Đặt lại PIN** khi đã hết ba lượt thử. Không thử sai khóa quản trị; applet có bộ đếm riêng cho khóa này.

## 13. Các nhánh quản trị còn lại

Thực hiện trên thẻ demo sau khi hoàn tất phần chính, hoặc chỉ trình bày nếu thiếu thẻ dự phòng.

| Nhánh | Trình tự và điều cần chứng minh |
|---|---|
| Khóa/mở khóa chip | Khóa đúng thẻ, thử dùng bị chặn, mở khóa và xác minh lại. ID/số dư vẫn giữ |
| Kiểm tra toàn vẹn registry | Mở chi tiết quản trị để giải thích HMAC bản ghi cấp phát; không gọi đây là proof RSA của chip |
| Thu hồi/khôi phục | Hoàn tất lượt thuê mở trước; thu hồi đúng chip, kiểm tra bị từ chối, khôi phục khi chưa có thẻ thay thế còn hiệu lực |
| Ẩn/hiện trong lưu trữ | Thẻ đã thu hồi có thể ẩn khỏi danh sách rồi xem/khôi phục danh sách đã ẩn. Lịch sử không bị xóa |
| Báo mất/hỏng | Khi không có chip đọc được, admin chỉ đổi quyền chấp nhận ở server. Thẻ không tự bị ghi REVOKED từ xa |
| Cấp thẻ thay thế | Cần thẻ trắng khác và ID/khóa mới. Không tự chuyển số dư snapshot hoặc đơn ZaloPay chờ của thẻ mất |
| Mô phỏng thời gian | Giải thích +1/+3/+10 giờ ảnh hưởng phí. Reset tủ hủy lượt mở, khôi phục cỡ/giá/offset, giữ lịch sử và không hoàn tiền; không phải reset ví/applet |

Không dùng **Đặt lại trạng thái tủ** để giải quyết một giao dịch tiền chưa rõ kết quả; hệ thống có thể chặn reset khi còn trạng thái chờ đối soát. Nếu đã cấp thẻ thay thế còn hiệu lực cho hồ sơ, không trình bày rằng luôn khôi phục được thẻ cũ song song.

## 14. Giải thích AES, RSA và vai trò host khi được hỏi

| Câu hỏi | Cách trả lời gắn với project |
|---|---|
| Host là gì? | Backend trên PC điều khiển phiên PC/SC, gửi APDU, kiểm tra registry/RSA và điều phối nghiệp vụ |
| Thẻ có phải trung tâm không? | Có, thẻ quyết định PIN, hồ sơ được bảo vệ và ví. Backend/DB/app hỗ trợ điều phối, lịch sử và hiển thị |
| AES ở đâu? | Applet sinh master key ngẫu nhiên, mã hóa record hồ sơ/ảnh/ví bằng AES-CBC và kiểm tra HMAC |
| PIN liên quan khóa thế nào? | PBKDF2-HMAC-SHA256 với salt dẫn xuất KEK bọc master key; đổi PIN bọc lại master key, không mã hóa lại toàn bộ ảnh |
| Private/public gửi gì? | Khóa riêng RSA ở chip; host lưu public key đã ghim lúc cấp. Nonce đi tới chip, chữ ký đi về host |
| Có biết thẻ do mình cấp không? | Tra liên kết phát hành rồi kiểm tra chữ ký bằng public key ghim; không tin chỉ vì chuỗi ID bắt đầu bằng KIOSK |
| Khi nào RSA? | Lúc nhận diện kết nối và proof gắn thao tác/số tiền khi nạp hoặc thanh toán |
| Sao phải giữ database? | Cần registry, public key ghim, quản lý thẻ, tài khoản, reservation và lịch sử; mất DB không tự tái lập niềm tin chỉ bằng đọc public key từ thẻ |
| Có mã hóa toàn đường APDU không? | Bản hiện tại bảo vệ lưu trữ và xác thực thẻ; chưa triển khai secure messaging/xác thực terminal hai chiều |
| Một hay nhiều applet? | Một applet/AID, bảy lớp Java bên trong; không có bảy applet gọi nhau |

Không minh họa bảo mật bằng cách in master key, PIN cá nhân hoặc khóa riêng ra màn hình. Có thể chỉ rõ lớp nguồn, cấu trúc proof và log đã che dữ liệu nhạy cảm.

## 15. Bằng chứng nên lưu sau demo

Lưu ảnh hoặc video theo thứ tự: chẩn đoán v5 → cấp phát/chờ đổi PIN → ACTIVE → sửa thông tin/ảnh → nạp/trả → thuê/trả → Android → ZaloPay PAID/WAITING → CREDITED → khóa PIN → phục hồi. Che dữ liệu đăng nhập/PIN khi chia sẻ.

Ghi ID thẻ và mã đơn của buổi demo. Trong admin đối chiếu snapshot, thời gian đồng bộ, revision, biến động trước/sau và trạng thái thao tác. Nếu xem DB, chỉ SELECT các cột cần cho minh chứng, tránh `SELECT *` từ registry có thông tin quản trị.

Ví dụ truy vấn chỉ đọc, thay ID bằng thẻ vừa cấp thật:

```sql
SELECT card_id, lifecycle_status, pin_change_required,
       balance, card_revision, last_synced_at
FROM card_accounts WHERE card_id = '<ID_THẺ_DEMO>';

SELECT operation_type, status, amount, before_balance, after_balance,
       before_revision, after_revision, created_at
FROM card_operations WHERE card_id = '<ID_THẺ_DEMO>'
ORDER BY created_at DESC;

SELECT id, amount, payment_status, credit_status, paid_at, credited_at
FROM payment_orders WHERE card_id = '<ID_THẺ_DEMO>'
ORDER BY created_at DESC;
```

Nếu một bước chưa thực hiện được, ghi đúng điểm dừng. Kết quả build CAP, JUnit hoặc ảnh giao diện không thay cho bằng chứng chạy xuyên suốt qua JCVM/thẻ, cổng thanh toán và chip.

## 16. Xử lý nhanh khi có lỗi

| Hiện tượng | Kiểm tra theo thứ tự |
|---|---|
| Không mở được web | Terminal backend còn chạy không; cổng 7816; PostgreSQL; lỗi startup/migration |
| Web vẫn là giao diện cũ | Build lại FE, đóng gói lại JAR, chạy JAR mới, rồi tải lại trình duyệt |
| App không gọi được API | Base URL, đúng cổng, ADB reverse/LAN, firewall, debug HTTP hoặc release HTTPS; localhost của điện thoại không tự trỏ về PC |
| Không có reader | Driver ảo, Enable PC/SC trong JCIDE, JCVM đang chạy; làm mới danh sách |
| Có reader nhưng không có thẻ | Trạng thái JCVM/thẻ ảo, thẻ đã insert chưa; reader thứ hai không mặc nhiên là thẻ thứ hai đã nạp applet |
| SELECT lỗi `6A82` | Kiểm tra applet đã cài và AID instance đúng; không nhầm package AID với applet AID |
| Cấp KIOSK không được | Đọc protocol v5, đúng bảy source, đúng CAP/instance; hồ sơ phải có tài khoản và không có thẻ hiệu lực khác |
| Đọc ví/hồ sơ bị chặn | Còn yêu cầu đổi PIN, thẻ không ACTIVE, thiếu quyền phiên hoặc hết lượt; đọc lỗi theo ngữ cảnh, không gọi tất cả là sai PIN |
| PIN `6983` | Hết lượt; dùng phục hồi quản trị trên đúng chip, không cố đăng nhập lại hoặc tháo thẻ để reset |
| Timeout APDU | JCVM đang pause ở breakpoint, chương trình khác đang giữ reader, hoặc kết nối bị gián đoạn |
| ZaloPay chưa cấu hình | Dùng cách B, kiểm tra profile sandbox và URL callback; chạy JAR thường không tự tạo tunnel |
| Trả online xong chưa tăng ví | Kiểm tra PAID, mang đúng chip nhận tại kiosk; đây là hai bước riêng |
| UNKNOWN/REVIEW | Dừng thử lại lệnh tiền; giữ thẻ và đối soát nhật ký/revision trước |
| Sai phí so với ví dụ | Kiểm tra giá đã chốt của lượt, số phút thực tế và độ lệch mô phỏng; không sửa tiền cho khớp bài nói |

## 17. Kết thúc buổi demo

1. Hoàn tất các lượt thuê và xử lý rõ các đơn đang nhận; giữ hồ sơ đối soát nếu kết quả chưa rõ.
2. Kết thúc xác minh tại kiosk, ngắt reader; đăng xuất Android và admin.
3. Lưu ảnh/video và các mã liên quan. Giữ database và trạng thái thẻ/JCVM nếu còn dùng lại.
4. Với sandbox, chỉ Ctrl+C dừng script sau khi hoàn tất phần thanh toán/nhận tiền dự kiến. Với cách A, dừng đúng terminal backend.
5. Không xóa database, reservation hoặc cài lại applet chỉ để làm màn hình về trạng thái ban đầu. Chuẩn bị hồ sơ/thẻ thử nghiệm mới cho lần cấp mới kế tiếp.

Lời kết: “Luồng demo thể hiện quyền quyết định dữ liệu ở chip, từ cấp phát và PIN đến giao dịch ví; backend giữ nghiệp vụ và đối soát, còn web và Android giúp người dùng thao tác. Các nội dung phần cứng, kênh truyền và thanh toán chưa nghiệm thu được ghi đúng phạm vi, không suy ra từ ảnh hoặc số đo mô phỏng.”
