package com.booknest.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.booknest.exception.ApiException;
import com.booknest.model.Book;
import com.booknest.model.Loan;
import com.booknest.model.LoanStatus;
import com.booknest.model.Member;
import com.booknest.repository.BookRepository;
import com.booknest.repository.LoanRepository;
import com.booknest.repository.MemberRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;

class LoanServiceTest {
  private static final String TODAY = "2026-12-22";

  private final LoanRepository loanRepository = mock(LoanRepository.class);
  private final BookRepository bookRepository = mock(BookRepository.class);
  private final MemberRepository memberRepository = mock(MemberRepository.class);
  private final LoanService service = serviceAt(TODAY);

  private LoanService serviceAt(String today) {
    return new LoanService(loanRepository, bookRepository, memberRepository, today);
  }

  @BeforeEach
  void setUpLoans() {
    when(loanRepository.findAllByOrderByIdAsc()).thenReturn(List.of(
        loan(1, "Harry Potter and the Chamber of Secrets", 1, LoanStatus.RESERVED),
        loan(2, "Clean Code", 2, LoanStatus.RESERVED),
        loan(3, "ĐẮC NHÂN TÂM", 1, LoanStatus.BORROWED),
        loan(4, "100% Harry_Fan (Vol. 1)", 2, LoanStatus.BORROWED)));
    for (long memberId : new long[] {1, 2, 3}) {
      when(memberRepository.existsById(memberId)).thenReturn(true);
    }
  }

  private static Loan loan(long id, String title, long memberId, LoanStatus status) {
    Book book = new Book();
    book.setId(id);
    book.setTitle(title);
    Member member = new Member();
    member.setId(memberId);
    Loan loan = new Loan();
    loan.setId(id);
    loan.setBook(book);
    loan.setMember(member);
    loan.setBorrowDate(LocalDate.parse(TODAY));
    loan.setDueDate(LocalDate.parse("2027-01-05"));
    loan.setStatus(status);
    return loan;
  }

  private List<Long> search(String status, String keyword) {
    return search(status, keyword, null);
  }

  private List<Long> search(String status, String keyword, String memberId) {
    return service.listLoans(status, keyword, memberId).stream().map(Loan::getId).toList();
  }

  @ParameterizedTest
  @ValueSource(strings = {"harry", "HARRY", "hArRy"})
  void keywordIgnoresCase(String keyword) {
    assertThat(search(null, keyword)).containsExactly(1L, 4L);
  }

  @ParameterizedTest
  @ValueSource(strings = {" Clean Code", "Clean Code  ", "\tclean code "})
  void keywordIsTrimmedAtBothEnds(String keyword) {
    assertThat(search(null, keyword)).containsExactly(2L);
  }

  @ParameterizedTest
  @NullSource
  @ValueSource(strings = {"", "   ", "\t"})
  void blankKeywordMeansNoSearch(String keyword) {
    assertThat(search(null, keyword)).containsExactly(1L, 2L, 3L, 4L);
  }

  @Test
  void blankKeywordKeepsStatusFilter() {
    assertThat(search("RESERVED", "   ")).containsExactly(1L, 2L);
  }

  @Test
  void keywordIgnoresCaseForVietnameseTitles() {
    assertThat(search(null, "đắc nhân")).containsExactly(3L);
  }

  @Test
  void innerSpacesArePreserved() {
    assertThat(search(null, "clean  code")).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {"%", "_", "(vol. 1)"})
  void specialCharactersAreLiteral(String keyword) {
    assertThat(search(null, keyword)).containsExactly(4L);
  }

  @Test
  void unmatchedKeywordReturnsEmptyList() {
    assertThat(search(null, "zzz")).isEmpty();
  }

  @Test
  void filtersByMember() {
    assertThat(search(null, null, "1")).containsExactly(1L, 3L);
  }

  @Test
  void combinesMemberStatusAndKeyword() {
    assertThat(search("RESERVED", "harry", "1")).containsExactly(1L);
    assertThat(search("RESERVED", "harry", "2")).isEmpty();
    assertThat(search("BORROWED", "harry", "1")).isEmpty();
    assertThat(search("RESERVED", "clean", "1")).isEmpty();
  }

  @ParameterizedTest
  @NullSource
  @ValueSource(strings = "")
  void emptyMemberIdMeansNoFilter(String memberId) {
    assertThat(search(null, null, memberId)).containsExactly(1L, 2L, 3L, 4L);
  }

