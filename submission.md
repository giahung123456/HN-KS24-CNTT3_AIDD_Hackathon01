# PHIẾU NỘP BÀI – HACKATHON 01

- **Mã đề:** 08
- **Họ và tên:** Đỗ Gia Hưng
- **Lớp:** HN-KS24-CNTT3
- **Link repository GitHub:** https://github.com/giahung123456/HN-KS24-CNTT3_AIDD_Hackathon01
- **Hệ điều hành:** Windows
- **Phiên bản Java, Node.js:** Java 17.0.16 LTS, Node.js v22.18.0 (npm 11.21.1)

---

## 1. Tài liệu chuẩn bị trước khi giao việc cho agent (mục 4.5)

Ghi đường dẫn các tệp quy ước dự án, đặc tả và kế hoạch trong repository (giảng viên chấm trực tiếp trên các tệp này). Ghi rõ tệp và mục chứa quyết định của bạn về trường hợp buổi học bị rút ngắn do gia sư (mục 4.3):

```text
- Quy ước dự án: docs/conventions.md
- Đặc tả nghiệp vụ (gồm trường hợp biên và phạm vi không làm): docs/spec.md
- Kế hoạch thực hiện chia bước và cách kiểm chứng: docs/plan.md
- Quyết định trường hợp buổi học bị rút ngắn do gia sư (mục 4.3): docs/spec.md -> mục "3.2. Quy tắc tự quyết: Buổi học bị rút ngắn do gia sư"
```

---

## 2. Bằng chứng chạy thật – mục 4.1 (Thứ tự danh sách, lọc theo học viên, xác nhận buổi)

Ghi đầu vào và kết quả chạy thật: ca thành công và ca lỗi (VD: thứ tự các buổi ngày `2026-12-23`, lọc học viên 3, `studentId` sai, học viên không tồn tại, xác nhận buổi đã qua, xác nhận buổi không tồn tại).

```shell
# Chạy sau khi nạp lại database/init.sql gốc và khởi động Backend (TUTORHUB_TODAY=2026-12-23)
GET  http://localhost:8080/api/health
GET  http://localhost:8080/api/sessions
GET  http://localhost:8080/api/sessions?studentId=3&status=PENDING
GET  http://localhost:8080/api/sessions?studentId=abc
GET  http://localhost:8080/api/sessions?studentId=0
GET  http://localhost:8080/api/sessions?studentId=999
POST http://localhost:8080/api/sessions/3/confirm
POST http://localhost:8080/api/sessions/1/confirm
POST http://localhost:8080/api/sessions/9/confirm
POST http://localhost:8080/api/sessions/19/confirm
POST http://localhost:8080/api/sessions/999/confirm
```

```text
[HEALTH] 200: {"ok":true,"today":"2026-12-23"}

[1] GET /api/sessions (trích các buổi ngày 2026-12-23):
#1 09:00-11:00 CONFIRMED, #3 09:00-10:00 PENDING, #2 18:00-20:00 PENDING

[2] GET /api/sessions?studentId=3&status=PENDING -> 200
{"sessions":[
  {"id":7,"sessionDate":"2026-12-28","startTime":"10:00","endTime":"13:00","hours":3,"status":"PENDING","student":{"id":3,"name":"Le Bao Anh",...}},
  {"id":3,"sessionDate":"2026-12-23","startTime":"09:00","endTime":"10:00","hours":1,"status":"PENDING","student":{"id":3,"name":"Le Bao Anh",...}},
  {"id":19,"sessionDate":"2026-12-20","startTime":"18:00","endTime":"19:00","hours":1,"status":"PENDING","student":{"id":3,"name":"Le Bao Anh",...}}
]}

[3] GET /api/sessions?studentId=abc -> 400
{"error":"studentId must be a positive integer"}

[4] GET /api/sessions?studentId=0 -> 400
{"error":"studentId must be a positive integer"}

[5] GET /api/sessions?studentId=999 -> 404
{"error":"Student not found"}

[6] POST /api/sessions/3/confirm (PENDING hôm nay 2026-12-23) -> 200
{"session":{"id":3,"tutor":{"id":5,"name":"Vu Duc Minh","subject":"CODING","hourlyRate":250000},"student":{"id":3,"name":"Le Bao Anh","weeklyHourLimit":6,"points":0},"sessionDate":"2026-12-23","startTime":"09:00","hours":1,"price":250000,"status":"CONFIRMED","extensionCount":0,"extensionFee":0,"pointsUsed":0,"paidAmount":0,"pointsEarned":0,"completedDate":null,"endTime":"10:00"}}

[7] POST /api/sessions/1/confirm (đã CONFIRMED) -> 409
{"error":"Only PENDING sessions can be confirmed"}

[8] POST /api/sessions/9/confirm (đã CANCELLED) -> 409
{"error":"Only PENDING sessions can be confirmed"}

[9] POST /api/sessions/19/confirm (đã qua ngày 2026-12-20) -> 409
{"error":"The session date has already passed"}

[10] POST /api/sessions/999/confirm (không tồn tại) -> 404
{"error":"Session not found"}
```

