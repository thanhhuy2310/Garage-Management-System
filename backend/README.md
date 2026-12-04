# Backend

Lịch kỹ thuật viên hỗ trợ hai ca chuẩn từ migration V019: Ca sáng 08:00–12:00 và Ca chiều 13:00–19:00. API trả về danh mục ca đang hoạt động và từ chối lịch có ca trùng hoặc nhiều hơn hai ca trong một ngày. Quản lý có thể xếp một hoặc cả hai ca; giờ của hai ca chuẩn không được tạo/sửa qua API.

Spring Boot 3.5, Java 21 và SQL Server. Hibernate chỉ ánh xạ schema (`ddl-auto=none`); cấu trúc database do `database/Script.sql` và chuỗi migration quản lý.

## Chạy trên Windows

1. Tạo/cập nhật database bằng `database/Update-GarageDatabase.ps1`; xem [thứ tự 23 bước](database/migrations/README.md).
2. Sao chép `.env.example` thành `.env`, điền SQL Server và `JWT_SECRET`.
3. Nếu database sạch, bật nhóm `BOOTSTRAP_ADMIN_*` đúng một lần để tạo quản trị viên đầu tiên.
4. Chạy:

```powershell
.\run-dev.ps1
```

API mặc định: `http://localhost:8080/api`; health check: `/api/health`; Swagger: `/swagger-ui/index.html`.

## Phân hệ API

- `/api/auth`, `/api/accounts`: đăng ký, đăng nhập, đăng xuất, đổi/quên mật khẩu, thu hồi phiên và tài khoản nhân viên.
- `/api/customers`, `/api/vehicles`, `/api/appointments`, `/api/receptions`: khách hàng, xe, lịch hẹn và tiếp nhận.
- `/api/repair-orders`, `/api/technicians`, `/api/quotations`: phiếu sửa chữa, phân công/lịch kỹ thuật viên, tiến độ và báo giá có phiên bản.
- `/api/spare-parts`, `/api/inventory`, `/api/warehouse`: phụ tùng, nhập, xác nhận xuất, thực dùng, hoàn trả, kiểm kê và biến động tồn.
- `/api/invoices`, `/api/bank-accounts`, `/api/insurance`: hóa đơn, thanh toán, tài khoản nhận tiền và hồ sơ bảo hiểm.
- `/api/customers/me/*`: hồ sơ, xe, lịch hẹn, báo giá, tiến độ, lịch sử, hóa đơn, thống kê và thông báo của chính khách hàng trong JWT.
- `/api/maintenance-reminders`, `/api/reports`: nhắc bảo dưỡng và báo cáo quản trị.

Các controller dùng `@PreAuthorize`; khách hàng không truyền `customerId` để đọc dữ liệu cá nhân. Web/Mobile không truy cập SQL trực tiếp.

## Database

`Script.sql` trên `main` là schema-only. Bản cũ `QuanLyGaraOTo.sql` trên `integration` có cùng schema nền nhưng còn 277 dòng dữ liệu mẫu và truy vấn trình diễn; bản nộp đã đổi tên và loại dữ liệu đó để không tạo tài khoản/mật khẩu mẫu.

Không sửa migration đã áp dụng vì `GarageSchemaHistory` kiểm tra hash. `Update-GarageDatabase.ps1` chấp nhận tên lịch sử `QuanLyGaraOTo.sql` tại bước nền để database cũ tiếp tục nâng cấp sau khi file đổi tên.

## Kiểm thử

```powershell
.\mvnw.cmd -B test
```

Integration test SQL Server có hậu tố `SqlServerIT`, yêu cầu `RUN_SQLSERVER_IT=true` cùng `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, và chỉ được trỏ tới database kiểm chứng cô lập. Không ghi nhận các test đó là đạt nếu chưa thực sự chạy.

Xem hướng dẫn đầy đủ tại [`../README.md`](../README.md).
