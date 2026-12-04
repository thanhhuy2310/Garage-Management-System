# Garage Management System

Lịch kỹ thuật viên có hai ca chuẩn: Ca sáng 08:00–12:00 và Ca chiều 13:00–19:00. Ca chiều bao phủ giờ tiếp nhận 08:00–18:30 và phần 17:00–19:00 trước đây được cấu hình thành ca tối; khi nâng cấp, lịch ca tối cũ được chuyển sang ca chiều. Mỗi ngày nhân viên có thể được xếp một hoặc cả hai ca, theo lịch nghiệp vụ hiện tại.

Hệ thống quản lý gara ô tô gồm Spring Boot API, React Web, Flutter Mobile và SQL Server. Các phân hệ: tài khoản/phân quyền, khách hàng, xe, lịch hẹn, tiếp nhận, sửa chữa, báo giá, kỹ thuật viên, kho phụ tùng, hóa đơn, thanh toán, bảo hiểm, thông báo, nhắc bảo dưỡng và báo cáo. Luồng chạy của Web và Mobile dùng API thật; dữ liệu giả chỉ còn trong thư mục test.

## 1. Yêu cầu trên Windows

- Git.
- JDK 21 (`java -version`).
- SQL Server 2019+ hoặc SQL Server Express; bật Windows Authentication cho tài khoản cài đặt.
- Node.js 22 và npm 11 (`node -v`, `npm -v`).
- Flutter 3.47.1 hoặc bản stable tương thích Dart 3.13 (`flutter doctor`).
- Android Studio/Android Emulator nếu chạy Mobile.

Không cần cài Maven riêng vì Backend có Maven Wrapper.

## 2. Lấy mã nguồn

```powershell
git clone https://github.com/thanhhuy2310/Garage-Management-System.git
cd Garage-Management-System
git checkout main
```

## 3. Tạo database mới

Mở PowerShell bằng tài khoản có quyền tạo database, sau đó chạy:

```powershell
cd backend\database
.\Update-GarageDatabase.ps1 `
  -Database QuanLyGaraOTo `
  -Server ".\SQLEXPRESS" `
  -Create `
  -TrustServerCertificate
cd ..\..
```

Nếu SQL Server là default instance, đổi `-Server ".\SQLEXPRESS"` thành `-Server "localhost"`. Trình cập nhật áp dụng `Script.sql`, 21 migration và bản vá thủ tục theo thứ tự cố định. Không chạy lại `Script.sql` trên database đã có dữ liệu; xem [thứ tự và quy tắc migration](backend/database/migrations/README.md).

Để cập nhật database đã được theo dõi mà không tạo mới:

```powershell
cd backend\database
.\Update-GarageDatabase.ps1 -Database QuanLyGaraOTo -Server ".\SQLEXPRESS" -TrustServerCertificate
```

Với database cũ chưa có `GarageSchemaHistory`, phải kiểm tra bước cuối đã áp dụng rồi mới dùng `-BaselineThrough`. Không đoán hoặc chạy baseline trên database thật.

## 4. Cấu hình và tạo quản trị viên đầu tiên

```powershell
Copy-Item backend\.env.example backend\.env
notepad backend\.env
```

Điền `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` và `JWT_SECRET` tối thiểu 32 ký tự. Với SQL Express, ví dụ JDBC URL:

```text
jdbc:sqlserver://localhost;instanceName=SQLEXPRESS;databaseName=QuanLyGaraOTo;encrypt=true;trustServerCertificate=true
```

Database sạch không chứa tài khoản mặc định. Trong lần chạy đầu, đặt các biến sau trong `backend/.env`:

```text
BOOTSTRAP_ADMIN_ENABLED=true
BOOTSTRAP_ADMIN_USERNAME=<ten-dang-nhap-tu-chon>
BOOTSTRAP_ADMIN_PASSWORD=<mat-khau-manh-tu-12-ky-tu>
BOOTSTRAP_ADMIN_FULL_NAME=<ho-ten-quan-tri-vien>
BOOTSTRAP_ADMIN_EMAIL=<email>
```

Khởi động Backend một lần, đăng nhập kiểm tra, sau đó đổi `BOOTSTRAP_ADMIN_ENABLED=false` và xóa `BOOTSTRAP_ADMIN_PASSWORD` khỏi `.env`. Quản trị viên tạo tài khoản nhân viên; khách hàng tự đăng ký trên Web.

SMTP là tùy chọn nhưng cần cho quên mật khẩu. Điền `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD`, `SMTP_FROM` trong `.env`. Không commit file `.env`.

## 5. Chạy hệ thống

Backend:

```powershell
cd backend
.\run-dev.ps1
```

Kiểm tra `http://localhost:8080/api/health` và Swagger tại `http://localhost:8080/swagger-ui/index.html`.

Web (terminal khác):

```powershell
cd frontend
Copy-Item .env.example .env.local
npm ci
npm run dev
```

Mở `http://localhost:5173`. Khi `VITE_API_URL` để trống, Vite chuyển tiếp `/api` đến `GARAGE_API_TARGET` (mặc định `http://localhost:8080`).

Mobile (terminal khác):

```powershell
cd mobile
flutter pub get --enforce-lockfile
flutter run
```

Android Emulator dùng mặc định `http://10.0.2.2:8080/api`. Với điện thoại thật, máy tính và điện thoại phải cùng mạng:

```powershell
flutter run --dart-define=API_BASE_URL=http://<IP-MAY-TINH>:8080/api
```

## 6. Kiểm tra trước khi chấm

```powershell
cd backend
.\mvnw.cmd -B test

cd ..\frontend
npm ci
npx --no-install tsc --noEmit
npm run build

cd ..\mobile
flutter pub get --enforce-lockfile
flutter analyze --no-pub
flutter test --no-pub
```

Test tích hợp SQL Server được khóa bằng `RUN_SQLSERVER_IT=true` và chỉ chạy với database cô lập theo mẫu `QuanLyGaraOTo_Verify_YYYYMMDD`. GitHub Actions chạy build/test tự động; job SQL cần runner và secrets riêng.

## 7. Cấu trúc nộp

```text
backend/   Spring Boot, script database, migration, test SQL và tài liệu API
frontend/  React/Vite Web
mobile/    Flutter Mobile
docs/      biên bản kiểm tra và hướng dẫn nghiệp vụ bổ sung
.github/   quy trình kiểm tra tự động
```

`backend/database/Script.sql` chỉ chứa schema nền. Không có mật khẩu, tài khoản mẫu hoặc dữ liệu khách hàng trong luồng cài đặt chính thức.
