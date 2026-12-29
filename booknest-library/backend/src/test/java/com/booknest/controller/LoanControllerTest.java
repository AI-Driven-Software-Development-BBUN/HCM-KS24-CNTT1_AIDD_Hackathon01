package com.booknest.controller;

import static org.mockito.Mockito.mock;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.booknest.exception.GlobalExceptionHandler;
import com.booknest.repository.BookRepository;
import com.booknest.repository.LoanRepository;
import com.booknest.repository.MemberRepository;
import com.booknest.service.LoanService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class LoanControllerTest {
  private final LoanRepository loanRepository = mock(LoanRepository.class);
  private final BookRepository bookRepository = mock(BookRepository.class);
  private final MemberRepository memberRepository = mock(MemberRepository.class);
  private final MockMvc mockMvc = MockMvcBuilders
      .standaloneSetup(new LoanController(
          new LoanService(loanRepository, bookRepository, memberRepository, "2026-12-22")))
      .setControllerAdvice(new GlobalExceptionHandler())
      .build();

  @ParameterizedTest
  @ValueSource(strings = {"0", "000", "-1", "1.5", "abc", "1abc", " ", " 1", "+1"})
  void rejectsMemberIdThatIsNotAPositiveWholeNumber(String memberId) throws Exception {
    mockMvc.perform(get("/api/loans").param("memberId", memberId))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("memberId must be a positive whole number"));
  }

  @ParameterizedTest
  @ValueSource(strings = {"99", "9223372036854775808", "99999999999999999999"})
  void returns404ForUnknownMember(String memberId) throws Exception {
    mockMvc.perform(get("/api/loans").param("memberId", memberId))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("Member not found"));
  }

  @Test
  void invalidStatusWinsOverUnknownMember() throws Exception {
    mockMvc.perform(get("/api/loans").param("status", "WRONG").param("memberId", "99"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("Invalid status filter"));
  }

  @Test
  void invalidMemberIdIsRejectedEvenWhenNoLoanMatches() throws Exception {
    mockMvc.perform(get("/api/loans").param("keyword", "zzz").param("memberId", "abc"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("memberId must be a positive whole number"));
  }
}
