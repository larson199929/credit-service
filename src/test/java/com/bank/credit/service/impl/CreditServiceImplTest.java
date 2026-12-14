package com.bank.credit.service.impl;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.bank.credit.client.CustomerClient;
import com.bank.credit.client.CustomerDto;
import com.bank.credit.client.CustomerType;
import com.bank.credit.client.TransactionClient;
import com.bank.credit.client.TransactionDto;
import com.bank.credit.config.CreditProperties;
import com.bank.credit.exception.BusinessException;
import com.bank.credit.exception.NotFoundException;
import com.bank.credit.model.Credit;
import com.bank.credit.model.CreditStatus;
import com.bank.credit.model.CreditType;
import com.bank.credit.repository.CreditRepository;
import com.bank.credit.service.rule.BusinessCreditRule;
import com.bank.credit.service.rule.CreditOpeningRule;
import com.bank.credit.service.rule.PersonalCreditRule;
import io.reactivex.rxjava3.core.Completable;
import io.reactivex.rxjava3.core.Maybe;
import io.reactivex.rxjava3.core.Single;
import io.reactivex.rxjava3.functions.Predicate;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Pruebas unitarias del servicio de créditos y sus reglas. */
@ExtendWith(MockitoExtension.class)
class CreditServiceImplTest {

    private static final CustomerDto PERSONAL =
            new CustomerDto("c1", CustomerType.PERSONAL, "Juan Perez");
    private static final CustomerDto BUSINESS =
            new CustomerDto("c2", CustomerType.BUSINESS, "Empresa SAC");

    @Mock
    private CreditRepository repository;

    @Mock
    private CustomerClient customerClient;

    @Mock
    private TransactionClient transactionClient;

    private CreditServiceImpl service;

    @BeforeEach
    void setUp() {
        List<CreditOpeningRule> rules =
                List.of(new PersonalCreditRule(repository), new BusinessCreditRule());
        service = new CreditServiceImpl(repository, customerClient, transactionClient, rules,
                new CreditProperties(1));
    }

    private static Predicate<Throwable> hasCode(String code) {
        return e -> e instanceof BusinessException be && code.equals(be.getCode());
    }

    private void saveReturnsArgument() {
        when(repository.save(any(Credit.class)))
                .thenAnswer(invocation -> Single.just(invocation.getArgument(0)));
    }

    private void transactionRegistered() {
        when(transactionClient.register(any(TransactionDto.class)))
                .thenReturn(Completable.complete());
    }

    private Credit loan(BigDecimal outstanding) {
        return Credit.builder().id("cr1").customerId("c1").type(CreditType.PERSONAL_LOAN)
                .amount(new BigDecimal("5000")).outstandingBalance(outstanding)
                .status(CreditStatus.ACTIVE).build();
    }

    private Credit card(BigDecimal limit, BigDecimal outstanding) {
        return Credit.builder().id("cr2").customerId("c1").type(CreditType.CREDIT_CARD)
                .creditLimit(limit).outstandingBalance(outstanding)
                .status(CreditStatus.ACTIVE).build();
    }

    @Test
    void create_personalLoan_whenFirst_setsDebtAndDueDate() {
        Credit request = Credit.builder().customerId("c1").type(CreditType.PERSONAL_LOAN)
                .amount(new BigDecimal("5000")).build();
        when(customerClient.findById("c1")).thenReturn(Single.just(PERSONAL));
        when(repository.countByCustomerIdAndTypeAndStatus("c1", CreditType.PERSONAL_LOAN,
                CreditStatus.ACTIVE)).thenReturn(Single.just(0L));
        saveReturnsArgument();

        service.create(request).test()
                .assertValue(c -> c.getOutstandingBalance().compareTo(new BigDecimal("5000")) == 0
                        && c.getStatus() == CreditStatus.ACTIVE
                        && LocalDate.now().plusMonths(1).equals(c.getDueDate()));
    }

    @Test
    void create_personalLoan_whenHasActiveOne_returnsCreditLimit() {
        Credit request = Credit.builder().customerId("c1").type(CreditType.PERSONAL_LOAN)
                .amount(new BigDecimal("5000")).build();
        when(customerClient.findById("c1")).thenReturn(Single.just(PERSONAL));
        when(repository.countByCustomerIdAndTypeAndStatus("c1", CreditType.PERSONAL_LOAN,
                CreditStatus.ACTIVE)).thenReturn(Single.just(1L));

        service.create(request).test().assertError(hasCode("CREDIT_LIMIT"));
        verify(repository, never()).save(any());
    }

    @Test
    void create_personalCustomer_businessLoan_returnsTypeNotAllowed() {
        Credit request = Credit.builder().customerId("c1").type(CreditType.BUSINESS_LOAN)
                .amount(BigDecimal.TEN).build();
        when(customerClient.findById("c1")).thenReturn(Single.just(PERSONAL));

        service.create(request).test().assertError(hasCode("CREDIT_TYPE_NOT_ALLOWED"));
    }

