import { useEffect, useState } from "react";
import {
  completeSession,
  confirmSession,
  createSession,
  extendSession,
  fetchHealth,
  fetchReport,
  fetchSessionDetail,
  fetchSessions,
  fetchStudents,
  fetchTutors,
} from "./api/sessionsApi";

const INITIAL_FORM = {
  tutorId: "1",
  studentId: "1",
  sessionDate: "2026-12-29",
  startTime: "10:00",
  hours: "1",
};

const STATUS_LABELS = {
  PENDING: "Chờ xác nhận",
  CONFIRMED: "Đã xác nhận",
  COMPLETED: "Đã học xong",
  CANCELLED: "Đã huỷ",
};

const money = (value) => `${Number(value || 0).toLocaleString("vi-VN")} VND`;

export default function App() {
  const [today, setToday] = useState("...");
  const [tutors, setTutors] = useState([]);
  const [students, setStudents] = useState([]);
  const [sessions, setSessions] = useState([]);
  const [form, setForm] = useState(INITIAL_FORM);
  const [filters, setFilters] = useState({ status: "", studentId: "" });
  const [banner, setBanner] = useState(null);

  const [extendTarget, setExtendTarget] = useState(null);
  const [extraHours, setExtraHours] = useState("1");
  const [historyDetail, setHistoryDetail] = useState(null);

  const [completeTarget, setCompleteTarget] = useState(null);
  const [pointsUsed, setPointsUsed] = useState("0");
  const [actualHours, setActualHours] = useState("1");

  const [reportRange, setReportRange] = useState({ from: "2026-12-01", to: "2026-12-23" });
  const [report, setReport] = useState(null);

  async function refreshAll(nextFilters = filters, isInitial = false) {
    try {
      const [healthData, sessionsData, studentsData] = await Promise.all([
        fetchHealth(),
        fetchSessions(nextFilters),
        fetchStudents(),
      ]);
      setToday(healthData.today);
      setSessions(sessionsData.sessions);
      setStudents(studentsData.students);
      if (studentsData.students.length > 0) {
        setForm((prev) =>
          studentsData.students.some((s) => String(s.id) === String(prev.studentId))
            ? prev
            : { ...prev, studentId: String(studentsData.students[0].id) }
        );
      }
      if (isInitial && healthData.today) {
        setReportRange({ from: `${healthData.today.slice(0, 7)}-01`, to: healthData.today });
        setForm((prev) => (prev.sessionDate < healthData.today ? { ...prev, sessionDate: healthData.today } : prev));
      }
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  useEffect(() => {
    refreshAll(filters, true);
    fetchTutors()
      .then((tutorsData) => {
        setTutors(tutorsData.tutors);
        if (tutorsData.tutors.length > 0) {
          setForm((prev) =>
            tutorsData.tutors.some((t) => String(t.id) === String(prev.tutorId))
              ? prev
              : { ...prev, tutorId: String(tutorsData.tutors[0].id) }
          );
        }
      })
      .catch((err) => setBanner({ type: "err", text: err.message }));
  }, []);

  async function handleCreate(event) {
    event.preventDefault();
    try {
      const data = await createSession({
        ...form,
        tutorId: Number(form.tutorId),
        studentId: Number(form.studentId),
        hours: Number(form.hours),
      });
      setBanner({ type: "ok", text: `Đã đặt buổi #${data.session.id}` });
      setForm({
        ...INITIAL_FORM,
        tutorId: tutors[0] ? String(tutors[0].id) : INITIAL_FORM.tutorId,
        studentId: students[0] ? String(students[0].id) : INITIAL_FORM.studentId,
        sessionDate: today !== "..." && INITIAL_FORM.sessionDate < today ? today : INITIAL_FORM.sessionDate,
      });
      await refreshAll();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function changeFilter(field, value) {
    const next = { ...filters, [field]: value };
    setFilters(next);
    refreshAll(next);
  }

  async function handleConfirm(sessionId) {
    try {
      await confirmSession(sessionId);
      setBanner({ type: "ok", text: `Đã xác nhận buổi #${sessionId}` });
      await refreshAll();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function openExtend(session) {
    setExtendTarget(session);
    setExtraHours("1");
    setCompleteTarget(null);
  }

  async function handleExtend(event) {
    event.preventDefault();
    if (!extendTarget) return;
    try {
      const data = await extendSession(extendTarget.id, Number(extraHours));
      setBanner({
        type: "ok",
        text: `Đã thêm ${extraHours} giờ cho buổi #${extendTarget.id} · Phí lần này: ${money(data.fee)}`,
      });
      setHistoryDetail({ session: data.session, history: data.history });
      setExtendTarget(null);
      await refreshAll();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleViewHistory(sessionId) {
    try {
      const data = await fetchSessionDetail(sessionId);
      setHistoryDetail(data);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function openComplete(session) {
    setCompleteTarget(session);
    setPointsUsed("0");
    setActualHours(String(session.hours));
    setExtendTarget(null);
  }

  async function handleComplete(event) {
    event.preventDefault();
    if (!completeTarget) return;
    try {
      const parsedPoints = pointsUsed.trim() === "" ? 0 : Number(pointsUsed);
      const parsedActualHours = Number(actualHours);
      const payload = { pointsUsed: parsedPoints };
      if (parsedActualHours !== completeTarget.hours) {
        payload.actualHours = parsedActualHours;
      }
      const data = await completeSession(completeTarget.id, payload);
      setBanner({
        type: "ok",
        text: `Đã hoàn thành buổi #${completeTarget.id} · Thực trả: ${money(data.session.paidAmount)} · Cộng ${data.session.pointsEarned} điểm (Điểm học viên: ${data.studentPoints})`,
      });
      setCompleteTarget(null);
      await refreshAll();
      if (report) {
        const updatedReport = await fetchReport(reportRange.from, reportRange.to);
        setReport(updatedReport);
      }
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleLoadReport(event) {
    event.preventDefault();
    try {
      const data = await fetchReport(reportRange.from, reportRange.to);
      setReport(data);
      setBanner(null);
    } catch (err) {
      setReport(null);
      setBanner({ type: "err", text: err.message });
    }
  }

  const previewCompleteTotal = completeTarget
    ? Number(actualHours) < completeTarget.hours
      ? Number(actualHours) * (completeTarget.tutor?.hourlyRate || 0)
      : completeTarget.price + completeTarget.extensionFee
    : 0;
  const previewMaxPoints = Math.floor((previewCompleteTotal * 30) / 100 / 1000);
  const completeStudent = completeTarget
    ? students.find((s) => s.id === completeTarget.student?.id) || completeTarget.student
    : null;

  return (
    <div>
      <h1>TutorHub</h1>
      <div className="meta">Quản lý buổi học gia sư · Ngày hệ thống: {today}</div>

      {banner && <div className={`banner ${banner.type}`}>{banner.text}</div>}

      <div className="card">
        <h3>Đặt buổi học</h3>
        <form className="form-grid" onSubmit={handleCreate}>
          <select value={form.tutorId} onChange={(e) => setForm({ ...form, tutorId: e.target.value })}>
            {tutors.map((tutor) => (
              <option key={tutor.id} value={tutor.id}>
                {tutor.name} - {tutor.subject} ({money(tutor.hourlyRate)}/giờ)
              </option>
            ))}
          </select>
          <select value={form.studentId} onChange={(e) => setForm({ ...form, studentId: e.target.value })}>
            {students.map((student) => (
              <option key={student.id} value={student.id}>
                {student.name} ({student.points} điểm · {student.weeklyHourLimit}g/tuần)
              </option>
            ))}
          </select>
          <span />
          <label>
            Ngày học <input type="date" value={form.sessionDate} onChange={(e) => setForm({ ...form, sessionDate: e.target.value })} />
          </label>
          <label>
            Giờ bắt đầu <input value={form.startTime} onChange={(e) => setForm({ ...form, startTime: e.target.value })} />
          </label>
          <label>
            Số giờ{" "}
            <select value={form.hours} onChange={(e) => setForm({ ...form, hours: e.target.value })}>
              <option value="1">1</option>
              <option value="2">2</option>
              <option value="3">3</option>
            </select>
          </label>
          <button type="submit">Đặt buổi</button>
        </form>
      </div>

      {extendTarget && (
        <div className="card panel-highlight">
          <h3>Thêm giờ cho buổi #{extendTarget.id}</h3>
          <p className="subtext">
            {extendTarget.tutor?.name} · {extendTarget.student?.name} · {extendTarget.sessionDate} ({extendTarget.startTime}–{extendTarget.endTime}) · Đã thêm {extendTarget.extensionCount}/2 lần
          </p>
          <form className="inline-form" onSubmit={handleExtend}>
            <label>
              Số giờ thêm{" "}
              <select value={extraHours} onChange={(e) => setExtraHours(e.target.value)}>
                <option value="1">1 giờ</option>
                <option value="2">2 giờ</option>
              </select>
            </label>
            <button type="submit">Lưu thêm giờ</button>
            <button type="button" className="secondary" onClick={() => setExtendTarget(null)}>Đóng</button>
          </form>
        </div>
      )}

      {completeTarget && (
        <div className="card panel-highlight">
          <h3>Hoàn thành buổi #{completeTarget.id}</h3>
          <p className="subtext">
            Học viên: <strong>{completeStudent?.name}</strong> (đang có <strong>{completeStudent?.points ?? 0}</strong> điểm) · Tổng tiền dự tính: <strong>{money(previewCompleteTotal)}</strong> · Trần dùng điểm 30%: <strong>{previewMaxPoints}</strong> điểm
          </p>
          <form className="inline-form" onSubmit={handleComplete}>
            <label>
              Số giờ thực dạy{" "}
              <input
                type="number"
                min="1"
                max={completeTarget.hours}
                value={actualHours}
                onChange={(e) => setActualHours(e.target.value)}
              />
            </label>
            <label>
              Điểm thưởng dùng{" "}
              <input
                type="number"
                min="0"
                value={pointsUsed}
                onChange={(e) => setPointsUsed(e.target.value)}
              />
            </label>
            <button type="submit">Xác nhận hoàn thành</button>
            <button type="button" className="secondary" onClick={() => setCompleteTarget(null)}>Đóng</button>
          </form>
        </div>
      )}

      {historyDetail && (
        <div className="card">
          <div className="card-header">
            <h3>Lịch sử thêm giờ – Buổi #{historyDetail.session.id}</h3>
            <button type="button" className="secondary" onClick={() => setHistoryDetail(null)}>Đóng</button>
          </div>
          <p className="subtext">
            Tổng số lần thêm: {historyDetail.session.extensionCount} · Tổng phí thêm giờ: {money(historyDetail.session.extensionFee)}
          </p>
          {historyDetail.history.length === 0 ? (
            <p className="subtext">Chưa có bản ghi lịch sử thêm giờ cho buổi này.</p>
          ) : (
            <table>
              <thead>
                <tr>
                  <th>Lần</th><th>Giờ kết thúc cũ</th><th>Giờ kết thúc mới</th><th>Số giờ thêm</th><th>Phí</th><th>Ngày thực hiện</th>
                </tr>
              </thead>
              <tbody>
                {historyDetail.history.map((item, idx) => (
                  <tr key={item.id}>
                    <td>#{idx + 1}</td>
                    <td>{item.oldEndTime}</td>
                    <td>{item.newEndTime}</td>
                    <td>+{item.extraHours} giờ</td>
                    <td>{money(item.fee)}</td>
                    <td>{item.createdDate}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      )}

      <div className="card">
        <div className="filter-row">
          <select value={filters.status} onChange={(e) => changeFilter("status", e.target.value)}>
            <option value="">Tất cả trạng thái</option>
            {Object.entries(STATUS_LABELS).map(([value, label]) => (
              <option key={value} value={value}>{label}</option>
            ))}
          </select>
          <select value={filters.studentId} onChange={(e) => changeFilter("studentId", e.target.value)}>
            <option value="">Tất cả học viên</option>
            {students.map((student) => (
              <option key={student.id} value={student.id}>
                {student.name} ({student.points} điểm)
              </option>
            ))}
          </select>
        </div>
        <table>
          <thead>
            <tr>
              <th>ID</th><th>Gia sư</th><th>Học viên</th><th>Ngày học</th><th>Giờ</th><th>Tiền</th><th>Trạng thái</th><th>Thao tác</th>
            </tr>
          </thead>
          <tbody>
            {sessions.map((session) => (
              <tr key={session.id}>
                <td>{session.id}</td>
                <td>{session.tutor?.name}</td>
                <td>{session.student?.name}</td>
                <td>{session.sessionDate}</td>
                <td>
                  {session.startTime} – {session.endTime} ({session.hours} giờ)
                  {session.extensionCount > 0 && <div className="subtext">Đã thêm {session.extensionCount} lần</div>}
                </td>
                <td>
                  {money(session.status === "COMPLETED" ? session.paidAmount : session.price + session.extensionFee)}
                  {session.status === "COMPLETED" && (
                    <div className="subtext">Dùng {session.pointsUsed}đ · +{session.pointsEarned}đ</div>
                  )}
                </td>
                <td>{STATUS_LABELS[session.status] || session.status}</td>
                <td>
                  <div className="actions">
                    {session.status === "PENDING" && (
                      <button type="button" onClick={() => handleConfirm(session.id)}>Xác nhận</button>
                    )}
                    {(session.status === "PENDING" || session.status === "CONFIRMED") && (
                      <button type="button" className="secondary" onClick={() => openExtend(session)}>Thêm giờ</button>
                    )}
                    {session.status === "CONFIRMED" && (
                      <button type="button" onClick={() => openComplete(session)}>Hoàn thành</button>
                    )}
                    <button type="button" className="secondary" onClick={() => handleViewHistory(session.id)}>Lịch sử</button>
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <div className="card">
        <h3>Báo cáo buổi học</h3>
        <form className="inline-form" onSubmit={handleLoadReport}>
          <label>
            Từ ngày{" "}
            <input
              type="date"
              value={reportRange.from}
              onChange={(e) => setReportRange({ ...reportRange, from: e.target.value })}
            />
          </label>
          <label>
            Đến ngày{" "}
            <input
              type="date"
              value={reportRange.to}
              onChange={(e) => setReportRange({ ...reportRange, to: e.target.value })}
            />
          </label>
          <button type="submit">Xem báo cáo</button>
        </form>
        {report && (
          <div className="report-grid">
            <div className="stat-box">
              <div className="stat-label">Hoàn thành</div>
              <div className="stat-value">{report.completedCount}</div>
            </div>
            <div className="stat-box">
              <div className="stat-label">Đã huỷ</div>
              <div className="stat-value">{report.cancelledCount}</div>
            </div>
            <div className="stat-box">
              <div className="stat-label">Tỷ lệ huỷ</div>
              <div className="stat-value">{report.cancellationRate}%</div>
            </div>
            <div className="stat-box">
              <div className="stat-label">Doanh thu</div>
              <div className="stat-value">{money(report.revenue)}</div>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}