---

## 3. Bằng chứng chạy thật – mục 4.2 (Thêm giờ và lịch sử)

Ghi các ca: giờ thêm trước 18:00, giờ thêm vắt qua mốc 18:00, buổi dài hơn 3 giờ sau khi thêm, kết thúc đúng 21:00, kết thúc sau 21:00, vượt hạn mức giờ/tuần, thêm giờ lần 3, số giờ thêm sai, buổi đã qua, xem lịch sử.

```shell
POST http://localhost:8080/api/sessions/4/extend   -d '{"extraHours":2}'
POST http://localhost:8080/api/sessions/8/extend   -d '{"extraHours":2}'
POST http://localhost:8080/api/sessions/2/extend   -d '{"extraHours":1}'
POST http://localhost:8080/api/sessions/20/extend  -d '{"extraHours":1}'
POST http://localhost:8080/api/sessions/5/extend   -d '{"extraHours":1}'
POST http://localhost:8080/api/sessions/7/extend   -d '{"extraHours":1}'
POST http://localhost:8080/api/sessions/4/extend   -d '{"extraHours":3}'
POST http://localhost:8080/api/sessions/4/extend   -d '{"extraHours":"abc"}'
POST http://localhost:8080/api/sessions/19/extend  -d '{"extraHours":1}'
POST http://localhost:8080/api/sessions/11/extend  -d '{"extraHours":1}'
POST http://localhost:8080/api/sessions/999/extend -d '{"extraHours":1}'
GET  http://localhost:8080/api/sessions/8
# Kiểm tra trực tiếp trong MySQL:
mysql> USE tutorhub_db; SELECT * FROM session_extensions;
```

