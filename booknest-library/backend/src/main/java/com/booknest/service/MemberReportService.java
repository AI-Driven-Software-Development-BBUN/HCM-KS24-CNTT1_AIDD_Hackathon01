package com.booknest.service;

import com.booknest.dto.MemberReportRow;
import com.booknest.exception.ApiException;
import com.booknest.model.Loan;
import com.booknest.model.LoanStatus;
import com.booknest.model.Member;
import com.booknest.repository.LoanRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class MemberReportService {
  private final LoanRepository loanRepository;
  private final LoanService loanService;

  public MemberReportService(LoanRepository loanRepository, LoanService loanService) {
    this.loanRepository = loanRepository;
    this.loanService = loanService;
  }

  public List<MemberReportRow> summarizeReturns(String rawFrom, String rawTo) {
    LocalDate from = loanService.parseStrictDate(rawFrom, "from");
    LocalDate to = loanService.parseStrictDate(rawTo, "to");
    if (from.isAfter(to)) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "from must not be after to");
    }
    return loanRepository.findByStatusAndReturnedDateBetween(LoanStatus.RETURNED, from, to).stream()
        .collect(Collectors.groupingBy(loan -> loan.getMember().getId(), TreeMap::new, Collectors.toList()))
        .values().stream()
        .map(MemberReportService::summarize)
        .toList();
  }

  private static MemberReportRow summarize(List<Loan> loans) {
    Member member = loans.get(0).getMember();
    int lateCount = (int) loans.stream()
        .filter(loan -> LateFineCalculator.lateDays(loan.getDueDate(), loan.getReturnedDate()) > 0)
        .count();
    long totalFine = loans.stream().mapToLong(loan -> (long) loan.getRenewalFine() + loan.getLateFine()).sum();
    return new MemberReportRow(member.getId(), member.getFullName(), loans.size(), lateCount, totalFine);
  }
}
