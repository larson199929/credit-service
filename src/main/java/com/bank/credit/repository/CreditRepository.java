package com.bank.credit.repository;

import com.bank.credit.model.Credit;
import com.bank.credit.model.CreditStatus;
import com.bank.credit.model.CreditType;
import io.reactivex.rxjava3.core.Flowable;
import io.reactivex.rxjava3.core.Single;
import org.springframework.data.repository.reactive.RxJava3CrudRepository;

public interface CreditRepository extends RxJava3CrudRepository<Credit, String> {
    Flowable<Credit> findByCustomerId(String customerId);

    Single<Long> countByCustomerIdAndTypeAndStatus(String customerId, CreditType type,
                                                   CreditStatus status);
}