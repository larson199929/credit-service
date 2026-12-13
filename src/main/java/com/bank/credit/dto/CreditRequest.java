package com.bank.credit.dto;

import com.bank.credit.model.CreditType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.time.LocalDate;

public record CreditRequest(
        @NotBlank String customerId,
        @NotNull CreditType type,
        @Positive BigDecimal amount,
        @Positive BigDecimal creditLimit,
        LocalDate dueDate) { }