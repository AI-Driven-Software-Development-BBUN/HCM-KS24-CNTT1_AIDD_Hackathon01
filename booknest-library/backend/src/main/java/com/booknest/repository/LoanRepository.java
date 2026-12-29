package com.booknest.repository;

import com.booknest.model.Loan;
import com.booknest.model.LoanStatus;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface LoanRepository extends JpaRepository<Loan, Long> {
  List<Loan> findAllByOrderByIdAsc();

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select l from Loan l where l.id = :id")
  Optional<Loan> findByIdForUpdate(Long id);

  List<Loan> findByMemberIdAndStatus(Long memberId, LoanStatus status);

  /** Both ends of the range are included. */
  List<Loan> findByStatusAndReturnedDateBetween(LoanStatus status, LocalDate from, LocalDate to);

  long countByMemberIdAndStatusIn(Long memberId, List<LoanStatus> statuses);
}
