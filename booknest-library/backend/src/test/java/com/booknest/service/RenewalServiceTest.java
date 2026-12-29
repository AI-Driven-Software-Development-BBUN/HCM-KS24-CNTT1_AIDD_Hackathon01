package com.booknest.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.booknest.dto.RenewalResult;
import com.booknest.exception.ApiException;
import com.booknest.model.Book;
import com.booknest.model.Loan;
import com.booknest.model.LoanRenewal;
import com.booknest.model.LoanStatus;
import com.booknest.model.Member;
import com.booknest.repository.BookRepository;
import com.booknest.repository.LoanRenewalRepository;
import com.booknest.repository.LoanRepository;
import com.booknest.repository.MemberRepository;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InOrder;
import org.springframework.http.HttpStatus;

class RenewalServiceTest {
  private static final String TODAY = "2026-12-22";
  private static final long MEMBER = 1;
  private static final long OTHER_MEMBER = 2;

  private final LoanRepository loanRepository = mock(LoanRepository.class);
  private final MemberRepository memberRepository = mock(MemberRepository.class);
  private final LoanRenewalRepository renewalRepository = mock(LoanRenewalRepository.class);
  private final RenewalService service = serviceAt(TODAY);

  private final List<Loan> storedLoans = new ArrayList<>();
  private final List<LoanRenewal> storedRenewals = new ArrayList<>();

  private RenewalService serviceAt(String today) {
    LoanService loanService =
        new LoanService(loanRepository, mock(BookRepository.class), memberRepository, today);
    return new RenewalService(loanRepository, memberRepository, renewalRepository, loanService);
  }

  /** The repositories filter by the arguments they receive, so passing a wrong one changes the result. */
  @BeforeEach
  void setUpRepositories() {
    when(loanRepository.findByIdForUpdate(anyLong())).thenAnswer(call -> findStored(call.getArgument(0)));
    when(loanRepository.existsById(anyLong())).thenAnswer(call -> findStored(call.getArgument(0)).isPresent());
    when(loanRepository.save(any(Loan.class))).thenAnswer(call -> call.getArgument(0));
    when(loanRepository.findByMemberIdAndStatus(anyLong(), any())).thenAnswer(call -> storedLoans.stream()
        .filter(l -> l.getMember().getId().equals(call.getArgument(0)) && l.getStatus() == call.getArgument(1))
        .toList());
    when(renewalRepository.save(any(LoanRenewal.class))).thenAnswer(call -> {
      storedRenewals.add(call.getArgument(0));
      return call.getArgument(0);
    });
    when(renewalRepository.findByLoanIdOrderByIdAsc(anyLong())).thenAnswer(call -> storedRenewals.stream()
        .filter(r -> r.getLoan().getId().equals(call.getArgument(0)))
        .toList());
  }

  private Optional<Loan> findStored(long id) {
    return storedLoans.stream().filter(l -> l.getId() == id).findFirst();
  }

  private Loan store(long id, long memberId, LoanStatus status, String dueDate, int renewalCount, int renewedDays) {
    Book book = new Book();
    book.setDailyFine(5000);
    book.setPrice(160000);
    Member member = new Member();
    member.setId(memberId);
    member.setPoints(40);
    Loan loan = new Loan();
    loan.setId(id);
    loan.setBook(book);
    loan.setMember(member);
    loan.setStatus(status);
    loan.setDueDate(LocalDate.parse(dueDate));
    loan.setBorrowDate(LocalDate.parse(dueDate).minusDays(14));
    loan.setRenewalCount(renewalCount);
    loan.setRenewedDays(renewedDays);
    storedLoans.add(loan);
    return loan;
  }

  private Loan storeBorrowed(String dueDate) {
    return store(7, MEMBER, LoanStatus.BORROWED, dueDate, 0, 0);
  }

