package com.booknest.controller;

import static org.hamcrest.Matchers.aMapWithSize;
import static org.hamcrest.Matchers.contains;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.booknest.exception.GlobalExceptionHandler;
import com.booknest.model.Book;
import com.booknest.model.Loan;
import com.booknest.model.LoanRenewal;
import com.booknest.model.LoanStatus;
import com.booknest.model.Member;
import com.booknest.repository.BookRepository;
import com.booknest.repository.LoanRenewalRepository;
import com.booknest.repository.LoanRepository;
import com.booknest.repository.MemberRepository;
import com.booknest.service.LoanService;
import com.booknest.service.RenewalService;
import com.fasterxml.jackson.databind.SerializationFeature;
import java.time.LocalDate;
import java.util.List;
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

class RenewalControllerTest {
  private static final String INVALID_DAYS = "extraDays must be a whole number from 1 to 7";

  private final LoanRepository loanRepository = mock(LoanRepository.class);
  private final MemberRepository memberRepository = mock(MemberRepository.class);
  private final LoanRenewalRepository renewalRepository = mock(LoanRenewalRepository.class);
  private final LoanService loanService =
      new LoanService(loanRepository, mock(BookRepository.class), memberRepository, "2026-12-22");
  private final MockMvc mockMvc = MockMvcBuilders
      .standaloneSetup(new RenewalController(
          new RenewalService(loanRepository, memberRepository, renewalRepository, loanService)))
      .setControllerAdvice(new GlobalExceptionHandler())
      .setMessageConverters(new MappingJackson2HttpMessageConverter(new Jackson2ObjectMapperBuilder()
          .featuresToDisable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
          .build()))
      .build();

  private final Loan loan = new Loan();

  @BeforeEach
  void setUpLoan() {
    Book book = new Book();
    book.setDailyFine(5000);
    book.setPrice(160000);
    Member member = new Member();
    member.setId(2L);
    loan.setId(6L);
    loan.setBook(book);
    loan.setMember(member);
    loan.setStatus(LoanStatus.BORROWED);
    loan.setBorrowDate(LocalDate.parse("2026-12-05"));
    loan.setDueDate(LocalDate.parse("2026-12-19"));
    when(loanRepository.findByIdForUpdate(6L)).thenReturn(Optional.of(loan));
    when(loanRepository.existsById(6L)).thenReturn(true);
    when(loanRepository.save(any(Loan.class))).thenAnswer(call -> call.getArgument(0));
  }

  private LoanRenewal renewal(long id, String oldDueDate, String newDueDate, int extraDays, int fine) {
    LoanRenewal renewal = new LoanRenewal();
    renewal.setId(id);
    renewal.setLoan(loan);
    renewal.setOldDueDate(LocalDate.parse(oldDueDate));
    renewal.setNewDueDate(LocalDate.parse(newDueDate));
    renewal.setExtraDays(extraDays);
    renewal.setFine(fine);
    renewal.setRenewedDate(LocalDate.parse("2026-12-22"));
    return renewal;
  }

  private ResultActions renew(String id, String body) throws Exception {
    return mockMvc.perform(
        post("/api/loans/{id}/renew", id).contentType(MediaType.APPLICATION_JSON).content(body));
  }

  @ParameterizedTest
  @ValueSource(ints = {1, 7})
  void renewsWithinTheAllowedRange(int extraDays) throws Exception {
    when(renewalRepository.findByLoanIdOrderByIdAsc(6L))
        .thenReturn(List.of(renewal(1, "2026-12-19", "2026-12-29", 7, 15000)));

    renew("6", "{\"extraDays\":" + extraDays + "}")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.loan.id").value(6))
        .andExpect(jsonPath("$.loan.renewedDays").value(extraDays))
        .andExpect(jsonPath("$.fine").value(15000))
        .andExpect(jsonPath("$.history.length()").value(1));
  }

  @ParameterizedTest
  @ValueSource(strings = {
      "{\"extraDays\":0}", "{\"extraDays\":-1}", "{\"extraDays\":8}", "{\"extraDays\":99999999999}",
      "{\"extraDays\":4294967299}", "{\"extraDays\":2.5}", "{\"extraDays\":3.0}", "{\"extraDays\":\"3\"}",
      "{\"extraDays\":\"abc\"}", "{\"extraDays\":true}", "{\"extraDays\":null}", "{\"extraDays\":[3]}",
      "{\"extraDays\":{}}", "{}", "[]", "3", "null", ""})
  void rejectsInvalidExtraDays(String body) throws Exception {
    renew("6", body)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value(INVALID_DAYS));
    verify(loanRepository, never()).save(any());
  }

  @Test
  void rejectsMalformedJson() throws Exception {
    renew("6", "{\"extraDays\":")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("Invalid JSON payload"));
  }

  @Test
  void validatesInputBeforeLookingUpTheLoan() throws Exception {
    renew("999", "{\"extraDays\":8}").andExpect(status().isBadRequest());
    renew("999", "{\"extraDays\":3}")
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("Loan not found"));
  }

  @Test
  void validatesInputBeforeTheLoanStatus() throws Exception {
    loan.setStatus(LoanStatus.RETURNED);

    renew("6", "{\"extraDays\":\"3\"}").andExpect(status().isBadRequest());
    renew("6", "{\"extraDays\":3}").andExpect(status().isConflict());
  }

  @Test
  void rejectsInvalidLoanId() throws Exception {
    renew("abc", "{\"extraDays\":3}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("id has an invalid value"));
    mockMvc.perform(get("/api/loans/abc/renewals"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("id has an invalid value"));
  }

  @Test
  void listsHistoryWithoutTheNestedLoan() throws Exception {
    when(renewalRepository.findByLoanIdOrderByIdAsc(6L)).thenReturn(List.of(
        renewal(4, "2026-12-19", "2026-12-23", 1, 15000), renewal(5, "2026-12-23", "2026-12-25", 2, 0)));

    mockMvc.perform(get("/api/loans/6/renewals"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.history[*].id").value(contains(4, 5)))
        .andExpect(jsonPath("$.history[0]").value(aMapWithSize(6)))
        .andExpect(jsonPath("$.history[0].oldDueDate").value("2026-12-19"))
        .andExpect(jsonPath("$.history[0].newDueDate").value("2026-12-23"))
        .andExpect(jsonPath("$.history[0].extraDays").value(1))
        .andExpect(jsonPath("$.history[0].fine").value(15000))
        .andExpect(jsonPath("$.history[0].renewedDate").value("2026-12-22"));
  }

  @Test
  void historyIsEmptyForLoanNeverRenewed() throws Exception {
    mockMvc.perform(get("/api/loans/6/renewals"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.history.length()").value(0));
  }

  @Test
  void historyOfUnknownLoanIsNotFound() throws Exception {
    mockMvc.perform(get("/api/loans/999/renewals"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("Loan not found"));
  }
}