```text
[1] POST /api/sessions/4/extend {"extraHours":2} (trước 18:00, 16:00->18:00, tổng 4 giờ > 3 giờ) -> 200
{"fee":320000,"history":[{"id":1,"sessionId":4,"oldEndTime":"16:00","newEndTime":"18:00","extraHours":2,"fee":320000,"createdDate":"2026-12-23"}],"session":{"id":4,"sessionDate":"2026-12-24","startTime":"14:00","endTime":"18:00","hours":4,"price":320000,"status":"PENDING","extensionCount":1,"extensionFee":320000,...}}

[2] POST /api/sessions/8/extend {"extraHours":2} (vắt qua mốc 18:00: 17:00=180k + 18:00=270k = 450k, tổng 4 giờ) -> 200
{"fee":450000,"history":[{"id":2,"sessionId":8,"oldEndTime":"17:00","newEndTime":"19:00","extraHours":2,"fee":450000,"createdDate":"2026-12-23"}],"session":{"id":8,"sessionDate":"2026-12-27","startTime":"15:00","endTime":"19:00","hours":4,"price":360000,"status":"CONFIRMED","extensionCount":1,"extensionFee":450000,...}}

[3] POST /api/sessions/2/extend {"extraHours":1} (sau 18:00 tính 150%, kết thúc đúng 21:00, học viên 2 vừa đúng 8/8 giờ tuần) -> 200
{"fee":270000,"history":[{"id":3,"sessionId":2,"oldEndTime":"20:00","newEndTime":"21:00","extraHours":1,"fee":270000,"createdDate":"2026-12-23"}],"session":{"id":2,"sessionDate":"2026-12-23","startTime":"18:00","endTime":"21:00","hours":3,"price":360000,"status":"PENDING","extensionCount":1,"extensionFee":270000,...}}

[4] POST /api/sessions/20/extend {"extraHours":1} (kết thúc 22:00 > 21:00) -> 409
{"error":"The session must end by 21:00"}

[5] POST /api/sessions/5/extend {"extraHours":1} (học viên 1 đã đủ 6/6 giờ tuần, #9 CANCELLED không tính) -> 409
{"error":"Student weekly hour limit exceeded"}

[6] POST /api/sessions/7/extend {"extraHours":1} (đã thêm 2 lần, thêm lần 3) -> 409
{"error":"Maximum extension limit (2) reached"}

[7] POST /api/sessions/4/extend {"extraHours":3} -> 400
{"error":"extraHours must be 1 or 2"}

[8] POST /api/sessions/4/extend {"extraHours":"abc"} -> 400
{"error":"extraHours must be 1 or 2"}

[9] POST /api/sessions/19/extend {"extraHours":1} (buổi đã qua 2026-12-20) -> 409
{"error":"The session date has already passed"}

[10] POST /api/sessions/11/extend {"extraHours":1} (buổi COMPLETED) -> 409
{"error":"Only PENDING or CONFIRMED sessions can be extended"}

[11] POST /api/sessions/999/extend {"extraHours":1} -> 404
{"error":"Session not found"}

[12] GET /api/sessions/8 (xem lịch sử sau khi lưu) -> 200
{"history":[{"id":2,"sessionId":8,"oldEndTime":"17:00","newEndTime":"19:00","extraHours":2,"fee":450000,"createdDate":"2026-12-23"}],"session":{"id":8,"startTime":"15:00","endTime":"19:00","hours":4,"extensionCount":1,"extensionFee":450000,...}}

[MySQL] SELECT * FROM session_extensions;
id  created_date  extra_hours  fee     new_end_time     old_end_time     session_id
1   2026-12-23    2            320000  18:00:00.000000  16:00:00.000000  4
2   2026-12-23    2            450000  19:00:00.000000  17:00:00.000000  8
3   2026-12-23    1            270000  21:00:00.000000  20:00:00.000000  2
```

---

## 4. Bằng chứng chạy thật – mục 4.3 (Hoàn thành buổi, điểm thưởng và báo cáo)

Ghi các ca: hoàn thành không dùng điểm, dùng điểm, dùng đúng mức tối đa, dùng quá 30%, dùng quá số điểm đang có, số điểm sai, buổi chưa tới ngày, buổi rút ngắn do gia sư (theo quyết định của bạn), báo cáo một khoảng ngày, báo cáo sai tham số.

```shell
POST http://localhost:8080/api/sessions/3/complete   -d '{}'
POST http://localhost:8080/api/sessions/3/confirm
POST http://localhost:8080/api/sessions/3/extend     -d '{"extraHours":1}'
POST http://localhost:8080/api/sessions/10/complete  -d '{"pointsUsed":40}'
POST http://localhost:8080/api/sessions/2/confirm
POST http://localhost:8080/api/sessions/2/complete   -d '{"pointsUsed":50}'
POST http://localhost:8080/api/sessions/1/complete   -d '{"pointsUsed":121}'
POST http://localhost:8080/api/sessions/1/complete   -d '{"pointsUsed":-1}'
POST http://localhost:8080/api/sessions/1/complete   -d '{"pointsUsed":"abc"}'
POST http://localhost:8080/api/sessions/5/complete   -d '{}'
POST http://localhost:8080/api/sessions/4/complete   -d '{}'
POST http://localhost:8080/api/sessions/999/complete -d '{}'
# Đặt buổi mới #23 hôm nay (2026-12-23, 2h, 300k, HV #4 có 300 điểm -> trần 30% = 90 điểm) rồi xác nhận và hoàn thành đúng trần 90 điểm:
POST http://localhost:8080/api/sessions              -d '{"tutorId":4,"studentId":4,"sessionDate":"2026-12-23","startTime":"10:00","hours":2}'
POST http://localhost:8080/api/sessions/23/confirm
POST http://localhost:8080/api/sessions/23/complete  -d '{"pointsUsed":90}'
# Buổi rút ngắn do gia sư (#1 đặt 09:00-11:00 = 2h, gia sư chỉ dạy 1h, dùng 20 điểm):
POST http://localhost:8080/api/sessions/1/complete   -d '{"actualHours":1,"pointsUsed":20}'
# Báo cáo:
GET  http://localhost:8080/api/sessions/report?from=2026-12-12&to=2026-12-23
GET  http://localhost:8080/api/sessions/report?from=2026-12-28&to=2026-12-30
GET  http://localhost:8080/api/sessions/report?from=2026-12-25&to=2026-12-20
GET  http://localhost:8080/api/sessions/report?from=2026-02-30&to=2026-12-23
GET  http://localhost:8080/api/sessions/report?from=2026-12-01
```

