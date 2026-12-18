package com.tutorhub.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalTime;
import org.junit.jupiter.api.Test;

class SessionServiceTest {
  @Test
  void calculateExtraHoursFeeHandlesAllTimeBands() {
    assertEquals(160000, SessionService.calculateExtraHoursFee(160000, LocalTime.of(16, 0), 1));
    assertEquals(450000, SessionService.calculateExtraHoursFee(180000, LocalTime.of(17, 0), 2));
    assertEquals(540000, SessionService.calculateExtraHoursFee(180000, LocalTime.of(18, 0), 2));
    assertEquals(270000, SessionService.calculateExtraHoursFee(180000, LocalTime.of(20, 0), 1));
  }

  @Test
  void calculateMaxPointsFloorsAt30Percent() {
    assertEquals(125, SessionService.calculateMaxPoints(418000));
    assertEquals(150, SessionService.calculateMaxPoints(500000));
    assertEquals(60, SessionService.calculateMaxPoints(200000));
  }

  @Test
  void calculateCancellationRateRoundsHalfUp() {
    assertEquals(0, SessionService.calculateCancellationRate(0, 0));
    assertEquals(13, SessionService.calculateCancellationRate(7, 1));
    assertEquals(25, SessionService.calculateCancellationRate(3, 1));
    assertEquals(67, SessionService.calculateCancellationRate(1, 2));
    assertEquals(33, SessionService.calculateCancellationRate(2, 1));
  }
}
