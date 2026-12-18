# Đặc tả nghiệp vụ TutorHub Sessions (Mục 4.1 – 4.3)

## 1. Mục 4.1 – Thứ tự danh sách, lọc theo học viên và xác nhận buổi

### 1.1. Danh sách và lọc buổi học
- **Endpoint:** `GET /api/sessions?status=<STATUS>&studentId=<ID>`
- **Thứ tự sắp xếp:** luôn sắp theo `sessionDate DESC, startTime ASC, id ASC`, áp dụng cho cả danh sách đầy đủ và khi có bộ lọc `status` / `studentId`.
- **Bộ lọc `studentId`:**
  - Tùy chọn, kết hợp đồng thời được với `status`.
  - Nếu có giá trị nhưng không phải số nguyên dương (VD `0`, `-1`, `abc`, `1.5`) → `400`.
  - Nếu là số nguyên dương nhưng không tồn tại học viên trong bảng `students` → `404`.
  - Trả `{ "sessions": [...] }`.

### 1.2. Xác nhận buổi học
- **Endpoint:** `POST /api/sessions/{id}/confirm`
- **Kiểm tra:**
  - Không tìm thấy buổi `{id}` → `404`.
  - `session.status != PENDING` → `409`.
  - `session.sessionDate < TODAY` → `409` (buổi có `sessionDate == TODAY` vẫn xác nhận được).
- **Kết quả:** đổi `status = CONFIRMED`, lưu MySQL, trả `{ "session": <TutoringSession> }`.

### 1.3. Giao diện React (4.1)
- Thêm ô `<select>` lọc theo học viên đặt cạnh ô lọc trạng thái; hai bộ lọc hoạt động kết hợp.
- Thêm nút **Xác nhận** cho các buổi `PENDING` (và hiển thị thông báo thành công/lỗi rõ ràng).

---

## 2. Mục 4.2 – Thêm giờ có tính phí và lưu lịch sử

### 2.1. Thiết kế bảng lịch sử `session_extensions`
| Cột | Kiểu | Ràng buộc | Ý nghĩa |
|---|---|---|---|
| `id` | `BIGINT` | PK, AUTO_INCREMENT | Mã bản ghi lịch sử |
| `session_id` | `BIGINT` | NOT NULL | Mã buổi học (`sessions.id`) |
| `old_end_time` | `TIME` | NOT NULL | Giờ kết thúc trước khi thêm |
| `new_end_time` | `TIME` | NOT NULL | Giờ kết thúc sau khi thêm |
| `extra_hours` | `INT` | NOT NULL | Số giờ thêm (1 hoặc 2) |
| `fee` | `INT` | NOT NULL | Phí của lần thêm giờ này (VND) |
| `created_date` | `DATE` | NOT NULL | Ngày thực hiện (`TODAY`) |

### 2.2. API thêm giờ và xem lịch sử
- **Thêm giờ:** `POST /api/sessions/{id}/extend` với body `{ "extraHours": 1 | 2 }`.
- **Xem chi tiết + lịch sử:** `GET /api/sessions/{id}` trả `{ "session": ..., "history": [...] }` (xếp theo `id ASC`).
- **Kiểm tra đầu vào và quy tắc (theo thứ tự rõ ràng):**
  1. `extraHours` thiếu, không phải số nguyên, hoặc không thuộc `{1, 2}` → `400`.
  2. Không tìm thấy buổi `{id}` → `404`.
  3. `status` không thuộc `{PENDING, CONFIRMED}` (tức `COMPLETED` hoặc `CANCELLED`) → `409`.
  4. `sessionDate < TODAY` → `409` (`sessionDate == TODAY` được phép).
  5. `extensionCount >= 2` → `409`.
  6. Giờ kết thúc mới `oldEndTime.getHour() + extraHours > 21` → `409` (kết thúc đúng `21:00` được phép).
  7. Tổng giờ trong tuần Thứ 2–Chủ nhật của học viên (không tính `CANCELLED`, cộng cả `extraHours`) `> weeklyHourLimit` → `409` (bằng hạn mức được phép).
  8. Sau khi thêm giờ, `session.hours` có thể lớn hơn 3 giờ (giới hạn 1–3 giờ chỉ áp dụng lúc đặt buổi).
