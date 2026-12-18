# Quy ước dự án TutorHub Sessions

## 1. Kiến trúc và phạm vi mã nguồn
- **Backend:** Java 17, Spring Boot 3.3.5, Spring Data JPA, MySQL 8 (`tutorhub-sessions/backend/`), chạy bằng `gradlew` trên cổng `8080`.
- **Frontend:** React 18 + Vite 5 (`tutorhub-sessions/frontend/`), cổng `5173`, gọi Backend qua proxy `/api`.
- **Phân lớp Backend:**
  - `controller`: chỉ nhận request, ánh xạ tham số/body và gọi `service`. Không viết logic nghiệp vụ trong controller.
  - `service`: chứa toàn bộ kiểm tra đầu vào, quy tắc nghiệp vụ, phép tính tiền/điểm, quản lý giao dịch (`@Transactional` cho thao tác ghi nhiều bảng).
  - `repository`: truy vấn JPA chuẩn hóa theo tên phương thức hoặc JPQL.
  - `model`: entity JPA ánh xạ trực tiếp tới MySQL; tên bảng/cột đặt tiếng Anh dạng `snake_case`, thuộc tính Java dạng `camelCase`.
  - `dto`: lớp request/response riêng cho từng API mới.

## 2. Đặt tên và chuẩn mã (kiểm chứng được)
- Mọi tên tệp, lớp, hàm, biến, bảng, cột mới đặt bằng tiếng Anh có nghĩa (không dùng tiếng Việt không dấu trong mã nguồn).
- Không viết cứng `id`, ngày, giờ, giá tiền của dữ liệu mẫu vào mã nguồn.
- Ngày hiện tại của hệ thống luôn đọc qua `sessionService.getToday()` (lấy từ `TUTORHUB_TODAY` trong `.env`, mặc định `2026-12-23`), không gọi `LocalDate.now()`.

## 3. Quy ước API và mã lỗi HTTP
- Mọi phản hồi lỗi trả JSON đúng định dạng `{ "error": "<message>" }` qua `ApiException` và `GlobalExceptionHandler`.
- **400 Bad Request:** thiếu tham số bắt buộc, sai định dạng ngày (`YYYY-MM-DD`), ngày không hợp lệ, `from > to`, `studentId` không phải số nguyên dương, `extraHours` không thuộc `{1, 2}`, `pointsUsed` âm/không phải số nguyên, `actualHours` không phải số nguyên hoặc ngoài `[1, session.hours]`, JSON sai cấu trúc.
- **404 Not Found:** không tìm thấy `sessionId`, `studentId`, hoặc `tutorId` trong CSDL.
- **409 Conflict:** vi phạm trạng thái hoặc quy tắc nghiệp vụ (xác nhận buổi không phải `PENDING` hoặc đã qua ngày; thêm giờ sai trạng thái / đã qua ngày / quá 2 lần / kết thúc sau 21:00 / vượt hạn mức tuần; hoàn thành sai trạng thái / chưa tới ngày / dùng quá 30% hoặc quá số điểm đang có).

## 4. Quy ước tính toán số nguyên và CSDL
- Toàn bộ tiền (VND), điểm thưởng và tỷ lệ phần trăm tính bằng số nguyên (`int`/`long`), tuyệt đối tránh sai số dấu phẩy động (`double`/`float`):
  - Phí thêm giờ: `(int) ((long) hourlyRate * ratePercent / 100)` (nhân trước, chia 100 sau).
  - Trần dùng điểm 30%: `(int) (((long) totalAmount * 30) / 100 / 1000)`.
  - Điểm cộng: `paidAmount / 10000`.
  - Tỷ lệ huỷ làm tròn half-up: `(int) (((long) cancelledCount * 100 * 2 + total) / (2 * total))` khi `total > 0`, ngược lại `0`.
- Bảng mới (`session_extensions`) được quản lý bằng JPA Entity với `spring.jpa.hibernate.ddl-auto=update`, đảm bảo chạy tốt khi nạp lại `database/init.sql` gốc mà không sửa `init.sql`.

## 5. Quy ước Git và an toàn kho mã
- Không sửa `sample-agent.diff` và `database/init.sql`.
- Không bao giờ commit `.env`, `backend/build/`, `backend/.gradle/`, `backend/bin/`, `frontend/node_modules/`, `frontend/dist/`.
- Commit đầu tiên là starter-kit nguyên bản; các commit tiếp theo chia nhỏ theo từng nhóm tính năng và tài liệu.
- Trước khi bàn giao: `npm run build` trong `frontend/` không lỗi, `git status` sạch.
