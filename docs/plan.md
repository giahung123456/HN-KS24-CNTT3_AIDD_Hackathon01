# Kế hoạch thực hiện TutorHub Sessions

## Bước 1 – Khởi tạo Git nền và tài liệu chuẩn bị
- **Công việc:**
  - Khởi tạo Git tại `starter-kit/`, commit nguyên bản starter-kit (đảm bảo không track `.env`, `build/`, `.gradle/`, `node_modules/`).
  - Viết `docs/conventions.md`, `docs/spec.md`, `docs/plan.md`.
- **Cách kiểm chứng:** `git log --oneline` có commit đầu là starter-kit nguyên bản; `git status` không có tệp rác hay `.env`.

## Bước 2 – Mục 4.1 (Backend: Sắp xếp danh sách, lọc học viên, xác nhận buổi)
- **Tệp dự kiến sửa:**
  - `backend/src/main/java/com/tutorhub/repository/TutoringSessionRepository.java`
  - `backend/src/main/java/com/tutorhub/service/SessionService.java`
  - `backend/src/main/java/com/tutorhub/controller/SessionController.java`
- **Cách kiểm chứng:**
  - Compile/test backend bằng `.\gradlew.bat test`.
  - Gọi thật: `GET /api/sessions`, `GET /api/sessions?studentId=3&status=PENDING`, `studentId=abc` (400), `studentId=999` (404), `POST /api/sessions/2/confirm` (200), `POST /api/sessions/19/confirm` (409), `POST /api/sessions/1/confirm` (409), `POST /api/sessions/999/confirm` (404).

## Bước 3 – Mục 4.2 (Backend + MySQL: Thêm giờ tính phí và lưu lịch sử)
- **Tệp dự kiến tạo/sửa:**
  - `backend/src/main/java/com/tutorhub/model/SessionExtension.java` (mới)
  - `backend/src/main/java/com/tutorhub/repository/SessionExtensionRepository.java` (mới)
  - `backend/src/main/java/com/tutorhub/service/SessionService.java`
  - `backend/src/main/java/com/tutorhub/controller/SessionController.java`
- **Cách kiểm chứng:**
  - Nạp `init.sql`, khởi động Backend, xác nhận bảng `session_extensions` được tạo tự động trong MySQL.
  - Gọi thật: thêm giờ trước 18:00, vắt qua 18:00 (#8 + 2h = 450.000), dài hơn 3 giờ, kết thúc đúng 21:00 (#2 + 1h), quá 21:00 (#20 + 1h → 409), vượt hạn mức tuần (#5 + 1h → 409), thêm lần 3 (#7 + 1h → 409), `extraHours` sai (400), buổi đã qua (#19 → 409), và `GET /api/sessions/{id}` còn lịch sử sau khi truy vấn lại.

## Bước 4 – Mục 4.3 (Backend: Hoàn thành buổi, điểm thưởng, rút ngắn do gia sư, báo cáo)
- **Tệp dự kiến tạo/sửa:**
  - `backend/src/main/java/com/tutorhub/repository/TutoringSessionRepository.java`
  - `backend/src/main/java/com/tutorhub/service/SessionService.java`
  - `backend/src/main/java/com/tutorhub/controller/SessionController.java`
- **Cách kiểm chứng:**
  - Viết unit test kiểm tra mọi công thức tính phí, trần 30%, điểm cộng, rút ngắn do gia sư, tỷ lệ huỷ half-up và chạy `.\gradlew.bat test`.
  - Gọi thật trên MySQL: hoàn thành không dùng điểm, dùng điểm (#10 dùng 40 điểm → trả 460.000, cộng 46, học viên #2 còn 46 điểm), dùng đúng trần 30%, vượt 30% (409), vượt số điểm đang có (409), sai kiểu/âm (400), buổi chưa tới ngày (409), sau `COMPLETED` không xác nhận/thêm giờ được (409), rút ngắn do gia sư (#1 với `actualHours=1, pointsUsed=20`), báo cáo khoảng ngày hợp lệ và sai tham số (400).

## Bước 5 – Giao diện React (4.1 – 4.3) và Build
- **Tệp dự kiến sửa:**
  - `frontend/src/api/sessionsApi.js`
  - `frontend/src/App.jsx`
  - `frontend/src/styles.css`
- **Cách kiểm chứng:**
  - Chạy `npm install` và `npm run build` trong `frontend/` không có lỗi.
  - Kiểm tra đầy đủ thao tác trên giao diện: lọc học viên + trạng thái, đặt buổi mới, xác nhận, thêm giờ + xem lịch sử, hoàn thành (nhập điểm dùng và số giờ thực dạy), xem báo cáo, tải lại trang dữ liệu vẫn còn.

## Bước 6 – Phản biện `sample-agent.diff`, ghi `submission.md` và đẩy lên GitHub
- **Công việc:**
  - Phân tích 3 lỗi trong `sample-agent.diff` và điền mục 5 của `submission.md`.
  - Nạp lại `init.sql` gốc, chạy trọn bộ kịch bản kiểm thử thật trên Backend đang chạy, ghi nguyên văn lệnh & kết quả vào mục 2–4 của `submission.md`.
  - Ghi `git log --oneline`, `git diff --stat`, `git status`, kết quả `npm run build` và nhận xét phạm vi sửa vào mục 6 của `submission.md`.
  - Kiểm tra `git status` sạch và đẩy toàn bộ commit lên GitHub.
