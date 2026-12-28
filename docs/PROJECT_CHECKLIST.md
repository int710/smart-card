# Checklist nghiệm thu Smart Locker

- [ ] Cấp hồ sơ/tài khoản, đổi mật khẩu tạm và reset mật khẩu.
- [ ] Bắt buộc đổi PIN mặc định, xác minh khi kết nối, thanh toán, nạp và lấy đồ.
- [ ] Phiên tự kết thúc sau 120 giây không thao tác.
- [ ] CRUD hồ sơ; thu hồi hết thẻ trước khi xóa.
- [ ] Thuê/trả đúng tủ và đúng chủ thẻ; đối chiếu tiền và nhật ký.
- [ ] Android → SePay Sandbox → xác nhận PAID → nhận vào chip bằng PIN → CREDITED.
- [ ] Thử nhận lặp, sai thẻ, sai PIN, mất mạng và rút thẻ khi ghi; REVIEW không được nạp bù.
- [ ] Backup/restore PostgreSQL, bảo toàn migration và khóa thẻ.
- [ ] Trước tiền thật: triển khai và nghiệm thu môi trường chính thức, giám sát, đối soát và hoàn tiền. Hiện chỉ hỗ trợ Sandbox.

Các ô là kịch bản cần nghiệm thu tại môi trường đích, không đại diện kết quả test đã chạy. Xem [báo cáo](PROJECT_REPORT.md) và [SePay Sandbox](SEPAY_SANDBOX.md).