```text
[1] Hoàn thành không dùng điểm (#3, 250k, HV #3 có 0đ) -> 200
{"session":{"id":3,"status":"COMPLETED","price":250000,"pointsUsed":0,"paidAmount":250000,"pointsEarned":25,"completedDate":"2026-12-23",...},"studentPoints":25}

[2] Sau khi COMPLETED, gọi xác nhận hoặc thêm giờ cho #3 -> 409
POST /api/sessions/3/confirm -> 409 {"error":"Only PENDING sessions can be confirmed"}
POST /api/sessions/3/extend  -> 409 {"error":"Only PENDING or CONFIRMED sessions can be extended"}

[3] Hoàn thành có dùng điểm (#10, 500k, HV #2 dùng 40/40đ) -> 200
{"session":{"id":10,"status":"COMPLETED","price":500000,"pointsUsed":40,"paidAmount":460000,"pointsEarned":46,"completedDate":"2026-12-23",...},"studentPoints":46}

[4] Dùng quá số điểm đang có (#2 tổng 630k, trần 189đ nhưng HV #2 chỉ có 46đ, dùng 50đ) -> 409
{"error":"Student does not have enough points"}

[5] Dùng quá trần 30% (#1 tổng 400k, trần 120đ, dùng 121đ) -> 409
{"error":"pointsUsed exceeds maximum allowed (120)"}

[6] Số điểm sai (-1, "abc") -> 400
{"pointsUsed":-1}    -> 400 {"error":"pointsUsed must be a non-negative integer"}
{"pointsUsed":"abc"} -> 400 {"error":"pointsUsed must be a non-negative integer"}

[7] Buổi chưa tới ngày (#5 ngày 2026-12-26) -> 409
{"error":"Cannot complete a session before its scheduled date"}

[8] Sai trạng thái (#4 PENDING) và không tồn tại (#999) -> 409 / 404
#4  -> 409 {"error":"Only CONFIRMED sessions can be completed"}
#999 -> 404 {"error":"Session not found"}

[9] Hoàn thành dùng đúng mức tối đa 30% (#23 tổng 300k, trần 90đ, HV #4 có 300đ) -> 200
{"session":{"id":23,"status":"COMPLETED","price":300000,"pointsUsed":90,"paidAmount":210000,"pointsEarned":21,"completedDate":"2026-12-23",...},"studentPoints":231}

[10] Buổi rút ngắn do gia sư (#1 đặt 2h/400k, actualHours=1 -> 200k, dùng 20đ, HV #1 có 120đ) -> 200
{"session":{"id":1,"status":"COMPLETED","startTime":"09:00","endTime":"10:00","hours":1,"price":200000,"extensionFee":0,"pointsUsed":20,"paidAmount":180000,"pointsEarned":18,"completedDate":"2026-12-23",...},"studentPoints":118}

[11] Báo cáo 2026-12-12..2026-12-23 (10 COMPLETED, 2 CANCELLED -> 2*100/12 = 16.67% -> 17%) -> 200
{"from":"2026-12-12","to":"2026-12-23","completedCount":10,"revenue":3570000,"cancelledCount":2,"cancellationRate":17}

[12] Báo cáo khoảng không có buổi hoàn thành/huỷ (2026-12-28..2026-12-30) -> 200
{"from":"2026-12-28","to":"2026-12-30","completedCount":0,"revenue":0,"cancelledCount":0,"cancellationRate":0}

[13] Báo cáo sai tham số -> 400
from=2026-12-25&to=2026-12-20 -> 400 {"error":"from date cannot be after to date"}
from=2026-02-30&to=2026-12-23 -> 400 {"error":"from is not a valid calendar date"}
from=2026-12-01 (thiếu to)    -> 400 {"error":"to must be a valid YYYY-MM-DD date"}
```

