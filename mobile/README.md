# Mobile

Đây là ứng dụng Flutter dành cho khách hàng của gara.

Các màn hình hiện có gồm đăng nhập, xe của tôi, đặt lịch, lịch hẹn, báo giá, tiến độ sửa chữa, lịch sử, thông báo và hồ sơ cá nhân.

## Cách chạy

Khởi động Android Emulator rồi chạy:

```powershell
flutter pub get --enforce-lockfile
flutter run
```

Android Emulator sẽ gọi backend tại `http://10.0.2.2:8080/api`.

Nếu dùng điện thoại thật, thay IP dưới đây bằng IP của máy tính đang chạy backend:

```powershell
flutter run --dart-define=API_BASE_URL=http://192.168.1.10:8080/api
```

Điện thoại và máy tính phải dùng cùng mạng Wi-Fi.

## Kiểm tra code

```powershell
flutter analyze
flutter test
```

Trạng thái kết nối backend:

- Production app khởi tạo `ApiAuthService`, `ApiHomeService`, `ApiVehicleService`, `ApiAppointmentService`, `ApiQuotationService`, `ApiRepairService`, `ApiNotificationService`, `ApiProfileService` và `ApiHistoryService`.
- Đăng nhập, hồ sơ, xe, lịch hẹn, báo giá, tiến độ, lịch sử, hóa đơn, thống kê, thông báo và đổi/quên mật khẩu đều gọi API thật bằng JWT của phiên hiện tại.
- Các fake service chỉ nằm trong `test/support`; không có fallback sang dữ liệu giả khi API lỗi hoặc mất phiên.
- Địa chỉ backend lấy từ `API_BASE_URL`, mặc định `http://10.0.2.2:8080/api` cho Android Emulator.

Xem hướng dẫn chạy toàn bộ project tại [`../README.md`](../README.md).
