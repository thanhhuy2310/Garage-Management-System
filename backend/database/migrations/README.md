# Thứ tự cập nhật database

Thư mục này có **22 file migration SQL**. Ngoài ra, quy trình cài đặt còn có file nền `../Script.sql` và bản vá thủ tục `../patches/Repair_Safety_Procedures.sql`, tổng cộng 24 bước. Đây không phải Flyway; các số V002, V003 và V004 bị trùng do hai nhánh phát triển lịch sử nên tuyệt đối không chạy theo thứ tự tên file.

Lệnh được khuyến nghị trên Windows (PowerShell):

```powershell
cd backend\database
.\Update-GarageDatabase.ps1 -Database QuanLyGaraOTo -Server ".\SQLEXPRESS" -Create -TrustServerCertificate
```

Đổi `Server` cho phù hợp (`localhost`, `localhost\SQLEXPRESS` hoặc tên máy chủ SQL). Script dùng Windows Integrated Authentication, từ chối database hệ thống, từ chối ghi đè khi dùng `-Create`, khóa đồng thời và ghi SHA-256 từng bước vào `dbo.GarageSchemaHistory`.

## Thứ tự chính thức

| Bước | File | Nội dung chính |
| ---: | --- | --- |
| 1 | `../Script.sql` | Schema nền, không có tài khoản hay dữ liệu mẫu |
| 2 | `V001__add_customer_status.sql` | Trạng thái khách hàng |
| 3 | `V002__repair_progress_and_payment_requests.sql` | Nhật ký sửa chữa, mã chống ghi nhận thanh toán lặp |
| 4 | `V003__receiving_bank_accounts.sql` | Tài khoản nhận tiền của gara |
| 5 | `V004__service_status.sql` | Trạng thái hoạt động của dịch vụ |
| 6 | `V002__warehouse_actual_used_and_stock_check.sql` | Thực dùng, hoàn trả và kiểm kê phụ tùng |
| 7 | `V003__confirm_usage_row_lock.sql` | Khóa dòng khi xác nhận thực dùng |
| 8 | `../patches/Repair_Safety_Procedures.sql` | Khóa hóa đơn khi ghi nhận thanh toán |
| 9 | `V004__customer_notifications_and_maintenance_reminders.sql` | Thông báo và nhắc bảo dưỡng |
| 10 | `V005__insurance_company_policy.sql` | Công ty và hợp đồng bảo hiểm |
| 11 | `V006__insurance_claim.sql` | Hồ sơ tổn thất và nhật ký |
| 12 | `V007__insurance_owner_names.sql` | Tên chủ xe trên đăng ký và giấy chứng nhận bảo hiểm |
| 13 | `V008__appointment_workflow.sql` | Phiên bản lịch hẹn, khung giờ, lịch sử thao tác |
| 14 | `V009__quotation_workflow.sql` | Phiên bản báo giá, snapshot và đối chiếu phụ tùng |
| 15 | `V010__reception_workflow.sql` | Liên kết lịch hẹn, số km, nhân viên và phiên bản tiếp nhận |
| 16 | `V011__customer_contact_messages.sql` | Lời nhắn từ form liên hệ |
| 17 | `V012__insurance_assessment.sql` | Chứng từ và kết quả giám định bảo hiểm |
| 18 | `V013__insurance_receivables.sql` | Thu, phân bổ và công nợ bảo hiểm |
| 19 | `V014__session_revocations.sql` | Thu hồi phiên đăng nhập |
| 20 | `V015__password_recovery.sql` | Mã và vé khôi phục mật khẩu |
| 21 | `V016__technician_schedule.sql` | Ca làm, lịch làm và giới hạn xe của kỹ thuật viên |
| 22 | `V017__confirmed_stock_issue_and_return.sql` | Xác nhận xuất kho và nhập hoàn trả |
| 23 | `V018__reception_financial_owner.sql` | Lưu khách hàng chịu trách nhiệm tài chính tại lúc tiếp nhận |
| 24 | `V019__two_technician_shifts.sql` | Chuẩn hóa còn hai ca, gộp lịch chiều/tối và chặn ca hoạt động thứ ba |

`Update-GarageDatabase.ps1` là nguồn thứ tự duy nhất. Có thể dùng `-Through <file>` để dừng ở một bước hoặc `-BaselineThrough <file>` để tiếp quản một database cũ đã được kiểm tra thủ công. Không dùng `-BaselineThrough` để bỏ qua việc xác minh schema; script kiểm tra bằng chứng của từng bước trước khi ghi baseline.

## Quy tắc an toàn dữ liệu

- Không chạy lại `Script.sql` trên database đang có dữ liệu.
- Không sửa nội dung migration đã áp dụng; hash trong `GarageSchemaHistory` sẽ phát hiện sai lệch.
- V008–V018 chỉ bổ sung cấu trúc, lịch sử hoặc ràng buộc và không xóa bảng nghiệp vụ. V018 chụp khách hàng chịu trách nhiệm tài chính từ lịch hẹn, hồ sơ bảo hiểm hoặc chủ xe hiện tại để hóa đơn cũ không đổi chủ khi xe được chuyển nhượng.
- V016 từng thêm ba ca mặc định. V019 giữ hai lựa chọn: Ca sáng 08:00–12:00 và Ca chiều 13:00–19:00. Luồng đặt lịch quy định giờ tiếp nhận 08:00–18:30; ca chiều kết thúc 19:00 để bao phủ ca tối cũ 17:00–19:00. Lịch đã xếp ca tối được chuyển sang ca chiều; ca dư được lưu inactive và không xuất hiện trong API.
- V017 đánh dấu trạng thái các dòng kho đã xác nhận trước đó nhưng không trừ tồn lần hai, sau đó chặn procedure cũ để mọi thao tác mới đi qua API có phân quyền.
- Trước khi nâng cấp database thật, sao lưu bằng công cụ SQL Server và chạy trình cập nhật bằng đúng danh tính triển khai.

## Kiểm tra

Các script `../Test_*.sql` kiểm tra từng nghiệp vụ và tự dọn dữ liệu do chính script tạo. Integration test Java chỉ chạy khi đặt `RUN_SQLSERVER_IT=true` và phải trỏ tới database cô lập có tên `QuanLyGaraOTo_Verify_YYYYMMDD`.

Hai migration kho `V002__warehouse_actual_used_and_stock_check.sql` và `V003__confirm_usage_row_lock.sql` giữ nguyên tên lịch sử để không làm mất dấu phiên bản; vì vậy việc chạy qua `Update-GarageDatabase.ps1` là bắt buộc.
