package com.booknest.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class LateFineCalculatorTest {
  @ParameterizedTest
  @CsvSource({
      "2026-12-24, 2026-12-22, 0",
      "2026-12-22, 2026-12-22, 0",
      "2026-12-21, 2026-12-22, 1",
      "2026-12-30, 2027-01-02, 3",
      "2027-02-25, 2027-03-01, 4"})
  void countsLateDaysAndNeverGoesNegative(LocalDate dueDate, LocalDate today, long expected) {
    assertThat(LateFineCalculator.lateDays(dueDate, today)).isEqualTo(expected);
  }

  @ParameterizedTest
  @CsvSource({
      "5000, 160000, 0, 0",
      "5000, 160000, 1, 5000",
      "5000, 160000, 2, 10000",
      "5000, 160000, 3, 15000",
      "5000, 160000, 4, 25000",
      "5000, 160000, 5, 35000",
      "4000, 160000, 5, 28000",
      "8000, 240000, 4, 40000",
      "10000, 320000, 5, 70000"})
  void chargesDoubleFromTheFourthLateDay(int dailyFine, int bookPrice, long lateDays, int expected) {
    assertThat(LateFineCalculator.lateFine(dailyFine, bookPrice, lateDays)).isEqualTo(expected);
  }

  @ParameterizedTest
  @CsvSource({
      "5000, 35000, 5, 35000",
      "5000, 30000, 5, 30000",
      "5000, 4000, 1, 4000",
      "1000000, 500000, 100000, 500000"})
  void neverExceedsTheBookPrice(int dailyFine, int bookPrice, long lateDays, int expected) {
    assertThat(LateFineCalculator.lateFine(dailyFine, bookPrice, lateDays)).isEqualTo(expected);
  }
}
