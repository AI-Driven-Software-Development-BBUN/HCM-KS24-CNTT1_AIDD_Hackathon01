package com.booknest.controller;

import com.booknest.dto.MemberReportRow;
import com.booknest.service.MemberReportService;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/reports")
public class ReportController {
  private final MemberReportService memberReportService;

  public ReportController(MemberReportService memberReportService) {
    this.memberReportService = memberReportService;
  }

  // Not required here, so that a missing date gets the same 400 body as an invalid one.
  @GetMapping("/members")
  public Map<String, List<MemberReportRow>> summarizeReturns(
      @RequestParam(required = false) String from, @RequestParam(required = false) String to) {
    return Map.of("members", memberReportService.summarizeReturns(from, to));
  }
}
