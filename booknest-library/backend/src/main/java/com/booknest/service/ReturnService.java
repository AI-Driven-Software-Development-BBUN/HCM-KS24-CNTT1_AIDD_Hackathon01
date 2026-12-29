package com.booknest.service;

import com.booknest.exception.ApiException;
import com.booknest.model.Loan;
import com.booknest.model.LoanStatus;
import com.booknest.model.Member;
import com.booknest.model.ReturnCondition;
import com.booknest.repository.LoanRepository;
import com.booknest.repository.MemberRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReturnService {
  public static final int ON_TIME_BONUS_POINTS = 10;
  public static final int LATE_PENALTY_POINTS = 10;
  /** Returning late by fewer days than this neither adds nor removes points. */
  public static final int PENALTY_FROM_LATE_DAYS = 4;
  public static final int DAMAGE_FEE_PERCENT = 20;

  private final LoanRepository loanRepository;
  private final MemberRepository memberRepository;
  private final LoanService loanService;
  private final EntityManager entityManager;

  public ReturnService(
      LoanRepository loanRepository,
      MemberRepository memberRepository,
      LoanService loanService,
      EntityManager entityManager) {
    this.loanRepository = loanRepository;
    this.memberRepository = memberRepository;
    this.loanService = loanService;
    this.entityManager = entityManager;
  }

  /** Locks the loan row, then the member row, in the same order as RenewalService.renewLoan. */
  @Transactional(isolation = Isolation.READ_COMMITTED)
  public Loan returnLoan(Long loanId, ReturnCondition condition) {
    Loan loan = loanRepository.findByIdForUpdate(loanId)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Loan not found"));
    if (loan.getStatus() != LoanStatus.BORROWED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only BORROWED loans can be returned");
    }
    Member member = loan.getMember();
    // The member was loaded together with the loan, before this lock: re-read it, or the points added by another
    // return that has just committed would be overwritten.
    entityManager.refresh(member, LockModeType.PESSIMISTIC_WRITE);

    LocalDate today = loanService.getToday();
    long lateDays = LateFineCalculator.lateDays(loan.getDueDate(), today);
    int newPoints = Math.max(member.getPoints() + pointsFor(lateDays, condition), 0);
    loan.setStatus(LoanStatus.RETURNED);
    loan.setReturnedDate(today);
    loan.setReturnCondition(condition.name());
    loan.setLateFine(LateFineCalculator.lateFine(loan.getBook().getDailyFine(), loan.getBook().getPrice(), lateDays));
    loan.setDamageFee(damageFee(loan.getBook().getPrice(), condition));
    // The change actually applied: a member with 8 points loses 8, not 10.
    loan.setPointsChange(newPoints - member.getPoints());
    member.setPoints(newPoints);
    memberRepository.save(member);
    return loanRepository.save(loan);
  }

  /** A damaged book earns no bonus but no extra penalty either; the damage itself is charged by damageFee. */
  private static int pointsFor(long lateDays, ReturnCondition condition) {
    if (lateDays >= PENALTY_FROM_LATE_DAYS) {
      return -LATE_PENALTY_POINTS;
    }
    return lateDays == 0 && condition == ReturnCondition.GOOD ? ON_TIME_BONUS_POINTS : 0;
  }

  private static int damageFee(int bookPrice, ReturnCondition condition) {
    return condition == ReturnCondition.MINOR_DAMAGE ? (int) ((long) bookPrice * DAMAGE_FEE_PERCENT / 100) : 0;
  }
}