- **Công thức tính phí:** xét từng giờ `i = 0 .. extraHours - 1`, `hourStart = oldEndTime.plusHours(i)`:
  - Nếu `hourStart < 18:00`: `100%` giá giờ gia sư.
  - Nếu `hourStart >= 18:00`: `150%` giá giờ gia sư (`(hourlyRate * 150) / 100`).
- **Cập nhật DB (`@Transactional`):**
  - `session.hours += extraHours`, `session.extensionCount += 1`, `session.extensionFee += fee` (`price` giữ nguyên).
  - Thêm 1 dòng vào `session_extensions`.
  - Trả `{ "session": ..., "fee": <int>, "history": [...] }`.

### 2.3. Giao diện React (4.2)
- Nút **Thêm giờ** (+1 giờ / +2 giờ) trên từng buổi `PENDING`/`CONFIRMED`.
- Nút **Lịch sử** để xem bảng lịch sử thêm giờ (`oldEndTime -> newEndTime`, `extraHours`, `fee`, `createdDate`) gọi từ `GET /api/sessions/{id}` nên tải lại trang vẫn còn dữ liệu.

---

## 3. Mục 4.3 – Hoàn thành buổi, dùng & tích điểm, quy tắc tự quyết và báo cáo

### 3.1. API hoàn thành buổi học
- **Endpoint:** `POST /api/sessions/{id}/complete`
- **Body (tùy chọn):** `{ "pointsUsed": <int >= 0>, "actualHours": <int 1..session.hours> }`
  - `pointsUsed`: không bắt buộc (bỏ trống/null → `0`); âm hoặc không phải số nguyên → `400`.
  - `actualHours`: không bắt buộc (bỏ trống/null → `session.hours`); không phải số nguyên, `< 1`, hoặc `> session.hours` → `400`.
- **Kiểm tra:**
  1. Validate kiểu dữ liệu `pointsUsed`, `actualHours` (nếu có) → `400`.
  2. Không tìm thấy buổi `{id}` → `404`.
  3. `session.status != CONFIRMED` → `409`.
  4. `session.sessionDate > TODAY` → `409` (`sessionDate <= TODAY` được phép).
  5. Nếu có `actualHours` và `actualHours > session.hours` → `400`.
  6. Tính `totalAmount`:
     - Buổi bình thường (`actualHours == session.hours`): `totalAmount = price + extensionFee`.
     - Buổi rút ngắn do gia sư (`actualHours < session.hours`): xem mục 3.2 bên dưới.
  7. Trần dùng điểm: `maxPoints = (int) (((long) totalAmount * 30) / 100 / 1000)`.
  8. `pointsUsed > maxPoints` → `409`.
  9. `pointsUsed > student.points` → `409`.
- **Tính toán và lưu (`@Transactional`):**
  - `paidAmount = totalAmount - pointsUsed * 1000`.
  - `pointsEarned = paidAmount / 10000`.
  - `student.points = student.points - pointsUsed + pointsEarned`.
  - Cập nhật buổi: `status = COMPLETED`, `pointsUsed`, `paidAmount`, `pointsEarned`, `completedDate = TODAY` (và `hours`, `price`, `extensionFee` nếu buổi bị rút ngắn).
  - Trả `{ "session": ..., "studentPoints": <int> }`.