    @Test
    void create_businessCustomer_personalLoan_returnsTypeNotAllowed() {
        Credit request = Credit.builder().customerId("c2").type(CreditType.PERSONAL_LOAN)
                .amount(BigDecimal.TEN).build();
        when(customerClient.findById("c2")).thenReturn(Single.just(BUSINESS));

        service.create(request).test().assertError(hasCode("CREDIT_TYPE_NOT_ALLOWED"));
    }

    @Test
    void create_creditCard_withoutLimit_returnsLimitRequired() {
        Credit request = Credit.builder().customerId("c2").type(CreditType.CREDIT_CARD).build();
        when(customerClient.findById("c2")).thenReturn(Single.just(BUSINESS));

        service.create(request).test().assertError(hasCode("CREDIT_LIMIT_REQUIRED"));
    }

    @Test
    void create_creditCard_startsWithZeroDebt() {
        Credit request = Credit.builder().customerId("c2").type(CreditType.CREDIT_CARD)
                .creditLimit(new BigDecimal("3000")).build();
        when(customerClient.findById("c2")).thenReturn(Single.just(BUSINESS));
        saveReturnsArgument();

        service.create(request).test()
                .assertValue(c -> c.getOutstandingBalance().signum() == 0 && c.getAmount() == null);
    }

    @Test
    void pay_whenExceedsDebt_returnsError() {
        when(repository.findById("cr1")).thenReturn(Maybe.just(loan(new BigDecimal("1000"))));

        service.pay("cr1", new BigDecimal("2000")).test()
                .assertError(hasCode("PAYMENT_EXCEEDS_DEBT"));
    }

    @Test
    void pay_fullLoan_marksPaidAndRegistersTransaction() {
        when(repository.findById("cr1")).thenReturn(Maybe.just(loan(new BigDecimal("1000"))));
        saveReturnsArgument();
        transactionRegistered();

        service.pay("cr1", new BigDecimal("1000")).test()
                .assertValue(c -> c.getStatus() == CreditStatus.PAID
                        && c.getOutstandingBalance().signum() == 0);
        verify(transactionClient).register(any(TransactionDto.class));
    }

    @Test
    void charge_onLoan_returnsNotACreditCard() {
        when(repository.findById("cr1")).thenReturn(Maybe.just(loan(new BigDecimal("1000"))));

        service.charge("cr1", BigDecimal.TEN).test().assertError(hasCode("NOT_A_CREDIT_CARD"));
    }

    @Test
    void charge_overAvailable_returnsLimitExceeded() {
        when(repository.findById("cr2"))
                .thenReturn(Maybe.just(card(new BigDecimal("3000"), new BigDecimal("2500"))));

        service.charge("cr2", new BigDecimal("1000")).test()
                .assertError(hasCode("CREDIT_LIMIT_EXCEEDED"));
    }

    @Test
    void charge_withinAvailable_increasesDebt() {
        when(repository.findById("cr2"))
                .thenReturn(Maybe.just(card(new BigDecimal("3000"), new BigDecimal("1000"))));
        saveReturnsArgument();
        transactionRegistered();

        service.charge("cr2", new BigDecimal("500")).test()
                .assertValue(c -> c.getOutstandingBalance().compareTo(new BigDecimal("1500")) == 0);
    }

    @Test
    void update_cardLimitBelowDebt_returnsError() {
        when(repository.findById("cr2"))
                .thenReturn(Maybe.just(card(new BigDecimal("3000"), new BigDecimal("1000"))));
        Credit changes = Credit.builder().creditLimit(new BigDecimal("500")).build();

        service.update("cr2", changes).test().assertError(hasCode("CREDIT_LIMIT_TOO_LOW"));
    }

    @Test
    void update_cardLimitAndDueDate_isSaved() {
        LocalDate newDueDate = LocalDate.now().plusMonths(2);
        when(repository.findById("cr2"))
                .thenReturn(Maybe.just(card(new BigDecimal("3000"), new BigDecimal("1000"))));
        saveReturnsArgument();
        Credit changes = Credit.builder().creditLimit(new BigDecimal("5000"))
                .dueDate(newDueDate).build();

        service.update("cr2", changes).test()
                .assertValue(c -> c.getCreditLimit().compareTo(new BigDecimal("5000")) == 0
                        && newDueDate.equals(c.getDueDate()));
    }

    @Test
    void findById_whenMissing_returnsNotFound() {
        when(repository.findById("x")).thenReturn(Maybe.empty());

        service.findById("x").test().assertError(NotFoundException.class);
    }

    @Test
    void delete_whenExists_deletesCredit() {
        Credit credit = loan(BigDecimal.ZERO);
        when(repository.findById("cr1")).thenReturn(Maybe.just(credit));
        when(repository.delete(credit)).thenReturn(Completable.complete());

        service.delete("cr1").test().assertComplete();
    }
}