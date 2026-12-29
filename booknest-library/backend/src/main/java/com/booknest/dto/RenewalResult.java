package com.booknest.dto;

import com.booknest.model.Loan;
import com.booknest.model.LoanRenewal;
import java.util.List;

/** fine is the amount charged for this renewal only; loan.renewalFine is the running total. */
public record RenewalResult(Loan loan, int fine, List<LoanRenewal> history) {}
