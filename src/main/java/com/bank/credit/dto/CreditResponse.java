package com.bank.credit.dto;

import com.bank.credit.model.CreditStatus;
import com.bank.credit.model.CreditType;
import java.math.BigDecimal;
import java.time.LocalDate;

public record CreditResponse(
        String id,
        String customerId,
        CreditType type,
        BigDecimal amount,
        BigDecimal creditLimit,
        BigDecimal outstandingBalance,
        LocalDate dueDate,
        CreditStatus status) { }