---

## 5. Phản biện mã agent – mục 4.4 (`sample-agent.diff`)

| STT | Đoạn mã lỗi | Hậu quả khi chạy thật (ví dụ bằng dữ liệu mẫu) | Cách sửa đúng |
|---|---|---|---|
| 1 | `SessionService.java` (hàm `calculateExtraHoursFee`, dòng 224):<br>`fee += hourlyRate * (ratePercentFor(hourStart) / 100);` | Phép chia số nguyên `ratePercentFor(hourStart) / 100` trong Java bị cắt phần thập phân: với giờ từ `18:00` trở đi `150 / 100 = 1`, khiến mọi giờ tối chỉ bị tính 100% thay vì 150%. **Ví dụ dữ liệu mẫu:** buổi `#8` (`15:00–17:00`, gia sư `#3` giá `180.000/giờ`) thêm 2 giờ (`17:00` và `18:00`): đúng phải là `180.000 + 270.000 = 450.000`, nhưng mã lỗi chỉ tính `180.000 * 1 + 180.000 * 1 = 360.000` (thiếu `90.000` VND). | Thực hiện phép nhân trước khi chia `100` để không mất phần thập phân:<br>`fee += (int) (((long) hourlyRate * ratePercentFor(hourStart)) / 100);` |
| 2 | `SessionService.java` (hàm `confirmSession`, dòng 288–295):<br>Chỉ kiểm tra `sessionDate.isBefore(getToday())` rồi gán thẳng `session.setStatus(SessionStatus.CONFIRMED);` — **thiếu kiểm tra trạng thái phải là `PENDING`**. | Cho phép xác nhận nhầm các buổi đang ở trạng thái `CONFIRMED`, `COMPLETED`, hoặc `CANCELLED` (miễn ngày học `>= TODAY`) thay vì trả lỗi `409`. **Ví dụ dữ liệu mẫu:** gọi `POST /api/sessions/9/confirm` cho buổi `#9` (`2026-12-25`, đang là `CANCELLED`) sẽ làm buổi đã huỷ đổi lại thành `CONFIRMED` (thay vì `409`), làm sai lịch và vượt hạn mức giờ tuần của học viên `#1`; gọi cho buổi `#1` (`CONFIRMED`, `2026-12-23`) cũng trả `200` thay vì `409`. | Bổ sung kiểm tra trạng thái trước khi cập nhật:<br>`if (session.getStatus() != SessionStatus.PENDING) { throw new ApiException(HttpStatus.CONFLICT, "Only PENDING sessions can be confirmed"); }` |
| 3 | `SessionService.java` (hàm `extendSession`, dòng 315):<br>`if (!newEndTime.isBefore(CLOSING_TIME)) { throw new ApiException(HttpStatus.CONFLICT, "The session must end by 21:00"); }` | Biểu thức `!newEndTime.isBefore(CLOSING_TIME)` tương đương `newEndTime >= 21:00`, nên chặn luôn cả các buổi kết thúc **đúng `21:00`**, vi phạm quy tắc "kết thúc đúng `21:00` thì được, sau `21:00` mới trả `409`". **Ví dụ dữ liệu mẫu:** buổi `#2` (`2026-12-23`, `18:00–20:00`, `PENDING`, học viên `#2` mới có `7/8` giờ tuần) thêm `1` giờ sẽ kết thúc đúng `21:00` (hợp lệ), nhưng mã lỗi lại ném `409 Conflict` (tương tự buổi `#6`, `19:00–20:00` thêm `1` giờ cũng bị chặn `409`). | Đổi điều kiện thành chỉ chặn khi vượt quá `21:00`:<br>`if (oldEndTime.getHour() + extraHours > CLOSING_TIME.getHour())` (hoặc `newEndTime.isAfter(CLOSING_TIME)` kết hợp kiểm tra không vượt qua 24:00). |

