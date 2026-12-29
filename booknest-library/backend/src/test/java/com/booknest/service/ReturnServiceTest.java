package com.booknest.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.booknest.exception.ApiException;
import com.booknest.model.Book;
import com.booknest.model.Loan;
import com.booknest.model.LoanStatus;
import com.booknest.model.Member;
import com.booknest.model.ReturnCondition;
import com.booknest.repository.BookRepository;
import com.booknest.repository.LoanRenewalRepository;
import com.booknest.repository.LoanRepository;
import com.booknest.repository.MemberRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.Optional;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InOrder;
import org.springframework.http.HttpStatus;

class ReturnServiceTest {
  private static final String TODAY = "2026-12-22";

  private final LoanRepository loanRepository = mock(LoanRepository.class);
  private final MemberRepository memberRepository = mock(MemberRepository.class);
  private final EntityManager entityManager = mock(EntityManager.class);
  private final ReturnService service = serviceAt(TODAY);

  private LoanService loanServiceAt(String today) {
    return new LoanService(loanRepository, mock(BookRepository.class), memberRepository, today);
  }

  private ReturnService serviceAt(String today) {
    return new ReturnService(loanRepository, memberRepository, loanServiceAt(today), entityManager);
  }

  @BeforeEach
  void setUpRepositories() {
    when(loanRepository.save(any(Loan.class))).thenAnswer(call -> call.getArgument(0));
    when(memberRepository.save(any(Member.class))).thenAnswer(call -> call.getArgument(0));
  }

  private Loan store(LoanStatus status, String dueDate, int dailyFine, int bookPrice, int points) {
    Book book = new Book();
    book.setDailyFine(dailyFine);
    book.setPrice(bookPrice);
    Member member = new Member();
    member.setId(1L);
    member.setPoints(points);
    Loan loan = new Loan();
    loan.setId(7L);
    loan.setBook(book);
    loan.setMember(member);
    loan.setStatus(status);
    loan.setDueDate(LocalDate.parse(dueDate));
    loan.setBorrowDate(LocalDate.parse(dueDate).minusDays(14));
    when(loanRepository.findById(7L)).thenReturn(Optional.of(loan));
    when(loanRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(loan));
    return loan;
  }

  private Loan storeBorrowed(String dueDate) {
    return store(LoanStatus.BORROWED, dueDate, 5000, 160000, 40);
  }

  @ParameterizedTest
  @CsvSource({
      "2026-12-22, 2026-12-24, 5000, 160000, GOOD, 40, 0, 0, 10, 50",
      "2026-12-22, 2026-12-22, 5000, 160000, GOOD, 40, 0, 0, 10, 50",
      "2026-12-22, 2026-12-21, 5000, 160000, GOOD, 40, 5000, 0, 0, 40",
      "2026-12-22, 2026-12-19, 5000, 160000, GOOD, 40, 15000, 0, 0, 40",
      "2026-12-22, 2026-12-18, 5000, 160000, GOOD, 40, 25000, 0, -10, 30",
      "2026-12-22, 2026-12-18, 5000, 160000, GOOD, 10, 25000, 0, -10, 0",
      "2026-12-22, 2026-12-18, 5000, 160000, GOOD, 0, 25000, 0, 0, 0",
      "2026-12-22, 2026-12-15, 3000, 45000, GOOD, 8, 33000, 0, -8, 0",
      "2026-12-22, 2026-11-30, 3000, 79000, GOOD, 25, 79000, 0, -10, 15",
      "2026-12-22, 2026-12-24, 3000, 86000, MINOR_DAMAGE, 40, 0, 17200, 0, 40",
      "2026-12-22, 2026-12-21, 5000, 160000, MINOR_DAMAGE, 40, 5000, 32000, 0, 40",
      "2026-12-22, 2026-12-18, 5000, 160000, MINOR_DAMAGE, 8, 25000, 32000, -8, 0",
      "2026-12-22, 2026-11-30, 3000, 79000, MINOR_DAMAGE, 25, 79000, 15800, -10, 15",
      "2027-01-02, 2026-12-30, 5000, 160000, GOOD, 40, 15000, 0, 0, 40",
      "2027-03-01, 2027-02-25, 5000, 160000, GOOD, 40, 25000, 0, -10, 30"})
  void chargesFeesAndUpdatesPoints(
      String today, String dueDate, int dailyFine, int bookPrice, ReturnCondition condition, int pointsBefore,
      int lateFine, int damageFee, int pointsChange, int pointsAfter) {
    store(LoanStatus.BORROWED, dueDate, dailyFine, bookPrice, pointsBefore);

    Loan returned = serviceAt(today).returnLoan(7L, condition);

    assertThat(returned.getLateFine()).as("lateFine").isEqualTo(lateFine);
    assertThat(returned.getDamageFee()).as("damageFee").isEqualTo(damageFee);
    assertThat(returned.getPointsChange()).as("pointsChange").isEqualTo(pointsChange);
    assertThat(returned.getMember().getPoints()).as("points").isEqualTo(pointsAfter);
  }

