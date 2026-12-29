package com.booknest.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.booknest.exception.GlobalExceptionHandler;
import com.booknest.model.Book;
import com.booknest.model.Loan;
import com.booknest.model.LoanStatus;
import com.booknest.model.Member;
import com.booknest.repository.BookRepository;
import com.booknest.repository.LoanRepository;
import com.booknest.repository.MemberRepository;
import com.booknest.service.LoanService;
import com.booknest.service.ReturnService;
import com.fasterxml.jackson.databind.SerializationFeature;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class ReturnControllerTest {
  private static final String INVALID_CONDITION = "condition must be GOOD or MINOR_DAMAGE";

  private final LoanRepository loanRepository = mock(LoanRepository.class);
  private final MemberRepository memberRepository = mock(MemberRepository.class);
  private final LoanService loanService =
      new LoanService(loanRepository, mock(BookRepository.class), memberRepository, "2026-12-22");
  private final MockMvc mockMvc = MockMvcBuilders
      .standaloneSetup(new ReturnController(
          new ReturnService(loanRepository, memberRepository, loanService, mock(EntityManager.class))))
      .setControllerAdvice(new GlobalExceptionHandler())
      .setMessageConverters(new MappingJackson2HttpMessageConverter(new Jackson2ObjectMapperBuilder()
          .featuresToDisable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
          .build()))
      .build();

  private final Loan loan = new Loan();

  @BeforeEach
  void setUpLoan() {
    Book book = new Book();
    book.setDailyFine(3000);
    book.setPrice(45000);
    Member member = new Member();
    member.setId(5L);
    member.setPoints(8);
    loan.setId(7L);
    loan.setBook(book);
    loan.setMember(member);
    loan.setStatus(LoanStatus.BORROWED);
    loan.setBorrowDate(LocalDate.parse("2026-12-01"));
    loan.setDueDate(LocalDate.parse("2026-12-15"));
    when(loanRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(loan));
    when(loanRepository.save(any(Loan.class))).thenAnswer(call -> call.getArgument(0));
  }

  private ResultActions returnLoan(String id, String body) throws Exception {
    return mockMvc.perform(
        post("/api/loans/{id}/return", id).contentType(MediaType.APPLICATION_JSON).content(body));
  }

  @Test
  void returnsTheUpdatedLoanAndMemberPoints() throws Exception {
    returnLoan("7", "{\"condition\":\"MINOR_DAMAGE\"}")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.loan.id").value(7))
        .andExpect(jsonPath("$.loan.status").value("RETURNED"))
        .andExpect(jsonPath("$.loan.returnedDate").value("2026-12-22"))
        .andExpect(jsonPath("$.loan.returnCondition").value("MINOR_DAMAGE"))
        .andExpect(jsonPath("$.loan.lateFine").value(33000))
        .andExpect(jsonPath("$.loan.damageFee").value(9000))
        .andExpect(jsonPath("$.loan.pointsChange").value(-8))
        .andExpect(jsonPath("$.loan.member.points").value(0));
  }

  @Test
  void conditionDefaultsToGoodWithoutABody() throws Exception {
    mockMvc.perform(post("/api/loans/7/return"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.loan.returnCondition").value("GOOD"));
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "{}", "{\"condition\":null}", "{\"condition\":\"GOOD\"}"})
  void conditionDefaultsToGood(String body) throws Exception {
    returnLoan("7", body)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.loan.returnCondition").value("GOOD"))
        .andExpect(jsonPath("$.loan.damageFee").value(0));
  }

  @ParameterizedTest
  @ValueSource(strings = {
      "{\"condition\":\"\"}", "{\"condition\":\"good\"}", "{\"condition\":\" GOOD\"}", "{\"condition\":\"LOST\"}",
      "{\"condition\":1}", "{\"condition\":true}", "{\"condition\":[\"GOOD\"]}", "{\"condition\":{}}",
      "\"GOOD\"", "[]", "null"})
  void rejectsInvalidCondition(String body) throws Exception {
    returnLoan("7", body)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value(INVALID_CONDITION));
    verify(loanRepository, never()).save(any());
  }

  @Test
  void rejectsMalformedJson() throws Exception {
    returnLoan("7", "{\"condition\":")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("Invalid JSON payload"));
  }

  @Test
  void validatesInputBeforeLookingUpTheLoan() throws Exception {
    returnLoan("999", "{\"condition\":\"LOST\"}").andExpect(status().isBadRequest());
    returnLoan("999", "{\"condition\":\"GOOD\"}")
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("Loan not found"));
  }

  @Test
  void validatesInputBeforeTheLoanStatus() throws Exception {
    loan.setStatus(LoanStatus.RETURNED);

    returnLoan("7", "{\"condition\":\"LOST\"}").andExpect(status().isBadRequest());
    returnLoan("7", "{\"condition\":\"GOOD\"}")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("Only BORROWED loans can be returned"));
  }

  @Test
  void rejectsInvalidLoanId() throws Exception {
    returnLoan("abc", "{}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("id has an invalid value"));
  }
}