---

## 6. Git, phạm vi sửa và build (mục 4.5)

Dán kết quả `git log --oneline`, `git diff --stat <commit đầu> HEAD`, `git status` và `npm run build` (trong `frontend/`). Ghi 1–2 câu nhận xét: có tệp nào bị sửa ngoài phạm vi không.

```text
=== git log --oneline ===
ba3ed82 fix(frontend): add inline SVG favicon to eliminate 404 console error
89f7859 docs(submission): refresh git summary and frontend build output
3d9905b fix(frontend): sync default form IDs and report dates dynamically
f482d98 docs(submission): add real test evidence, agent diff review, and git summary
d7b1afc chore: ignore IDE backend/bin output directory
d154e8a feat(frontend): add React UI for 4.1-4.3 features
2de6c0f feat(4.3): add session completion, points, shortened session rule, and report
3dba4fe feat(4.2): add session extension fee calculation and history persistence
ffbcb58 feat(4.1): fix session ordering, add student filter and session confirmation
02635eb docs: add project conventions, spec, and implementation plan
94a380d chore: initial unmodified starter-kit
(và commit cuối cùng cập nhật bảng tổng kết git trong submission.md)

=== git diff --stat 94a380d HEAD ===
 docs/conventions.md                                |  36 +++
 docs/plan.md                                       |  51 ++++
 docs/spec.md                                       | 145 +++++++++
 submission.md                                      | 250 ++++++++++++++-
 tutorhub-sessions/.gitignore                       |   1 +
 tutorhub-sessions/backend/build.gradle             |   1 +
 .../com/tutorhub/controller/SessionController.java |  43 ++-
 .../com/tutorhub/dto/CompleteSessionRequest.java   |  14 +
 .../com/tutorhub/dto/ExtendSessionRequest.java     |  10 +
 .../tutorhub/exception/GlobalExceptionHandler.java |   7 +
 .../java/com/tutorhub/model/SessionExtension.java  |  55 ++++
 .../repository/SessionExtensionRepository.java     |   9 +
 .../repository/TutoringSessionRepository.java      |   4 +-
 .../java/com/tutorhub/service/SessionService.java  | 238 ++++++++++++++-
 .../com/tutorhub/service/SessionServiceTest.java   |  32 ++
 tutorhub-sessions/frontend/index.html              |   1 +
 tutorhub-sessions/frontend/src/App.jsx             | 338 ++++++++++++++++++++-
 tutorhub-sessions/frontend/src/api/sessionsApi.js  |  42 ++-
 tutorhub-sessions/frontend/src/styles.css          |  57 +++-
 19 files changed, 1294 insertions(+), 40 deletions(-)

=== git status ===
On branch main
nothing to commit, working tree clean

=== npm run build (trong tutorhub-sessions/frontend/) ===
> tutorhub-frontend@1.0.0 build
> vite build

vite v5.4.21 building for production...
transforming...
✓ 32 modules transformed.
rendering chunks...
computing gzip size...
dist/index.html                   0.70 kB │ gzip:  0.46 kB
dist/assets/index-D6jJ_AhN.css    1.60 kB │ gzip:  0.67 kB
dist/assets/index-BnazDn7W.js   154.50 kB │ gzip: 49.29 kB
✓ built in 554ms

=== Nhận xét phạm vi sửa ===
Không có tệp nào bị sửa ngoài phạm vi: sample-agent.diff và database/init.sql được giữ nguyên bản, không commit .env, backend/build/, backend/.gradle/, backend/bin/ hay frontend/node_modules/. Toàn bộ thay đổi chỉ nằm trong tài liệu chuẩn bị (docs/), mã nguồn Backend/Frontend cho mục 4.1–4.3, bổ sung 1 dòng testRuntimeOnly trong build.gradle cho Gradle 9, bổ sung backend/bin/ vào .gitignore và phiếu nộp bài submission.md.
```