  @ParameterizedTest
  @CsvSource({"99999, 19999", "4, 0", "2000000000, 400000000"})
  void damageFeeIsRoundedDownWithoutOverflow(int bookPrice, int damageFee) {
    store(LoanStatus.BORROWED, TODAY, 5000, bookPrice, 40);

    assertThat(service.returnLoan(7L, ReturnCondition.MINOR_DAMAGE).getDamageFee()).isEqualTo(damageFee);
  }

  @ParameterizedTest
  @EnumSource(ReturnCondition.class)
  void recordsTheReturn(ReturnCondition condition) {
    storeBorrowed("2026-12-24");

    Loan returned = service.returnLoan(7L, condition);

    assertThat(returned.getStatus()).isEqualTo(LoanStatus.RETURNED);
    assertThat(returned.getReturnedDate()).isEqualTo(TODAY);
    assertThat(returned.getReturnCondition()).isEqualTo(condition.name());
    verify(loanRepository).save(returned);
    verify(memberRepository).save(returned.getMember());
  }

  @Test
  void usesTheRenewedDueDateAndKeepsRenewalFields() {
    Loan loan = storeBorrowed("2026-12-29");
    loan.setBorrowDate(LocalDate.parse("2026-12-05"));
    loan.setRenewalCount(1);
    loan.setRenewedDays(7);
    loan.setRenewalFine(15000);

    Loan returned = service.returnLoan(7L, ReturnCondition.GOOD);

    assertThat(returned.getLateFine()).isZero();
    assertThat(returned.getPointsChange()).isEqualTo(10);
    assertThat(returned.getRenewalFine()).isEqualTo(15000);
    assertThat(returned.getRenewalCount()).isEqualTo(1);
    assertThat(returned.getRenewedDays()).isEqualTo(7);
    assertThat(returned.getBorrowDate()).isEqualTo("2026-12-05");
    assertThat(returned.getDueDate()).isEqualTo("2026-12-29");
  }

  @ParameterizedTest
  @EnumSource(value = LoanStatus.class, names = "BORROWED", mode = EnumSource.Mode.EXCLUDE)
  void rejectsWhenNotBorrowed(LoanStatus status) {
    Loan loan = store(status, "2026-12-01", 5000, 160000, 40);

    assertConflict(() -> service.returnLoan(7L, ReturnCondition.GOOD), "Only BORROWED loans can be returned");
    assertThat(loan.getStatus()).isEqualTo(status);
    assertThat(loan.getMember().getPoints()).isEqualTo(40);
    verify(loanRepository, never()).save(any());
    verify(memberRepository, never()).save(any());
  }

  /** Another return of the same member may commit while this one waits for the member lock. */
  @Test
  void addsPointsToTheBalanceReadAfterLocking() {
    Loan loan = storeBorrowed("2026-12-24");
    Member member = loan.getMember();
    doAnswer(call -> {
      member.setPoints(50);
      return null;
    }).when(entityManager).refresh(member, LockModeType.PESSIMISTIC_WRITE);

    service.returnLoan(7L, ReturnCondition.GOOD);

    assertThat(member.getPoints()).isEqualTo(60);
    assertThat(loan.getPointsChange()).isEqualTo(10);
  }

  @Test
  void locksLoanThenMember() {
    Loan loan = storeBorrowed("2026-12-24");

    service.returnLoan(7L, ReturnCondition.GOOD);

    InOrder order = inOrder(loanRepository, entityManager, memberRepository);
    order.verify(loanRepository).findByIdForUpdate(7L);
    order.verify(entityManager).refresh(loan.getMember(), LockModeType.PESSIMISTIC_WRITE);
    order.verify(memberRepository).save(loan.getMember());
  }

  @Test
  void secondReturnIsRejected() {
    Loan loan = storeBorrowed("2026-12-24");
    service.returnLoan(7L, ReturnCondition.GOOD);

    assertConflict(() -> service.returnLoan(7L, ReturnCondition.GOOD), "Only BORROWED loans can be returned");
    assertThat(loan.getMember().getPoints()).isEqualTo(50);
    verify(memberRepository, times(1)).save(any());
  }

  @Test
  void returnedLoanCannotBeRenewedOrPickedUp() {
    Loan loan = storeBorrowed("2026-12-24");
    service.returnLoan(7L, ReturnCondition.GOOD);
    LoanService loanService = loanServiceAt(TODAY);
    RenewalService renewalService =
        new RenewalService(loanRepository, memberRepository, mock(LoanRenewalRepository.class), loanService);

    assertConflict(() -> renewalService.renewLoan(7L, 1), "Only BORROWED loans can be renewed");
    assertConflict(() -> loanService.pickUpLoan(7L), "Only RESERVED loans can be picked up");
    assertThat(loan.getStatus()).isEqualTo(LoanStatus.RETURNED);
  }

  @Test
  void rejectsUnknownLoan() {
    assertThatThrownBy(() -> service.returnLoan(99L, ReturnCondition.GOOD))
        .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND))
        .hasMessage("Loan not found");
  }

  private static void assertConflict(ThrowingCallable call, String message) {
    assertThatThrownBy(call)
        .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT))
        .hasMessage(message);
  }
}
