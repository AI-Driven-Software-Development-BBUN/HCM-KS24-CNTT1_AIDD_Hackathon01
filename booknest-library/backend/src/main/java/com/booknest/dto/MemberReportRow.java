package com.booknest.dto;

/** Loans one member returned within the reported date range. The total excludes damage fees. */
public record MemberReportRow(Long memberId, String memberName, int returnedCount, int lateCount, long totalFine) {}
