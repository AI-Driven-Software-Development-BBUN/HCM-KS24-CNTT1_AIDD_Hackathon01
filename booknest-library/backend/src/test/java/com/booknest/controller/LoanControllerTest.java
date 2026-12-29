package com.booknest.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.booknest.exception.GlobalExceptionHandler;
import com.booknest.model.Loan;
import com.booknest.repository.BookRepository;
import com.booknest.repository.LoanRepository;
import com.booknest.repository.MemberRepository;
import com.booknest.service.LoanService;
import java.time.LocalDate;
import java.util.Optional;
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
  void picksUpLoanWithoutRequestBody() throws Exception {
    Loan loan = new Loan();
    loan.setId(1L);
    loan.setBorrowDate(LocalDate.parse("2026-12-22"));
    loan.setDueDate(LocalDate.parse("2027-01-05"));
    when(loanRepository.findById(1L)).thenReturn(Optional.of(loan));
    when(loanRepository.save(any(Loan.class))).thenAnswer(call -> call.getArgument(0));

    mockMvc.perform(post("/api/loans/1/pickup"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.loan.id").value(1))
        .andExpect(jsonPath("$.loan.status").value("BORROWED"));
  }

  @ParameterizedTest
  @ValueSource(strings = {"999", "0", "-1"})
  void returns404WhenPickingUpUnknownLoan(String id) throws Exception {
    mockMvc.perform(post("/api/loans/{id}/pickup", id))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("Loan not found"));
  }

  @ParameterizedTest
  @ValueSource(strings = {"abc", "1.5", "99999999999999999999"})
  void rejectsPickupWithInvalidLoanId(String id) throws Exception {
    mockMvc.perform(post("/api/loans/{id}/pickup", id))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("id has an invalid value"));
  }

  @Test
  void invalidMemberIdIsRejectedEvenWhenNoLoanMatches() throws Exception {
    mockMvc.perform(get("/api/loans").param("keyword", "zzz").param("memberId", "abc"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("memberId must be a positive whole number"));
  }
}
