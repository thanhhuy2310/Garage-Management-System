# Bộ dữ liệu trình bày gara

Chỉ chạy trên database riêng dùng để trình bày, không chạy trên dữ liệu khách hàng thật.
Script Python dùng API có sẵn và tài khoản ADMIN/MANAGER hợp lệ. Không sửa schema, không reset, không ghi đè dữ liệu cũ, không tự chạy lúc Render deploy.

## Chạy trên máy Windows

Từ thư mục gốc repository, dùng Python 3.9+:

```powershell
py -3 backend/database/demo/seed_presentation.py --url http://localhost:8080
```

Nếu Render đang kết nối database riêng dành cho trình bày:

```powershell
py -3 backend/database/demo/seed_presentation.py --url https://garage-management-demo.onrender.com --allow-remote-demo
```

Nhập SEED DEMO để xác nhận, sau đó nhập tài khoản quản lý, quản trị viên và mật khẩu mới cho các tài khoản mẫu. Không ghi các mật khẩu vào GitHub. Script cần kho và ca làm đã tồn tại. Mỗi lần chạy sinh batch mới, không chạy lại tùy tiện khi bị lỗi giữa chừng. Các API đã thành công trước lỗi vẫn giữ dữ liệu.

## Dữ liệu dự kiến

- Nguyễn Minh Hạnh, 5 xe Toyota Vios, Honda City, Hyundai Accent, Mazda CX-5, Kia Seltos.
- 3 kỹ thuật viên (hai người được xếp ca, một người chưa xếp), một cố vấn dịch vụ, một nhân viên kho; sử dụng tài khoản quản trị/quản lý hiện có.
- 3 dịch vụ, 2 phụ tùng, phiếu nhập kho và kiểm kê.
- Vios: lịch hẹn ngày mai, lịch nhắc bảo dưỡng.
- City: phiếu sửa chữa, báo giá chờ xác nhận.
- Accent: hồ sơ bảo hiểm Minh Việt, hợp đồng, giám định, chứng từ PDF mẫu, báo giá 3.200.000 đ; bảo hiểm duyệt 2.700.000 đ, khách chịu 500.000 đ.
- CX-5: báo giá đã duyệt; dự kiến sửa chữa, xuất 2 lọc dầu, dùng 1, trả 1, hóa đơn 400.000 đ, lịch nhắc đến hạn.
- Seltos: phiếu tiếp nhận để lập phiếu sửa chữa trong buổi trình bày.

Nếu đang ngoài ca, script để hai phiếu đã duyệt sẵn sàng phân công, không bỏ qua điều kiện ca làm. Nếu đang trong ca thì tạo thêm lịch sử sửa chữa, hóa đơn và công nợ bảo hiểm thông qua API.

Mặc định không ghi nhận tiền đã thu. **Chỉ khi chắc chắn database là dữ liệu trình bày riêng** có thể thêm cờ `--simulated-payments` để tạo khoản thu giả lập và đóng hồ sơ bảo hiểm. Khoản thu này sẽ xuất hiện trên báo cáo doanh thu của database mẫu. Không dùng chứng từ PDF mẫu cho bất kỳ giao dịch thật nào.

Sau khi chạy, ghi lại batch, username và biển số do terminal in ra. Các tên người và công ty là dữ liệu giả lập. Không gửi email/SMS cho người thật. Lịch nhắc chỉ được tạo thông báo khi cơ chế scheduler của backend chạy.

## Trạng thái xác minh

Đã đối chiếu endpoint/payload với mã nguồn và các bài kiểm thử có sẵn. Chưa chạy script trực tiếp với API/SQL Server thật. Không coi việc commit/push hoặc Render deploy là đã tạo dữ liệu thành công.
