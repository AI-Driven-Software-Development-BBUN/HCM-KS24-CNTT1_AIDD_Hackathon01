package com.booknest.service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** Late fine rules shared by renewing and returning a loan. */
public final class LateFineCalculator {
  /** Late days up to this one cost the daily fine once, later days cost it twice. */
  private static final int SINGLE_RATE_DAYS = 3;

  private LateFineCalculator() {}

  public static long lateDays(LocalDate dueDate, LocalDate today) {
    return Math.max(ChronoUnit.DAYS.between(dueDate, today), 0);
  }

  public static int lateFine(int dailyFine, int bookPrice, long lateDays) {
    long singleRateDays = Math.min(lateDays, SINGLE_RATE_DAYS);
    long doubleRateDays = lateDays - singleRateDays;
    long fine = (singleRateDays + 2 * doubleRateDays) * dailyFine;
    return (int) Math.min(fine, bookPrice);
  }
}
