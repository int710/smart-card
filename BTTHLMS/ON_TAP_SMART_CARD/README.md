# Ôn tập Thẻ thông minh

Mở **index.html** bằng Chrome hoặc Edge để học ngay. Không cần cài Node, Maven hay chạy backend. Giữ nguyên các file và thư mục đi kèm để trích dẫn PDF hoạt động.

Nếu muốn mở qua địa chỉ web ổn định, tại thư mục này chạy:

```powershell
python -m http.server 8765 --bind 127.0.0.1
```

Sau đó mở **http://127.0.0.1:8765/**. Dừng server bằng Ctrl+C. Địa chỉ này chỉ dùng trên chính máy đang chạy. Nếu cổng đã được dùng bởi bản đang chạy thì mở địa chỉ trên; nếu là dịch vụ khác, chọn cổng khác.

## Cách ôn

1. Chọn bài → chọn tất cả hoặc một mức độ → Bắt đầu ôn bài.
2. Chọn phương án → Kiểm tra đáp án → đọc giải thích của cả bốn phương án và nguồn.
3. Bấm liên kết PDF để xem đúng trang. Trang được tính cả bìa; nếu trình đọc không tự chuyển trang thì nhập số trang đã ghi.
4. Sau khi ôn từng bài, vào Bài tổng hợp, chọn 20/40/60/120 câu. Có thể đổi đáp án trước khi nộp. Giải thích chỉ hiện sau khi nộp.
5. Xem kết quả theo bài; ôn lại câu sai và bỏ trống. Mục Câu cần ôn lại tập hợp các câu sai ở lần chấm gần nhất.

Tiến độ tự lưu trong trình duyệt, gồm lượt đang làm, thứ tự lựa chọn và tối đa 10 kết quả gần đây. Mở bằng file và mở qua localhost là hai nơi lưu khác nhau. Dùng một cách mở cố định. Nếu trình duyệt chặn lưu, web vẫn làm bài được trong phiên hiện tại và có thông báo. Không có đồng bộ tài khoản.

## Nội dung

- 120 câu / 12 nhóm: 4 lý thuyết, 6 thực hành, APDU mở rộng, đọc hiểu đề điều kiện.
- Mỗi nhóm: 3 câu dễ về cốt lõi, 3 câu vừa về hiểu và phân biệt, 4 câu khó về vận dụng/ví dụ.
- Nguồn: 14 PDF người dùng cung cấp, tổng 197 trang; không dùng nguồn Internet để viết câu hỏi.
- Mỗi câu có lý do cho từng phương án, tên file, số trang và trích văn bản hoặc ảnh sơ đồ gốc. Câu suy luận có ghi rõ tình huống/giả thiết.
- Tổng hợp lấy luân phiên các nhóm, chênh lệch số câu giữa hai nhóm không quá một; vị trí phương án được trộn mỗi lượt.

Các giá trị minh họa, thuật toán và phiên bản trong giáo trình được hỏi trong ngữ cảnh tài liệu. Ngân hàng dùng ôn nội dung học, không phải đề thi chính thức hay hướng dẫn chọn công nghệ cho sản phẩm mới.

## Các file chính

- `index.html`, `style.css`, `app.js`: giao diện và luồng học.
- `core.js`: trộn câu, tạo phiên, tính điểm, lưu thống kê câu đã chấm.
- `bank.js`: ngân hàng sinh từ nội dung được biên soạn trong `tools/questions.py`.
- `tai-lieu/`: 14 PDF nguyên bản; SHA-256 được ghi trong ngân hàng để kiểm tra bản sao.
- `figures/`: ảnh trang PDF dùng cho những câu dẫn nguồn sơ đồ.
- `tools/build_bank.py`: đối chiếu đoạn trích, đóng gói tài liệu và sinh ngân hàng.
- `tools/source-audit.json`: số câu, nguồn và kết quả kiểm tra vị trí trích dẫn.
- `REPORT.md`: bàn giao và phạm vi kiểm thử.

## Dành cho người sửa nội dung

Chỉ cần Python + PyMuPDF khi dựng lại ngân hàng; người làm trắc nghiệm không cần chúng. Cài PyMuPDF trong môi trường Python của bạn nếu chưa có, rồi chạy từ thư mục web:

```powershell
python tools/build_bank.py
node tools/test.cjs
```

Mặc định đọc PDF đã đóng gói trong `tai-lieu`. Muốn đọc bộ PDF gốc khác:

```powershell
python tools/build_bank.py --source "C:\Users\Admin\Desktop\SmartCard\BTTHLMS"
```

Sửa câu hỏi trong `tools/questions.py`, không sửa trực tiếp bản sinh `bank.js`. Trích văn bản phải có đoạn neo tồn tại đúng trang; câu dẫn sơ đồ dùng ảnh trang và nhãn “Diễn giải sơ đồ”. Script từ chối dựng ngân hàng nếu sai vị trí đoạn neo, thiếu bài, sai số câu/mức độ hoặc bỏ sót nguồn. Kiểm tra tự động vị trí trích dẫn không thay thế việc đọc hiểu và duyệt nội dung câu hỏi.

Kiểm thử luồng giao diện dùng jsdom (phụ thuộc dành cho phát triển):

```powershell
node tools/test-dom.cjs "..\..\frontend\node_modules\jsdom"
```

Có thể truyền đường dẫn module jsdom khác nếu cấu trúc project thay đổi. Web chạy bình thường mà không cần jsdom.
