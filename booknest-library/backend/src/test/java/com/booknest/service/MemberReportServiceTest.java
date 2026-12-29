package com.booknest.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.booknest.dto.MemberReportRow;
import com.booknest.model.Loan;
import com.booknest.model.LoanStatus;
import com.booknest.model.Member;
import com.booknest.repository.BookRepository;
import com.booknest.repository.LoanRepository;
import com.booknest.repository.MemberRepository;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class MemberReportServiceTest {
  private static final String FROM = "2027-02-01";
  private static final String TO = "2027-02-28";

  private final LoanRepository loanRepository = mock(LoanRepository.class);
  private final MemberReportService service = new MemberReportService(loanRepository,
      new LoanService(loanRepository, mock(BookRepository.class), mock(MemberRepository.class), "2027-03-01"));
  private final List<Loan> loans = new ArrayList<>();

  /** Filters like the real query, so the tests depend on the arguments the service sends. */
  @BeforeEach
  void setUpRepository() {
    when(loanRepository.findByStatusAndReturnedDateBetween(any(), any(), any())).thenAnswer(call -> {
      LocalDate from = call.getArgument(1);
      LocalDate to = call.getArgument(2);
      return loans.stream()
          .filter(l -> l.getStatus() == call.getArgument(0) && l.getReturnedDate() != null)
          .filter(l -> !l.getReturnedDate().isBefore(from) && !l.getReturnedDate().isAfter(to))
          .toList();
    });
  }

  private Loan addReturned(long memberId, String dueDate, String returnedDate, int renewalFine, int lateFine) {
    Member member = new Member();
    member.setId(memberId);
    member.setFullName("Member " + memberId);
    Loan loan = new Loan();
    loan.setMember(member);
    loan.setStatus(LoanStatus.RETURNED);
    loan.setDueDate(LocalDate.parse(dueDate));
    loan.setReturnedDate(LocalDate.parse(returnedDate));
    loan.setRenewalFine(renewalFine);
    loan.setLateFine(lateFine);
    loans.add(loan);
    return loan;
  }

  @Test
  void includesBothEndsOfTheRange() {
    addReturned(1, "2027-03-10", "2027-01-31", 0, 0);
    addReturned(2, "2027-03-10", "2027-02-01", 0, 0);
    addReturned(3, "2027-03-10", "2027-02-28", 0, 0);
    addReturned(4, "2027-03-10", "2027-03-01", 0, 0);

    assertThat(service.summarizeReturns(FROM, TO)).extracting(MemberReportRow::memberId).containsExactly(2L, 3L);
  }

  @Test
  void acceptsAOneDayRange() {
    addReturned(2, "2027-03-10", "2027-02-01", 0, 0);

    assertThat(service.summarizeReturns(FROM, FROM)).hasSize(1);
  }

  @Test
  void groupsLoansByMember() {
    addReturned(5, "2027-02-10", "2027-02-12", 0, 5000);
    addReturned(5, "2027-02-20", "2027-02-15", 0, 0);
    addReturned(5, "2027-02-10", "2027-02-20", 1000, 7000);
    addReturned(6, "2027-02-20", "2027-02-15", 0, 0);

    assertThat(service.summarizeReturns(FROM, TO)).containsExactly(
        new MemberReportRow(5L, "Member 5", 3, 2, 13000),
        new MemberReportRow(6L, "Member 6", 1, 0, 0));
  }

  @Test
  void returningOnTheDueDateIsNotLate() {
    addReturned(1, "2027-02-10", "2027-02-10", 0, 0);
    addReturned(1, "2027-02-10", "2027-02-11", 0, 0);

    assertThat(service.summarizeReturns(FROM, TO).get(0).lateCount()).isEqualTo(1);
  }

  @Test
  void sumsRenewalAndLateFinesOnly() {
    addReturned(3, "2027-02-03", "2027-02-07", 16000, 40000).setDamageFee(9000);

    assertThat(service.summarizeReturns(FROM, TO).get(0).totalFine()).isEqualTo(56000);
  }

  @Test
  void ignoresLoansNotReturned() {
    Loan borrowed = addReturned(1, "2027-02-10", "2027-02-10", 16000, 0);
    borrowed.setStatus(LoanStatus.BORROWED);

    assertThat(service.summarizeReturns(FROM, TO)).isEmpty();
  }

  @Test
  void sortsByMemberId() {
    addReturned(1201, "2027-02-10", "2027-02-05", 0, 0);
    addReturned(3, "2027-02-10", "2027-02-06", 0, 0);
    addReturned(20, "2027-02-10", "2027-02-07", 0, 0);

    assertThat(service.summarizeReturns(FROM, TO))
        .extracting(MemberReportRow::memberId).containsExactly(3L, 20L, 1201L);
  }

  @Test
  void totalFineDoesNotOverflow() {
    addReturned(1, "2027-02-10", "2027-02-12", 0, 2_000_000_000);
    addReturned(1, "2027-02-10", "2027-02-12", 0, 2_000_000_000);
    addReturned(2, "2027-02-10", "2027-02-12", 2_000_000_000, 2_000_000_000);

    assertThat(service.summarizeReturns(FROM, TO))
        .extracting(MemberReportRow::totalFine).containsExactly(4_000_000_000L, 4_000_000_000L);
  }

  @Test
  void returnsEmptyListWhenNothingMatches() {
    assertThat(service.summarizeReturns(FROM, TO)).isEmpty();
  }
}
