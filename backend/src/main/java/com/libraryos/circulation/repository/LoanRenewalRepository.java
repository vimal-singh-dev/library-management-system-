package com.libraryos.circulation.repository;

import com.libraryos.circulation.domain.LoanRenewal;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface LoanRenewalRepository extends JpaRepository<LoanRenewal, UUID> {
    List<LoanRenewal> findByLoanIdOrderByRenewedAtDesc(UUID loanId);
}
