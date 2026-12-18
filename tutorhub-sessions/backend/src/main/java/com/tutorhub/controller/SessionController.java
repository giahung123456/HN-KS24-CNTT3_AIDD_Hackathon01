package com.tutorhub.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.tutorhub.dto.CreateSessionRequest;
import com.tutorhub.dto.ExtendSessionRequest;
import com.tutorhub.model.TutoringSession;
import com.tutorhub.service.SessionService;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/sessions")
public class SessionController {
  private final SessionService sessionService;

  public SessionController(SessionService sessionService) {
    this.sessionService = sessionService;
  }

  @GetMapping
  public Map<String, List<TutoringSession>> listSessions(
      @RequestParam(required = false) String status,
      @RequestParam(required = false) String studentId) {
    return Map.of("sessions", sessionService.listSessions(status, studentId));
  }

  @GetMapping("/{id}")
  public Map<String, Object> getSessionDetail(@PathVariable Long id) {
    return sessionService.getSessionDetail(id);
  }

  @PostMapping
  public ResponseEntity<Map<String, TutoringSession>> createSession(@RequestBody CreateSessionRequest request) {
    TutoringSession created = sessionService.createSession(request);
    return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("session", created));
  }

  @PostMapping("/{id}/confirm")
  public Map<String, TutoringSession> confirmSession(@PathVariable Long id) {
    return Map.of("session", sessionService.confirmSession(id));
  }

  @PostMapping("/{id}/extend")
  public Map<String, Object> extendSession(
      @PathVariable Long id,
      @RequestBody(required = false) ExtendSessionRequest request) {
    JsonNode extraHours = request != null ? request.getExtraHours() : null;
    return sessionService.extendSession(id, extraHours);
  }
}
