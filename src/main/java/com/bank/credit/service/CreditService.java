package com.bank.credit.service;

import com.bank.credit.model.Credit;
import io.reactivex.rxjava3.core.Completable;
import io.reactivex.rxjava3.core.Flowable;
import io.reactivex.rxjava3.core.Single;
import java.math.BigDecimal;

public interface CreditService {
    Single<Credit> create(Credit credit);

    Flowable<Credit> findAll();

    Flowable<Credit> findByCustomerId(String customerId);

    Single<Credit> findById(String id);

    Single<Credit> update(String id, Credit changes);

    Completable delete(String id);

    Single<Credit> pay(String id, BigDecimal amount);

    Single<Credit> charge(String id, BigDecimal amount);
}