  @Test
  void leadingZerosAreStillAWholeNumber() {
    assertThat(search(null, null, "001")).containsExactly(1L, 3L);
  }

  @Test
  void memberWithoutLoansGetsEmptyList() {
    assertThat(search(null, null, "3")).isEmpty();
  }

  @Test
  void filtersByMemberIdAboveLongCacheRange() {
    when(memberRepository.existsById(1000L)).thenReturn(true);
    when(loanRepository.findAllByOrderByIdAsc()).thenReturn(List.of(
        loan(500, "Clean Code", 1000, LoanStatus.RESERVED),
        loan(501, "Clean Code", 1001, LoanStatus.RESERVED)));

    assertThat(search(null, null, "1000")).containsExactly(500L);
  }

  private Loan storedLoan(LoanStatus status, String borrowDate) {
    Loan loan = loan(7, "Clean Code", 1, status);
    loan.setBorrowDate(LocalDate.parse(borrowDate));
    when(loanRepository.findById(7L)).thenReturn(Optional.of(loan));
    when(loanRepository.save(any(Loan.class))).thenAnswer(call -> call.getArgument(0));
    return loan;
  }

  private void assertPickupRejected(LoanService service, Loan loan, String message) {
    LoanStatus statusBefore = loan.getStatus();
    assertThatThrownBy(() -> service.pickUpLoan(7L))
        .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT))
        .hasMessage(message);
    assertThat(loan.getStatus()).isEqualTo(statusBefore);
    verify(loanRepository, never()).save(any());
  }

  @ParameterizedTest
  @CsvSource({
      "2026-12-22, 2026-12-22",
      "2026-12-22, 2026-12-21",
      "2026-12-22, 2026-12-20",
      "2027-01-01, 2026-12-30",
      "2027-03-01, 2027-02-27"})
  void picksUpWithinHoldPeriod(String today, String borrowDate) {
    storedLoan(LoanStatus.RESERVED, borrowDate);

    Loan pickedUp = serviceAt(today).pickUpLoan(7L);

    assertThat(pickedUp.getStatus()).isEqualTo(LoanStatus.BORROWED);
    verify(loanRepository).save(pickedUp);
  }

  @ParameterizedTest
  @CsvSource({
      "2026-12-22, 2026-12-23, Loan cannot be picked up before 2026-12-23",
      "2026-12-22, 2026-12-19, Hold period ended on 2026-12-21",
      "2027-01-02, 2026-12-30, Hold period ended on 2027-01-01"})
  void rejectsPickupOutsideHoldPeriod(String today, String borrowDate, String message) {
    Loan loan = storedLoan(LoanStatus.RESERVED, borrowDate);

    assertPickupRejected(serviceAt(today), loan, message);
  }

  @Test
  void pickupOnlyChangesStatus() {
    Loan loan = storedLoan(LoanStatus.RESERVED, "2026-12-20");
    loan.setDueDate(LocalDate.parse("2027-01-03"));

    Loan pickedUp = service.pickUpLoan(7L);

    Loan expected = loan(7, "Clean Code", 1, LoanStatus.BORROWED);
    expected.setBorrowDate(LocalDate.parse("2026-12-20"));
    expected.setDueDate(LocalDate.parse("2027-01-03"));
    assertThat(pickedUp).usingRecursiveComparison().isEqualTo(expected);
  }

  @ParameterizedTest
  @EnumSource(value = LoanStatus.class, names = "RESERVED", mode = EnumSource.Mode.EXCLUDE)
  void rejectsPickupWhenNotReserved(LoanStatus status) {
    Loan loan = storedLoan(status, TODAY);

    assertPickupRejected(service, loan, "Only RESERVED loans can be picked up");
  }

  @Test
  void statusIsCheckedBeforeHoldPeriod() {
    Loan loan = storedLoan(LoanStatus.BORROWED, "2026-12-01");

    assertPickupRejected(service, loan, "Only RESERVED loans can be picked up");
  }

  @Test
  void secondPickupIsRejected() {
    storedLoan(LoanStatus.RESERVED, TODAY);
    service.pickUpLoan(7L);

    assertThatThrownBy(() -> service.pickUpLoan(7L))
        .isInstanceOf(ApiException.class)
        .hasMessage("Only RESERVED loans can be picked up");
  }
}
