package com.bank.credit.service.rule;

import com.bank.credit.client.CustomerDto;
import com.bank.credit.client.CustomerType;
import com.bank.credit.exception.BusinessException;
import com.bank.credit.model.Credit;
import com.bank.credit.model.CreditStatus;
import com.bank.credit.model.CreditType;
import com.bank.credit.repository.CreditRepository;
import io.reactivex.rxjava3.core.Completable;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PersonalCreditRule implements CreditOpeningRule {

    private final CreditRepository repository;

    @Override
    public boolean supports(CustomerType customerType) {
        return customerType == CustomerType.PERSONAL;
    }

    @Override
    public Completable validate(CustomerDto customer, Credit credit) {
        return switch (credit.getType()) {
            case BUSINESS_LOAN -> Completable.error(new BusinessException("CREDIT_TYPE_NOT_ALLOWED",
                    "Un cliente personal no puede tener créditos empresariales"));
            case PERSONAL_LOAN -> repository.countByCustomerIdAndTypeAndStatus(
                            customer.id(), CreditType.PERSONAL_LOAN, CreditStatus.ACTIVE)
                    .flatMapCompletable(count -> count > 0
                            ? Completable.error(new BusinessException("CREDIT_LIMIT",
                            "Un cliente personal solo puede tener un crédito personal"))
                            : Completable.complete());
            case CREDIT_CARD -> Completable.complete();
        };
    }
}