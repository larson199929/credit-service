package com.bank.credit.mapper;

import com.bank.credit.dto.CreditBalanceResponse;
import com.bank.credit.dto.CreditRequest;
import com.bank.credit.dto.CreditResponse;
import com.bank.credit.model.Credit;
import com.bank.credit.model.CreditType;

public final class CreditMapper {

    private CreditMapper() { }

    public static Credit toEntity(CreditRequest request) {
        return Credit.builder()
                .customerId(request.customerId())
                .type(request.type())
                .amount(request.amount())
                .creditLimit(request.creditLimit())
                .dueDate(request.dueDate())
                .build();
    }

    public static CreditResponse toResponse(Credit credit) {
        return new CreditResponse(
                credit.getId(),
                credit.getCustomerId(),
                credit.getType(),
                credit.getAmount(),
                credit.getCreditLimit(),
                credit.getOutstandingBalance(),
                credit.getDueDate(),
                credit.getStatus());
    }

    public static CreditBalanceResponse toBalance(Credit credit) {
        boolean isCard = credit.getType() == CreditType.CREDIT_CARD;
        return new CreditBalanceResponse(
                credit.getType(),
                credit.getOutstandingBalance(),
                credit.getCreditLimit(),
                isCard ? credit.getCreditLimit().subtract(credit.getOutstandingBalance()) : null);
    }
}