package com.bank.credit.service.rule;

import com.bank.credit.client.CustomerDto;
import com.bank.credit.client.CustomerType;
import com.bank.credit.exception.BusinessException;
import com.bank.credit.model.Credit;
import com.bank.credit.model.CreditType;
import io.reactivex.rxjava3.core.Completable;
import org.springframework.stereotype.Component;

@Component
public class BusinessCreditRule implements CreditOpeningRule {

    @Override
    public boolean supports(CustomerType customerType) {
        return customerType == CustomerType.BUSINESS;
    }

    @Override
    public Completable validate(CustomerDto customer, Credit credit) {
        return credit.getType() == CreditType.PERSONAL_LOAN
                ? Completable.error(new BusinessException("CREDIT_TYPE_NOT_ALLOWED",
                "Un cliente empresarial no puede tener créditos personales"))
                : Completable.complete();
    }
}