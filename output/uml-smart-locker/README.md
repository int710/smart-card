# Sơ đồ phân tích thiết kế Smart Locker

Bộ 17 sơ đồ UML đi kèm báo cáo SmartLocker_BaoCao_40Trang_UML.docx (40 trang).

Mỗi sơ đồ có nguồn UTF-8 .puml, ảnh vector .svg và ảnh .png 180 dpi. Giữ style.iuml cùng thư mục khi chỉnh sửa. Báo cáo chèn PNG; SVG phù hợp phóng lớn hoặc làm slide.

| Nguồn | Hình trong báo cáo | Trang |
|---|---|---|
| [01-usecase-overview.puml](01-usecase-overview.puml) | Hình 2.1 Use case tổng quát và các tác nhân bên ngoài | 7 |
| [02-component.puml](02-component.puml) | Hình 2.2 Component của web Android backend cơ sở dữ liệu và applet | 8 |
| [03-usecase-admin.puml](03-usecase-admin.puml) | Hình 2.3 Use case quản trị và xác thực thao tác trên chip | 9 |
| [04-state-card.puml](04-state-card.puml) | Hình 2.4 State machine vòng đời thẻ và yêu cầu đổi PIN | 10 |
| [05-activity-issue.puml](05-activity-issue.puml) | Hình 2.5 Activity cấp phát và tiếp tục phiên cá thể hóa | 11 |
| [06-activity-pin.puml](06-activity-pin.puml) | Hình 2.6 Activity xác minh PIN và xử lý hết lượt thử | 14 |
| [07-sequence-card-auth.puml](07-sequence-card-auth.puml) | Hình 2.8 Sequence nhận diện thẻ bằng challenge và chữ ký RSA | 19 |
| [08-sequence-wallet.puml](08-sequence-wallet.puml) | Hình 2.9 Sequence giao dịch ví và xử lý kết quả chưa rõ | 20 |
| [09-sequence-recovery.puml](09-sequence-recovery.puml) | Hình 2.10 Sequence phục hồi PIN bằng quyền quản trị | 21 |
| [10-class-domain.puml](10-class-domain.puml) | Hình 2.12 Class diagram miền nghiệp vụ và quan hệ dữ liệu | 23 |
| [11-activity-rental.puml](11-activity-rental.puml) | Hình 2.13 Activity thuê trả tủ và thanh toán phần phí còn lại | 24 |
| [12-sequence-zalopay.puml](12-sequence-zalopay.puml) | Hình 2.14 Sequence tạo đơn và nhận callback sandbox | 25 |
| [17-sequence-claim.puml](17-sequence-claim.puml) | Hình 2.15 Sequence nhận tiền vào chip tại kiosk | 25 |
| [16-deployment.puml](16-deployment.puml) | Hình 3.1 Deployment các artifact tại trạm và trên điện thoại | 26 |
| [13-class-applet.puml](13-class-applet.puml) | Hình 3.2 Class diagram bảy lớp bên trong applet | 27 |
| [14-usecase-kiosk.puml](14-usecase-kiosk.puml) | Hình 3.3 Use case kiosk và các bước xác minh bắt buộc | 31 |
| [15-usecase-android.puml](15-usecase-android.puml) | Hình 3.4 Use case Android và cổng thanh toán bên ngoài | 33 |

## Quy ước và phạm vi

Actor nằm ngoài biên hệ thống. Applet là thành phần bên trong. Include là hành vi bắt buộc, extend đi từ hành vi bổ sung đến use case cơ sở. Đăng nhập có thể là tiền điều kiện, không phải bước lặp lại trong mọi use case. Các hộp ref của sequence dẫn tới tương tác đã phân tích, không đại diện một APDU riêng.

Class miền nghiệp vụ là mô hình khái niệm rút gọn, không phải toàn bộ schema SQL. Class applet thể hiện bảy lớp của một applet/AID. Deployment trình bày cấu hình triển khai và môi trường mô phỏng, không khẳng định đã nghiệm thu thẻ hoặc khóa vật lý.

PIN khóa sau ba lần sai, không tự phục hồi qua rút cắm. PAID thuộc thanh toán cổng; CREDITED thuộc ghi chip. UNKNOWN/REVIEW cần đối soát. RSA xác thực thẻ với host, chưa phải xác thực hai chiều hay secure messaging.

Hai hình minh họa khóa AES và bank dữ liệu có trong báo cáo không được tính vào 17 sơ đồ UML.

## Sinh lại ảnh

Đã xuất bằng PlantUML 1.2025.10. Graphviz 2.44.1 có sẵn trong môi trường sinh; sơ đồ 04 dùng Graphviz, các sơ đồ cấu trúc khác dùng Smetana theo pragma. Sequence và activity dùng bộ dựng tương ứng của PlantUML. Mở terminal tại thư mục này, thay đường dẫn plantuml.jar theo máy:

```powershell
java -jar plantuml.jar -charset UTF-8 -tsvg "*.puml"
java -jar plantuml.jar -charset UTF-8 -Sdpi=180 -tpng "*.puml"
```

Đối chiếu lại mã nguồn khi thay đổi chính sách PIN, vòng đời, APDU, luồng ví hoặc API thanh toán; không sửa riêng hình rồi coi đó là chức năng đã triển khai.
