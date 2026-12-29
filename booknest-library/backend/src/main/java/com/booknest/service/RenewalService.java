package com.booknest.service;

import com.booknest.dto.RenewalResult;
import com.booknest.exception.ApiException;
import com.booknest.model.Loan;
import com.booknest.model.LoanRenewal;
import com.booknest.model.LoanStatus;
import com.booknest.repository.LoanRenewalRepository;
import com.booknest.repository.LoanRepository;
import com.booknest.repository.MemberRepository;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RenewalService {
  public static final int MAX_EXTRA_DAYS = 7;
  public static final int MAX_RENEWALS_PER_LOAN = 2;
  public static final int MAX_OVERDUE_DAYS = 5;
  public static final int MEMBER_DAY_QUOTA = 10;

  private final LoanRepository loanRepository;
  private final MemberRepository memberRepository;
  private final LoanRenewalRepository renewalRepository;
  private final LoanService loanService;

  public RenewalService(
      LoanRepository loanRepository,
      MemberRepository memberRepository,
      LoanRenewalRepository renewalRepository,
      LoanService loanService) {
    this.loanRepository = loanRepository;
    this.memberRepository = memberRepository;
    this.renewalRepository = renewalRepository;
    this.loanService = loanService;
  }

  /**
   * Locks the loan row, then the member row, so renewals of one member run one after another. READ_COMMITTED lets
   * the quota check see what the previous renewal just committed; MySQL's default would read an older snapshot.
   */
  @Transactional(isolation = Isolation.READ_COMMITTED)
  public RenewalResult renewLoan(Long loanId, int extraDays) {
    Loan loan = loanRepository.findByIdForUpdate(loanId).orElseThrow(RenewalService::loanNotFound);
    memberRepository.findByIdForUpdate(loan.getMember().getId());
    LocalDate today = loanService.getToday();
    LocalDate oldDueDate = loan.getDueDate();
    long overdueDays = LateFineCalculator.lateDays(oldDueDate, today);
    checkRenewable(loan, overdueDays);
    checkMemberQuota(loan.getMember().getId(), extraDays);

    int fine = LateFineCalculator.lateFine(loan.getBook().getDailyFine(), loan.getBook().getPrice(), overdueDays);
    LocalDate newDueDate = (overdueDays > 0 ? today : oldDueDate).plusDays(extraDays);
    loan.setDueDate(newDueDate);
    loan.setRenewalCount(loan.getRenewalCount() + 1);
    loan.setRenewedDays(loan.getRenewedDays() + extraDays);
    loan.setRenewalFine(loan.getRenewalFine() + fine);
    Loan savedLoan = loanRepository.save(loan);

    LoanRenewal renewal = new LoanRenewal();
    renewal.setLoan(savedLoan);
    renewal.setOldDueDate(oldDueDate);
    renewal.setNewDueDate(newDueDate);
    renewal.setExtraDays(extraDays);
    renewal.setFine(fine);
    renewal.setRenewedDate(today);
    renewalRepository.save(renewal);

    return new RenewalResult(savedLoan, fine, renewalRepository.findByLoanIdOrderByIdAsc(loanId));
  }

  public List<LoanRenewal> listRenewals(Long loanId) {
    if (!loanRepository.existsById(loanId)) {
      throw loanNotFound();
    }
    return renewalRepository.findByLoanIdOrderByIdAsc(loanId);
  }

  private void checkRenewable(Loan loan, long overdueDays) {
    if (loan.getStatus() != LoanStatus.BORROWED) {
      throw conflict("Only BORROWED loans can be renewed");
    }
    if (overdueDays > MAX_OVERDUE_DAYS) {
      throw conflict("Loan is " + overdueDays + " days overdue; only loans up to "
          + MAX_OVERDUE_DAYS + " days overdue can be renewed");
    }
    if (loan.getRenewalCount() >= MAX_RENEWALS_PER_LOAN) {
      throw conflict("Loan has already been renewed " + loan.getRenewalCount() + " times");
    }
  }

  /** Counts loans.renewed_days, not history rows: loans imported with the database may have no history. */
  private void checkMemberQuota(Long memberId, int extraDays) {
    int usedDays = loanRepository.findByMemberIdAndStatus(memberId, LoanStatus.BORROWED).stream()
        .mapToInt(Loan::getRenewedDays)
        .sum();
    if (usedDays + extraDays > MEMBER_DAY_QUOTA) {
      throw conflict("Member has used " + usedDays + " of " + MEMBER_DAY_QUOTA + " renewal days; at most "
          + Math.max(MEMBER_DAY_QUOTA - usedDays, 0) + " more can be added");
    }
  }

  private static ApiException conflict(String message) {
    return new ApiException(HttpStatus.CONFLICT, message);
  }

  private static ApiException loanNotFound() {
    return new ApiException(HttpStatus.NOT_FOUND, "Loan not found");
  }
}
