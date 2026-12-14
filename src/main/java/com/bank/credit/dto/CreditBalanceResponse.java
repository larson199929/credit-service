package com.bank.credit.dto;

import com.bank.credit.model.CreditType;
import java.math.BigDecimal;

public record CreditBalanceResponse(
        CreditType type,
        BigDecimal outstandingBalance,
        BigDecimal creditLimit,
        BigDecimal availableCredit) { }