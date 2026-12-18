package com.tutorhub.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.tutorhub.dto.CreateSessionRequest;
import com.tutorhub.exception.ApiException;
import com.tutorhub.model.SessionExtension;
import com.tutorhub.model.SessionStatus;
import com.tutorhub.model.Student;
import com.tutorhub.model.Tutor;
import com.tutorhub.model.TutoringSession;
import com.tutorhub.repository.SessionExtensionRepository;
import com.tutorhub.repository.StudentRepository;
import com.tutorhub.repository.TutorRepository;
import com.tutorhub.repository.TutoringSessionRepository;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SessionService {
  public static final LocalTime OPENING_TIME = LocalTime.of(8, 0);
  public static final LocalTime CLOSING_TIME = LocalTime.of(21, 0);
  public static final int MAX_BOOKED_HOURS = 3;
  public static final int MAX_EXTENSION_COUNT = 2;
  public static final int MAX_EXTRA_HOURS = 2;
  public static final LocalTime EVENING_START = LocalTime.of(18, 0);
  public static final int EVENING_PERCENT = 150;
  public static final int POINT_VALUE_VND = 1000;
  public static final int MAX_POINT_DISCOUNT_PERCENT = 30;
  public static final int EARN_STEP_VND = 10000;

  private final TutoringSessionRepository sessionRepository;
  private final TutorRepository tutorRepository;
  private final StudentRepository studentRepository;
  private final SessionExtensionRepository extensionRepository;
  private final String configuredToday;

  public SessionService(
      TutoringSessionRepository sessionRepository,
      TutorRepository tutorRepository,
      StudentRepository studentRepository,
      SessionExtensionRepository extensionRepository,
      @Value("${tutorhub.today:2026-12-23}") String configuredToday) {
    this.sessionRepository = sessionRepository;
    this.tutorRepository = tutorRepository;
    this.studentRepository = studentRepository;
    this.extensionRepository = extensionRepository;
    this.configuredToday = configuredToday;
  }

  public LocalDate getToday() {
    return LocalDate.parse(configuredToday);
  }

  public LocalDate parseStrictDate(String rawDate, String fieldName) {
    if (rawDate == null || !rawDate.matches("^\\d{4}-\\d{2}-\\d{2}$")) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " must be a valid YYYY-MM-DD date");
    }
    try {
      return LocalDate.parse(rawDate);
    } catch (DateTimeParseException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " is not a valid calendar date");
    }
  }

  public List<Tutor> listTutors() {
    return tutorRepository.findAllByOrderByIdAsc();
  }

  public List<Student> listStudents() {
    return studentRepository.findAllByOrderByIdAsc();
  }

  public List<TutoringSession> listSessions(String statusFilter, String studentIdFilter) {
    SessionStatus status = null;
    if (statusFilter != null && !statusFilter.isEmpty()) {
      try {
        status = SessionStatus.valueOf(statusFilter);
      } catch (IllegalArgumentException ex) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid status filter");
      }
    }

    Long studentId = null;
    if (studentIdFilter != null && !studentIdFilter.isEmpty()) {
      if (!studentIdFilter.matches("^[1-9]\\d{0,17}$")) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "studentId must be a positive integer");
      }
      studentId = Long.parseLong(studentIdFilter);
      if (!studentRepository.existsById(studentId)) {
        throw new ApiException(HttpStatus.NOT_FOUND, "Student not found");
      }
    }

    List<TutoringSession> sessions = sessionRepository.findAllByOrderBySessionDateDescStartTimeAscIdAsc();
    if (status != null) {
      final SessionStatus targetStatus = status;
      sessions = sessions.stream().filter(s -> s.getStatus() == targetStatus).toList();
    }
    if (studentId != null) {
      final Long targetStudentId = studentId;
      sessions = sessions.stream().filter(s -> s.getStudent().getId().equals(targetStudentId)).toList();
    }
    return sessions;
  }

  private TutoringSession findSession(Long sessionId) {
    return sessionRepository.findById(sessionId)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Session not found"));
  }

  public static int ratePercentFor(LocalTime hourStart) {
    return hourStart.isBefore(EVENING_START) ? 100 : EVENING_PERCENT;
  }

  public static int calculateExtraHoursFee(int hourlyRate, LocalTime firstExtraHour, int extraHours) {
    int fee = 0;
    for (int i = 0; i < extraHours; i++) {
      LocalTime hourStart = firstExtraHour.plusHours(i);
      fee += (int) (((long) hourlyRate * ratePercentFor(hourStart)) / 100);
    }
    return fee;
  }

  public static int calculateMaxPoints(int totalAmount) {
    return (int) (((long) totalAmount * MAX_POINT_DISCOUNT_PERCENT) / 100 / POINT_VALUE_VND);
  }

  public static int calculateCancellationRate(long completedCount, long cancelledCount) {
    long total = completedCount + cancelledCount;
    if (total == 0) {
      return 0;
    }
    return (int) ((cancelledCount * 100 * 2 + total) / (2 * total));
  }

  public Map<String, Object> getSessionDetail(Long sessionId) {
    TutoringSession session = findSession(sessionId);
    List<SessionExtension> history = extensionRepository.findBySessionIdOrderByIdAsc(sessionId);
    return Map.of("session", session, "history", history);
  }

  /** Hours of the student's sessions (not CANCELLED) in the Monday-Sunday week of the given date. */
  private int bookedHoursInWeek(Long studentId, LocalDate date, Long ignoredSessionId) {
    LocalDate weekStart = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    LocalDate weekEnd = weekStart.plusDays(6);
    return sessionRepository
        .findByStudentIdAndSessionDateBetweenAndStatusNot(studentId, weekStart, weekEnd, SessionStatus.CANCELLED)
        .stream()
        .filter(s -> !s.getId().equals(ignoredSessionId))
        .mapToInt(TutoringSession::getHours)
        .sum();
  }

  public TutoringSession createSession(CreateSessionRequest request) {
    if (request == null || request.getTutorId() == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "tutorId is required");
    }
    if (request.getStudentId() == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "studentId is required");
    }
    Tutor tutor = tutorRepository.findById(request.getTutorId())
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Tutor not found"));
    Student student = studentRepository.findById(request.getStudentId())
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Student not found"));
    LocalDate sessionDate = parseStrictDate(request.getSessionDate(), "sessionDate");
    if (sessionDate.isBefore(getToday())) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "sessionDate cannot be in the past");
    }
    String rawStart = request.getStartTime();
    if (rawStart == null || !rawStart.matches("^\\d{2}:00$")) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "startTime must be a whole hour HH:00");
    }
    LocalTime startTime;
    try {
      startTime = LocalTime.parse(rawStart);
    } catch (DateTimeParseException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "startTime is not a valid time");
    }
    Integer hours = request.getHours();
    if (hours == null || hours < 1 || hours > MAX_BOOKED_HOURS) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "hours must be 1, 2 or 3");
    }
    if (startTime.isBefore(OPENING_TIME) || startTime.getHour() + hours > CLOSING_TIME.getHour()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "A session must be between 08:00 and 21:00");
    }
    if (!sessionRepository.findByTutorIdAndSessionDateAndStatusNot(
        tutor.getId(), sessionDate, SessionStatus.CANCELLED).isEmpty()) {
      throw new ApiException(HttpStatus.CONFLICT, "Tutor already has a session on this date");
    }
    if (!sessionRepository.findByStudentIdAndSessionDateAndStatusNot(
        student.getId(), sessionDate, SessionStatus.CANCELLED).isEmpty()) {
      throw new ApiException(HttpStatus.CONFLICT, "Student already has a session on this date");
    }
    if (bookedHoursInWeek(student.getId(), sessionDate, -1L) + hours > student.getWeeklyHourLimit()) {
      throw new ApiException(HttpStatus.CONFLICT, "Student weekly hour limit exceeded");
    }

    TutoringSession session = new TutoringSession();
    session.setTutor(tutor);
    session.setStudent(student);
    session.setSessionDate(sessionDate);
    session.setStartTime(startTime);
    session.setHours(hours);
    session.setPrice(hours * tutor.getHourlyRate());
    session.setStatus(SessionStatus.PENDING);
    return sessionRepository.save(session);
  }

  public TutoringSession confirmSession(Long sessionId) {
    TutoringSession session = findSession(sessionId);
    if (session.getStatus() != SessionStatus.PENDING) {
      throw new ApiException(HttpStatus.CONFLICT, "Only PENDING sessions can be confirmed");
    }
    if (session.getSessionDate().isBefore(getToday())) {
      throw new ApiException(HttpStatus.CONFLICT, "The session date has already passed");
    }
    session.setStatus(SessionStatus.CONFIRMED);
    return sessionRepository.save(session);
  }

  @Transactional
  public Map<String, Object> extendSession(Long sessionId, JsonNode extraHoursNode) {
    if (extraHoursNode == null || !extraHoursNode.isIntegralNumber() || !extraHoursNode.canConvertToInt()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "extraHours must be 1 or 2");
    }
    int extraHours = extraHoursNode.intValue();
    if (extraHours < 1 || extraHours > MAX_EXTRA_HOURS) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "extraHours must be 1 or 2");
    }

    TutoringSession session = findSession(sessionId);
    if (session.getStatus() != SessionStatus.PENDING && session.getStatus() != SessionStatus.CONFIRMED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only PENDING or CONFIRMED sessions can be extended");
    }
    LocalDate today = getToday();
    if (session.getSessionDate().isBefore(today)) {
      throw new ApiException(HttpStatus.CONFLICT, "The session date has already passed");
    }
    if (session.getExtensionCount() >= MAX_EXTENSION_COUNT) {
      throw new ApiException(HttpStatus.CONFLICT, "Maximum extension limit (2) reached");
    }

    LocalTime oldEndTime = session.getEndTime();
    int newEndHour = oldEndTime.getHour() + extraHours;
    if (newEndHour > CLOSING_TIME.getHour() || (newEndHour == CLOSING_TIME.getHour() && oldEndTime.getMinute() > 0)) {
      throw new ApiException(HttpStatus.CONFLICT, "The session must end by 21:00");
    }
    LocalTime newEndTime = oldEndTime.plusHours(extraHours);

    Student student = session.getStudent();
    int weekHours = bookedHoursInWeek(student.getId(), session.getSessionDate(), session.getId());
    if (weekHours + session.getHours() + extraHours > student.getWeeklyHourLimit()) {
      throw new ApiException(HttpStatus.CONFLICT, "Student weekly hour limit exceeded");
    }

    int fee = calculateExtraHoursFee(session.getTutor().getHourlyRate(), oldEndTime, extraHours);
    session.setHours(session.getHours() + extraHours);
    session.setExtensionCount(session.getExtensionCount() + 1);
    session.setExtensionFee(session.getExtensionFee() + fee);
    TutoringSession saved = sessionRepository.save(session);

    SessionExtension log = new SessionExtension();
    log.setSessionId(sessionId);
    log.setOldEndTime(oldEndTime);
    log.setNewEndTime(newEndTime);
    log.setExtraHours(extraHours);
    log.setFee(fee);
    log.setCreatedDate(today);
    extensionRepository.save(log);

    List<SessionExtension> history = extensionRepository.findBySessionIdOrderByIdAsc(sessionId);
    return Map.of("session", saved, "fee", fee, "history", history);
  }

  @Transactional
  public Map<String, Object> completeSession(Long sessionId, JsonNode pointsUsedNode, JsonNode actualHoursNode) {
    int pointsUsed = 0;
    if (pointsUsedNode != null && !pointsUsedNode.isNull()) {
      if (!pointsUsedNode.isIntegralNumber() || !pointsUsedNode.canConvertToInt()) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "pointsUsed must be a non-negative integer");
      }
      pointsUsed = pointsUsedNode.intValue();
      if (pointsUsed < 0) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "pointsUsed must be a non-negative integer");
      }
    }

    Integer actualHours = null;
    if (actualHoursNode != null && !actualHoursNode.isNull()) {
      if (!actualHoursNode.isIntegralNumber() || !actualHoursNode.canConvertToInt()) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "actualHours must be a positive integer");
      }
      actualHours = actualHoursNode.intValue();
      if (actualHours < 1) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "actualHours must be at least 1");
      }
    }

    TutoringSession session = findSession(sessionId);
    if (session.getStatus() != SessionStatus.CONFIRMED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only CONFIRMED sessions can be completed");
    }
    LocalDate today = getToday();
    if (session.getSessionDate().isAfter(today)) {
      throw new ApiException(HttpStatus.CONFLICT, "Cannot complete a session before its scheduled date");
    }
    if (actualHours != null && actualHours > session.getHours()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "actualHours cannot exceed booked session hours");
    }

    boolean shortenedByTutor = actualHours != null && actualHours < session.getHours();
    int effectivePrice = shortenedByTutor ? actualHours * session.getTutor().getHourlyRate() : session.getPrice();
    int effectiveExtensionFee = shortenedByTutor ? 0 : session.getExtensionFee();
    int totalAmount = effectivePrice + effectiveExtensionFee;

    int maxPoints = calculateMaxPoints(totalAmount);
    if (pointsUsed > maxPoints) {
      throw new ApiException(HttpStatus.CONFLICT, "pointsUsed exceeds maximum allowed (" + maxPoints + ")");
    }
    Student student = session.getStudent();
    if (pointsUsed > student.getPoints()) {
      throw new ApiException(HttpStatus.CONFLICT, "Student does not have enough points");
    }

    int paidAmount = totalAmount - pointsUsed * POINT_VALUE_VND;
    int pointsEarned = paidAmount / EARN_STEP_VND;
    int updatedStudentPoints = student.getPoints() - pointsUsed + pointsEarned;

    if (shortenedByTutor) {
      session.setHours(actualHours);
      session.setPrice(effectivePrice);
      session.setExtensionFee(0);
    }
    session.setPointsUsed(pointsUsed);
    session.setPaidAmount(paidAmount);
    session.setPointsEarned(pointsEarned);
    session.setStatus(SessionStatus.COMPLETED);
    session.setCompletedDate(today);

    student.setPoints(updatedStudentPoints);
    studentRepository.save(student);
    TutoringSession saved = sessionRepository.save(session);

    return Map.of("session", saved, "studentPoints", updatedStudentPoints);
  }

  public Map<String, Object> getReport(String fromRaw, String toRaw) {
    LocalDate from = parseStrictDate(fromRaw, "from");
    LocalDate to = parseStrictDate(toRaw, "to");
    if (from.isAfter(to)) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "from date cannot be after to date");
    }

    List<TutoringSession> sessions = sessionRepository.findBySessionDateBetween(from, to);
    long completedCount = 0;
    long cancelledCount = 0;
    long revenue = 0;
    for (TutoringSession s : sessions) {
      if (s.getStatus() == SessionStatus.COMPLETED) {
        completedCount++;
        revenue += s.getPaidAmount();
      } else if (s.getStatus() == SessionStatus.CANCELLED) {
        cancelledCount++;
      }
    }

    int cancellationRate = calculateCancellationRate(completedCount, cancelledCount);
    return Map.of(
        "from", from.toString(),
        "to", to.toString(),
        "completedCount", completedCount,
        "cancelledCount", cancelledCount,
        "cancellationRate", cancellationRate,
        "revenue", revenue);
  }
}
