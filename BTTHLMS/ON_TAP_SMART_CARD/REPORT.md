# Bàn giao web ôn tập Smart Card

Ngày hoàn thành: 24/12/2026. Thư mục: `BTTHLMS/ON_TAP_SMART_CARD`.

## Đã làm

- Đọc bộ 14 PDF, 197 trang tại `C:\Users\Admin\Desktop\SmartCard\BTTHLMS`, gồm bốn bài lý thuyết, sáu bài thực hành, slide mật mã bổ trợ, bài tập 2, APDU mở rộng và đề điều kiện. Hai file có tên gần giống “thực hành 6” có nội dung khác nhau và đều được sử dụng.
- Soạn 120 câu, 10 câu mỗi nhóm học; tổng 36 dễ, 36 vừa, 48 khó. Giải thích từng phương án và dẫn nguồn ngay dưới câu.
- Dùng ảnh trang gốc cho sáu câu dẫn sơ đồ kiến trúc/quy trình Java Card. Các trích văn bản còn lại được lấy từ lớp chữ PDF và có thể bị dính chữ như bản gốc.
- Làm trang lộ trình, chọn mức độ, luyện từng bài, bài tổng hợp 20/40/60/120 câu, chấm điểm, xem kết quả theo bài, xem lại và ôn câu sai/bỏ trống.
- Lưu lượt đang làm và tiến độ tại trình duyệt; có thông báo nếu trình duyệt không cho lưu. Không cần backend hoặc tài khoản.
- Đóng gói các PDF nguyên bản để mở đối chiếu, kiểm tra bản sao bằng SHA-256.

## Cách xử lý nội dung dễ nhầm trong PDF

- File `bai4-javacardapis.pdf` có tiêu đề bìa là Bài 3. Web dùng nhãn Lý thuyết 04 theo tên file và ghi chú tại thư viện.
- Thực hành 4 có số môn mặc định ở phần mô tả và một đoạn code không thống nhất. Câu về phản hồi chỉ hỏi đúng kết quả minh họa tại trang 9; không đưa ra khẳng định mọi nhánh code cùng một mặc định.
- Thực hành 2 có một số cách dịch chưa rõ về đối tượng tạm thời. Câu hỏi dùng phần mô tả rõ và ví dụ deselect/reset trang 12; không suy diễn rằng deselect hủy tham chiếu hoặc xóa persistent.
- Đề điều kiện bài 4 dùng cách gọi host/card dễ lẫn với host trên PC. Câu hỏi tập trung vào yêu cầu hai vai trò applet, mã NV ở P1 và lỗi khi không tìm thấy; không gán các mức lương mẫu thành yêu cầu của đề.
- Câu yêu cầu lựa chọn thiết kế có ghi “Vận dụng” hoặc nêu rõ giả thiết. Không coi lựa chọn triển khai là nguyên văn bắt buộc trong đề.

## Kiểm thử

- Dựng ngân hàng: 120/120 câu có nguồn; 14/14 tài liệu được sử dụng; đoạn neo trích dẫn tồn tại đúng trang. Xem `tools/source-audit.json`.
- `node tools/test.cjs`: 8/8 nhóm kiểm tra đạt — cấu trúc ngân hàng, mức độ, PDF và checksum, đảo đáp án, lấy câu tổng hợp cân bằng, chấm điểm, cập nhật tiến độ một lần và khôi phục phiên.
- `tools/test-dom.cjs` bằng jsdom: 13/13 nhóm luồng đạt — chọn mức độ, chấm, khóa câu đã kiểm tra, tải lại, kết thúc có câu bỏ trống, xem lại, danh sách sai, đổi đáp án trước nộp tổng hợp, tính điểm, luyện lại, thư viện và mở file khi bị chặn lưu.
- Kiểm thử DOM duyệt 120/120 câu ở chế độ xem lại, kiểm tra đủ bốn lý do, nguồn và đường dẫn trang; không ghi nhận lỗi JavaScript.
- Thử trực tiếp trên Chrome: tổng quan, chọn bài, chọn đáp án, chấm và hiển thị giải thích; liên kết nguồn mở PDF đúng trang 8/38. Kiểm tra bố cục ở cửa sổ lớn và hẹp khoảng 680 px. Có CSS cho màn hình điện thoại; chưa thử trực tiếp trên thiết bị điện thoại.

## Mở và sử dụng

Mở `index.html` trực tiếp hoặc chạy `python -m http.server 8765 --bind 127.0.0.1` tại thư mục web, rồi truy cập `http://127.0.0.1:8765/`. Hướng dẫn chi tiết trong `README.md`.

Không khẳng định ngân hàng bao phủ mọi chi tiết có thể ra thi. Phân loại khó/dễ phục vụ lộ trình ôn; các kiểm tra nguồn tự động xác nhận đúng file/trang/đoạn chữ, không phải chứng nhận tính đúng tuyệt đối của mọi diễn giải. Liên kết PDF có `#page=N`; trình xem trên một số máy có thể yêu cầu nhập số trang thủ công.