  private void assertRejected(Loan loan, int extraDays, String message) {
    LocalDate dueDate = loan.getDueDate();
    int renewalCount = loan.getRenewalCount();
    int renewedDays = loan.getRenewedDays();
    assertThatThrownBy(() -> service.renewLoan(loan.getId(), extraDays))
        .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT))
        .hasMessage(message);
    assertThat(loan.getDueDate()).isEqualTo(dueDate);
    assertThat(loan.getRenewalCount()).isEqualTo(renewalCount);
    assertThat(loan.getRenewedDays()).isEqualTo(renewedDays);
    assertThat(loan.getRenewalFine()).isZero();
    verify(loanRepository, never()).save(any());
    assertThat(storedRenewals).isEmpty();
  }

  @ParameterizedTest
  @CsvSource({
      "2026-12-22, 2026-12-24, 3, 2026-12-27, 0",
      "2026-12-22, 2026-12-22, 1, 2026-12-23, 0",
      "2026-12-22, 2026-12-21, 1, 2026-12-23, 5000",
      "2026-12-22, 2026-12-19, 7, 2026-12-29, 15000",
      "2026-12-22, 2026-12-18, 2, 2026-12-24, 25000",
      "2026-12-22, 2026-12-17, 1, 2026-12-23, 35000",
      "2026-12-22, 2026-12-30, 7, 2027-01-06, 0",
      "2027-01-02, 2026-12-30, 3, 2027-01-05, 15000",
      "2027-03-01, 2027-02-25, 1, 2027-03-02, 25000"})
  void setsNewDueDateAndFine(String today, String dueDate, int extraDays, LocalDate newDueDate, int fine) {
    storeBorrowed(dueDate);

    RenewalResult result = serviceAt(today).renewLoan(7L, extraDays);

    assertThat(result.loan().getDueDate()).isEqualTo(newDueDate);
    assertThat(result.fine()).isEqualTo(fine);
    assertThat(result.loan().getRenewalFine()).isEqualTo(fine);
    verify(loanRepository).save(result.loan());
  }

  @Test
  void fineIsCappedAtTheBookPrice() {
    storeBorrowed("2026-12-17").getBook().setPrice(30000);

    assertThat(service.renewLoan(7L, 1).fine()).isEqualTo(30000);
  }

  @Test
  void accumulatesOnSecondRenewal() {
    Loan loan = store(7, MEMBER, LoanStatus.BORROWED, "2026-12-21", 1, 4);
    loan.setRenewalFine(5000);

    RenewalResult result = service.renewLoan(7L, 3);

    assertThat(result.loan().getRenewalCount()).isEqualTo(2);
    assertThat(result.loan().getRenewedDays()).isEqualTo(7);
    assertThat(result.loan().getRenewalFine()).isEqualTo(10000);
    assertThat(result.fine()).isEqualTo(5000);
  }

  @Test
  void overdueDaysDoNotCountAsRenewedDays() {
    storeBorrowed("2026-12-17");

    Loan renewed = service.renewLoan(7L, 1).loan();

    assertThat(renewed.getRenewedDays()).isEqualTo(1);
    assertThat(renewed.getRenewalCount()).isEqualTo(1);
  }

  @Test
  void keepsOtherFieldsUnchanged() {
    storeBorrowed("2026-12-19");

    Loan renewed = service.renewLoan(7L, 7).loan();

    assertThat(renewed.getBorrowDate()).isEqualTo("2026-12-05");
    assertThat(renewed.getStatus()).isEqualTo(LoanStatus.BORROWED);
    assertThat(renewed.getLateFine()).isZero();
    assertThat(renewed.getPointsChange()).isZero();
    assertThat(renewed.getMember().getPoints()).isEqualTo(40);
  }

  @Test
  void recordsDueDateBeforeTheChange() {
    storeBorrowed("2026-12-19");

    RenewalResult result = service.renewLoan(7L, 7);

    assertThat(result.history()).singleElement().satisfies(entry -> {
      assertThat(entry.getOldDueDate()).isEqualTo("2026-12-19");
      assertThat(entry.getNewDueDate()).isEqualTo("2026-12-29");
      assertThat(entry.getExtraDays()).isEqualTo(7);
      assertThat(entry.getFine()).isEqualTo(15000);
      assertThat(entry.getRenewedDate()).isEqualTo(TODAY);
    });
    assertThat(service.listRenewals(7L)).isEqualTo(result.history());
  }

  @Test
  void listsOnlyRenewalsOfTheRequestedLoan() {
    storeBorrowed("2026-12-24");
    store(8, OTHER_MEMBER, LoanStatus.BORROWED, "2026-12-25", 0, 0);
    service.renewLoan(7L, 1);
    service.renewLoan(8L, 2);

    assertThat(service.listRenewals(8L)).extracting(LoanRenewal::getExtraDays).containsExactly(2);
  }

  @ParameterizedTest
  @CsvSource({"7, 3", "0, 7"})
  void allowsRenewalUpToTheMemberQuota(int daysOnOtherLoan, int extraDays) {
    storeBorrowed("2026-12-24");
    store(8, MEMBER, LoanStatus.BORROWED, "2026-12-29", 2, daysOnOtherLoan);

    assertThat(service.renewLoan(7L, extraDays).loan().getRenewedDays()).isEqualTo(extraDays);
  }

  @Test
  void rejectsRenewalAboveTheMemberQuota() {
    Loan loan = storeBorrowed("2026-12-24");
    store(8, MEMBER, LoanStatus.BORROWED, "2026-12-29", 2, 7);

    assertRejected(loan, 4, "Member has used 7 of 10 renewal days; at most 3 more can be added");
  }

  @Test
  void quotaIncludesTheRenewedLoanItself() {
    Loan loan = store(7, MEMBER, LoanStatus.BORROWED, "2026-12-24", 1, 5);

    assertRejected(loan, 6, "Member has used 5 of 10 renewal days; at most 5 more can be added");
    assertThat(service.renewLoan(7L, 5).loan().getRenewedDays()).isEqualTo(10);
  }

  @Test
  void quotaSumsEveryBorrowedLoanOfTheMember() {
    Loan loan = storeBorrowed("2026-12-24");
    store(8, MEMBER, LoanStatus.BORROWED, "2026-12-29", 1, 4);
    store(9, MEMBER, LoanStatus.BORROWED, "2026-12-29", 1, 3);

    assertRejected(loan, 4, "Member has used 7 of 10 renewal days; at most 3 more can be added");
  }

  @Test
  void quotaIgnoresFinishedLoansAndOtherMembers() {
    storeBorrowed("2026-12-24");
    store(8, MEMBER, LoanStatus.RETURNED, "2026-12-01", 1, 7);
    store(9, MEMBER, LoanStatus.CANCELLED, "2026-12-01", 1, 7);
    store(10, OTHER_MEMBER, LoanStatus.BORROWED, "2026-12-29", 1, 7);

    assertThat(service.renewLoan(7L, 7).loan().getRenewedDays()).isEqualTo(7);
  }

  @Test
  void quotaMessageNeverOffersNegativeDays() {
    Loan loan = storeBorrowed("2026-12-24");
    store(8, MEMBER, LoanStatus.BORROWED, "2026-12-29", 2, 12);

    assertRejected(loan, 1, "Member has used 12 of 10 renewal days; at most 0 more can be added");
  }

  @ParameterizedTest
  @EnumSource(value = LoanStatus.class, names = "BORROWED", mode = EnumSource.Mode.EXCLUDE)
  void rejectsWhenNotBorrowed(LoanStatus status) {
    assertRejected(store(7, MEMBER, status, "2026-12-24", 0, 0), 3, "Only BORROWED loans can be renewed");
  }

  @ParameterizedTest
  @CsvSource({"2026-12-16, 6", "2026-11-30, 22"})
  void rejectsWhenMoreThanFiveDaysOverdue(String dueDate, int overdueDays) {
    assertRejected(storeBorrowed(dueDate), 3,
        "Loan is " + overdueDays + " days overdue; only loans up to 5 days overdue can be renewed");
  }

  @Test
  void allowsSecondRenewalButRejectsThird() {
    storeBorrowed("2026-12-24");
    service.renewLoan(7L, 1);
    service.renewLoan(7L, 1);

    assertThatThrownBy(() -> service.renewLoan(7L, 1))
        .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT))
        .hasMessage("Loan has already been renewed 2 times");
    assertThat(storedRenewals).hasSize(2);
  }

  @Test
  void checksStatusBeforeOtherRules() {
    assertRejected(store(7, MEMBER, LoanStatus.RETURNED, "2026-11-30", 2, 7), 3,
        "Only BORROWED loans can be renewed");
  }

  @Test
  void checksOverdueBeforeRenewalCount() {
    assertRejected(store(7, MEMBER, LoanStatus.BORROWED, "2026-12-16", 2, 7), 3,
        "Loan is 6 days overdue; only loans up to 5 days overdue can be renewed");
  }

  @Test
  void checksRenewalCountBeforeQuota() {
    assertRejected(store(7, MEMBER, LoanStatus.BORROWED, "2026-12-24", 2, 10), 3,
        "Loan has already been renewed 2 times");
  }

  /** Without the member lock two loans could pass the quota check together; the order prevents deadlocks. */
  @Test
  void locksLoanThenMemberBeforeReadingTheQuota() {
    storeBorrowed("2026-12-24");

    service.renewLoan(7L, 1);

    InOrder order = inOrder(loanRepository, memberRepository);
    order.verify(loanRepository).findByIdForUpdate(7L);
    order.verify(memberRepository).findByIdForUpdate(MEMBER);
    order.verify(loanRepository).findByMemberIdAndStatus(MEMBER, LoanStatus.BORROWED);
  }

  @Test
  void rejectsUnknownLoan() {
    assertThatThrownBy(() -> service.renewLoan(99L, 3))
        .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND))
        .hasMessage("Loan not found");
    assertThatThrownBy(() -> service.listRenewals(99L))
        .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND))
        .hasMessage("Loan not found");
  }
}
