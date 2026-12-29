package com.booknest.controller;

import static org.hamcrest.Matchers.startsWith;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.booknest.exception.GlobalExceptionHandler;
import com.booknest.model.Loan;
import com.booknest.model.LoanStatus;
import com.booknest.model.Member;
import com.booknest.repository.BookRepository;
import com.booknest.repository.LoanRepository;
import com.booknest.repository.MemberRepository;
import com.booknest.service.LoanService;
import com.booknest.service.MemberReportService;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class ReportControllerTest {
  private static final String VALID_DATE = "2026-12-21";

  private final LoanRepository loanRepository = mock(LoanRepository.class);
  private final MockMvc mockMvc = MockMvcBuilders
      .standaloneSetup(new ReportController(new MemberReportService(loanRepository,
          new LoanService(loanRepository, mock(BookRepository.class), mock(MemberRepository.class), "2026-12-22"))))
      .setControllerAdvice(new GlobalExceptionHandler())
      .build();

  @Test
  void returnsOneRowPerMember() throws Exception {
    Member member = new Member();
    member.setId(3L);
    member.setFullName("Le Hoang Nam");
    Loan loan = new Loan();
    loan.setMember(member);
    loan.setStatus(LoanStatus.RETURNED);
    loan.setDueDate(LocalDate.parse("2026-12-03"));
    loan.setReturnedDate(LocalDate.parse("2026-12-07"));
    loan.setRenewalFine(16000);
    loan.setLateFine(40000);
    when(loanRepository.findByStatusAndReturnedDateBetween(
        LoanStatus.RETURNED, LocalDate.parse("2026-12-01"), LocalDate.parse(VALID_DATE))).thenReturn(List.of(loan));

    mockMvc.perform(get("/api/reports/members").param("from", "2026-12-01").param("to", VALID_DATE))
        .andExpect(status().isOk())
        .andExpect(content().json("""
            {"members":[{"memberId":3,"memberName":"Le Hoang Nam","returnedCount":1,"lateCount":1,"totalFine":56000}]}
            """, true));
  }

  @ParameterizedTest
  @CsvSource({"/api/reports/members?to=2026-12-21, from", "/api/reports/members?from=2026-12-21, to",
      "/api/reports/members, from", "/api/reports/members?from=&to=2026-12-21, from",
      "/api/reports/members?from=2026-12-21&to=, to"})
  void rejectsMissingDates(String url, String field) throws Exception {
    mockMvc.perform(get(url))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value(startsWith(field + " ")));
  }

  @ParameterizedTest
  @ValueSource(strings = {
      "2026-12-1", "01/12/2026", "20261201", "abc", " 2026-12-01", "2026-12-01 ", "2026-12-01T00:00:00",
      "2026-02-30", "2027-02-29", "2026-13-01", "2026-00-10"})
  void rejectsInvalidDates(String date) throws Exception {
    mockMvc.perform(get("/api/reports/members").param("from", date).param("to", "2030-01-01"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value(startsWith("from ")));
    mockMvc.perform(get("/api/reports/members").param("from", "2020-01-01").param("to", date))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value(startsWith("to ")));
  }

  @Test
  void rejectsFromAfterTo() throws Exception {
    mockMvc.perform(get("/api/reports/members").param("from", "2026-12-22").param("to", VALID_DATE))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("from must not be after to"));
  }

  @ParameterizedTest
  @CsvSource({"2026-12-21, 2026-12-21", "2028-02-29, 2028-03-01"})
  void acceptsValidRangesWithoutData(String from, String to) throws Exception {
    mockMvc.perform(get("/api/reports/members").param("from", from).param("to", to))
        .andExpect(status().isOk())
        .andExpect(content().json("{\"members\":[]}", true));
  }
}