### 3.2. Quy tắc tự quyết: Buổi học bị rút ngắn do gia sư
- **Câu hỏi nghiệp vụ:** Khi gia sư dạy ít hơn số giờ đã đặt (VD buổi #1 đặt `09:00–11:00` = 2 giờ nhưng gia sư về lúc `10:00`, chỉ dạy 1 giờ), học viên phải trả bao nhiêu, điểm thưởng tính thế nào, và nhân viên nhập thông tin này ở đâu?
- **Quyết định:**
  1. **Nơi nhân viên nhập:** Ngay tại biểu mẫu **Hoàn thành buổi** trên giao diện React (trường `Số giờ thực dạy`, mặc định bằng `session.hours`, chọn/nhập từ `1` đến `session.hours`) và truyền qua trường tùy chọn `actualHours` trong `POST /api/sessions/{id}/complete`. Nếu nhân viên không đổi (hoặc không gửi `actualHours`), buổi hoàn thành bình thường.
  2. **Cách tính tiền:** Khi `actualHours < session.hours`, học viên chỉ phải trả theo đúng số giờ thực học với giá giờ gốc của gia sư (`price = actualHours * tutor.hourlyRate`), đồng thời miễn toàn bộ phí thêm giờ nếu có (`extensionFee = 0`), và cập nhật `hours = actualHours` (nhờ vậy `endTime = startTime + actualHours` phản ánh đúng giờ kết thúc thực tế). Khi đó `totalAmount = actualHours * tutor.hourlyRate`.
  3. **Cách tính điểm thưởng:** Trần dùng điểm 30% (`floor(totalAmount * 30% / 1.000)`), số tiền thực trả (`paidAmount = totalAmount - pointsUsed * 1.000`) và điểm tích mới (`pointsEarned = floor(paidAmount / 10.000)`) đều tính trên `totalAmount` sau khi đã điều chỉnh theo `actualHours`.
- **Lý do:** Nguyên nhân rút ngắn đến từ phía gia sư nên học viên không nên trả tiền cho thời lượng chưa học hoặc phụ phí thêm giờ không xảy ra; cập nhật `hours = actualHours` giúp thống kê giờ thực học và hạn mức giờ trong tuần của học viên chính xác. Việc đặt `actualHours` là trường tùy chọn ngay trong bước hoàn thành giúp không làm thay đổi luồng hoàn thành buổi bình thường và không cần thêm cột mới vào bảng `sessions`.
- **Ca kiểm minh họa (trên `init.sql` gốc):**
  - Buổi #1 (`CONFIRMED`, `2026-12-23`, gia sư #1 giá `200.000/giờ`, đặt `09:00–11:00` = 2 giờ, `price = 400.000`, học viên #1 có `120` điểm).
  - Gọi `POST /api/sessions/1/complete` với `{ "actualHours": 1, "pointsUsed": 20 }`.
  - Kỳ vọng: `hours = 1`, `endTime = "10:00"`, `price = 200000`, `extensionFee = 0`, `totalAmount = 200000`, `maxPoints = 60` (`20 <= 60` hợp lệ), `paidAmount = 180000`, `pointsEarned = 18`, `status = "COMPLETED"`, `completedDate = "2026-12-23"`, `studentPoints = 120 - 20 + 18 = 118`.

### 3.3. Báo cáo buổi học theo khoảng ngày
- **Endpoint:** `GET /api/sessions/report?from=YYYY-MM-DD&to=YYYY-MM-DD`
- **Kiểm tra:** thiếu `from` hoặc `to`, sai định dạng `YYYY-MM-DD`, ngày không tồn tại trên lịch (VD `2026-02-30`), hoặc `from > to` → `400`.
- **Tính toán:**
  - Xét các buổi có `from <= sessionDate <= to` và trạng thái là `COMPLETED` hoặc `CANCELLED` (bỏ qua `PENDING` và `CONFIRMED`).
  - `completedCount`: số buổi `COMPLETED`.
  - `cancelledCount`: số buổi `CANCELLED`.
  - `cancellationRate`: nếu `completedCount + cancelledCount == 0` thì `0`; ngược lại làm tròn half-up tới số nguyên của `cancelledCount * 100 / (completedCount + cancelledCount)`.
  - `revenue`: tổng `paidAmount` của các buổi `COMPLETED` trong khoảng.
- **Phản hồi:** `{ "from": "...", "to": "...", "completedCount": ..., "cancelledCount": ..., "cancellationRate": ..., "revenue": ... }`.

---

## 4. Bảng trường hợp biên (Edge Cases)
| Mục | Trường hợp biên | Kỳ vọng |
|---|---|---|
| 4.1 | `GET /api/sessions` ngày `2026-12-23` có #1 (09:00), #3 (09:00), #2 (18:00) | Thứ tự đúng: `#1, #3, #2` |
| 4.1 | `studentId=0`, `studentId=-2`, `studentId=abc` | `400` |
| 4.1 | `studentId=999` (không tồn tại) | `404` |
| 4.1 | Xác nhận buổi `PENDING` đúng ngày `TODAY` (`2026-12-23`) | `200`, chuyển `CONFIRMED` |
| 4.1 | Xác nhận buổi `PENDING` đã qua ngày (`2026-12-20`) hoặc trạng thái `CONFIRMED`/`CANCELLED`/`COMPLETED` | `409` |
| 4.2 | Thêm giờ làm tổng giờ buổi vượt 3 giờ (VD 2h + 2h = 4h) mà `<= 21:00` và trong hạn mức tuần | `200` (cho phép) |
| 4.2 | Thêm giờ kết thúc đúng `21:00` (VD `18:00–20:00` + 1h) | `200` (cho phép) |
| 4.2 | Thêm giờ kết thúc `22:00` (VD `20:00–21:00` + 1h) | `409` |
| 4.2 | Giờ thêm vắt qua mốc `18:00` (`17:00` + 2h: 17:00 tính 100%, 18:00 tính 150%) | Phí cộng đúng theo từng giờ |
| 4.2 | Tổng giờ tuần sau khi thêm vừa đúng bằng `weeklyHourLimit` vs vượt 1 giờ | Bằng → `200`, vượt → `409` |
| 4.2 | Thêm giờ lần thứ 3 (`extensionCount == 2`) | `409` |
| 4.2 | `extraHours` bằng `0`, `3`, thiếu, hoặc chuỗi `"abc"` | `400` |
| 4.3 | Hoàn thành buổi đúng ngày `TODAY` (`2026-12-23`) vs buổi tương lai (`2026-12-24`) | Hôm nay → `200`, tương lai → `409` |
| 4.3 | Dùng đúng bằng trần 30% (`floor(total * 30% / 1000)`) vs vượt 1 điểm | Đúng trần → `200`, vượt → `409` |
| 4.3 | `pointsUsed` không truyền hoặc `0`, âm `-1`, số thực `1.5`, chuỗi `"abc"` | Bỏ trống/`0` → `200`, còn lại → `400` |
| 4.3 | Sau khi `COMPLETED`, gọi `confirm` hoặc `extend` | `409` |
| 4.3 | Rút ngắn do gia sư: `actualHours = 0` hoặc `> session.hours` | `400` |
| 4.3 | Báo cáo khoảng ngày không có buổi `COMPLETED`/`CANCELLED` nào | `completedCount=0, cancelledCount=0, cancellationRate=0, revenue=0` |
| 4.3 | Báo cáo có `from > to`, thiếu `from`/`to`, hoặc `2026-02-30` | `400` |

## 5. Phạm vi KHÔNG làm (Out of Scope)
- Không xây dựng đăng nhập, phân quyền người dùng hay quản lý tài khoản.
- Không thêm chức năng sửa/xoá gia sư, học viên hoặc huỷ buổi học mới ngoài yêu cầu đề bài.
- Không sửa giá trị `TUTORHUB_TODAY=2026-12-23`, không sửa `database/init.sql`, không sửa `sample-agent.diff`.
- Không thay đổi cấu trúc các endpoint sẵn có (`GET /api/health`, `GET /api/tutors`, `GET /api/students`, `POST /api/sessions`).
