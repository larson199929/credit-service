package com.bank.credit.service.rule;

import com.bank.credit.client.CustomerDto;
import com.bank.credit.client.CustomerType;
import com.bank.credit.model.Credit;
import io.reactivex.rxjava3.core.Completable;

/** Estrategia de validación de créditos según el tipo de cliente. */
public interface CreditOpeningRule {
    boolean supports(CustomerType customerType);

    Completable validate(CustomerDto customer, Credit credit);
}