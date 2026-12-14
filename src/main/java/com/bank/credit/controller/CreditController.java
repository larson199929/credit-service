package com.bank.credit.controller;

import com.bank.credit.dto.AmountRequest;
import com.bank.credit.dto.CreditBalanceResponse;
import com.bank.credit.dto.CreditRequest;
import com.bank.credit.dto.CreditResponse;
import com.bank.credit.mapper.CreditMapper;
import com.bank.credit.model.Credit;
import com.bank.credit.service.CreditService;
import io.reactivex.rxjava3.core.Completable;
import io.reactivex.rxjava3.core.Flowable;
import io.reactivex.rxjava3.core.Single;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/credits")
@RequiredArgsConstructor
public class CreditController {

    private final CreditService service;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Single<CreditResponse> create(@Valid @RequestBody CreditRequest request) {
        return service.create(CreditMapper.toEntity(request)).map(CreditMapper::toResponse);
    }

    @GetMapping
    public Flowable<CreditResponse> find(@RequestParam(required = false) String customerId) {
        Flowable<Credit> credits = customerId == null
                ? service.findAll()
                : service.findByCustomerId(customerId);
        return credits.map(CreditMapper::toResponse);
    }

    @GetMapping("/{id}")
    public Single<CreditResponse> findById(@PathVariable String id) {
        return service.findById(id).map(CreditMapper::toResponse);
    }

    @PutMapping("/{id}")
    public Single<CreditResponse> update(@PathVariable String id,
                                         @Valid @RequestBody CreditRequest request) {
        return service.update(id, CreditMapper.toEntity(request)).map(CreditMapper::toResponse);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public Completable delete(@PathVariable String id) {
        return service.delete(id);
    }

    @PostMapping("/{id}/payments")
    public Single<CreditResponse> pay(@PathVariable String id,
                                      @Valid @RequestBody AmountRequest request) {
        return service.pay(id, request.amount()).map(CreditMapper::toResponse);
    }

    @PostMapping("/{id}/charges")
    public Single<CreditResponse> charge(@PathVariable String id,
                                         @Valid @RequestBody AmountRequest request) {
        return service.charge(id, request.amount()).map(CreditMapper::toResponse);
    }

    @GetMapping("/{id}/balance")
    public Single<CreditBalanceResponse> balance(@PathVariable String id) {
        return service.findById(id).map(CreditMapper::toBalance);
    }
}