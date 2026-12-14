package com.bank.credit.service.impl;

import com.bank.credit.client.CustomerClient;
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
import com.bank.credit.service.CreditService;
import com.bank.credit.service.rule.CreditOpeningRule;
import io.reactivex.rxjava3.core.Completable;
import io.reactivex.rxjava3.core.Flowable;
import io.reactivex.rxjava3.core.Single;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class CreditServiceImpl implements CreditService {

    private final CreditRepository repository;
    private final CustomerClient customerClient;
    private final List<CreditOpeningRule> rules;
    private final CreditProperties properties;
    private final TransactionClient transactionClient;

    @Override
    public Single<Credit> create(Credit credit) {
        return customerClient.findById(credit.getCustomerId())
                .flatMap(customer -> selectRule(customer.type())
                        .validate(customer, credit)
                        .andThen(Single.defer(() -> repository.save(initialize(credit)))))
                .doOnSuccess(c -> log.info("Crédito {} creado para cliente {}", c.getType(),
                        c.getCustomerId()));
    }

    @Override
    public Flowable<Credit> findAll() {
        return repository.findAll();
    }

    @Override
    public Flowable<Credit> findByCustomerId(String customerId) {
        return repository.findByCustomerId(customerId);
    }

    @Override
    public Single<Credit> findById(String id) {
        return repository.findById(id)
                .switchIfEmpty(Single.error(new NotFoundException("Crédito no encontrado: " + id)));
    }

    @Override
    public Single<Credit> update(String id, Credit changes) {
        return findById(id)
                .map(current -> {
                    if (changes.getDueDate() != null) {
                        current.setDueDate(changes.getDueDate());
                    }
                    if (current.getType() == CreditType.CREDIT_CARD && changes.getCreditLimit() != null) {
                        if (changes.getCreditLimit().compareTo(current.getOutstandingBalance()) < 0) {
                            throw new BusinessException("CREDIT_LIMIT_TOO_LOW",
                                    "La nueva línea no puede ser menor que la deuda actual");
                        }
                        current.setCreditLimit(changes.getCreditLimit());
                    }
                    return current;
                })
                .flatMap(repository::save);
    }

    @Override
    public Completable delete(String id) {
        return findById(id).flatMapCompletable(repository::delete);
    }

    @Override
    public Single<Credit> pay(String id, BigDecimal amount) {
        return findById(id)
                .map(credit -> {
                    if (amount.compareTo(credit.getOutstandingBalance()) > 0) {
                        throw new BusinessException("PAYMENT_EXCEEDS_DEBT",
                                "El pago supera la deuda actual de " + credit.getOutstandingBalance());
                    }
                    credit.setOutstandingBalance(credit.getOutstandingBalance().subtract(amount));
                    if (credit.getType() != CreditType.CREDIT_CARD
                            && credit.getOutstandingBalance().signum() == 0) {
                        credit.setStatus(CreditStatus.PAID);
                    }
                    return credit;
                })
                .flatMap(repository::save)
                .flatMap(saved -> registerTransaction(saved, "PAYMENT", amount).toSingleDefault(saved))
                .doOnSuccess(c -> log.info("Pago de {} en crédito {}", amount, c.getId()));
    }

    @Override
    public Single<Credit> charge(String id, BigDecimal amount) {
        return findById(id)
                .map(credit -> {
                    if (credit.getType() != CreditType.CREDIT_CARD) {
                        throw new BusinessException("NOT_A_CREDIT_CARD",
                                "Solo se pueden cargar consumos a tarjetas de crédito");
                    }
                    BigDecimal available = credit.getCreditLimit().subtract(credit.getOutstandingBalance());
                    if (amount.compareTo(available) > 0) {
                        throw new BusinessException("CREDIT_LIMIT_EXCEEDED",
                                "El consumo supera el crédito disponible de " + available);
                    }
                    credit.setOutstandingBalance(credit.getOutstandingBalance().add(amount));
                    return credit;
                })
                .flatMap(repository::save)
                .flatMap(saved -> registerTransaction(saved, "CHARGE", amount).toSingleDefault(saved))
                .doOnSuccess(c -> log.info("Consumo de {} en tarjeta {}", amount, c.getId()));
    }

    private CreditOpeningRule selectRule(CustomerType type) {
        return rules.stream()
                .filter(rule -> rule.supports(type))
                .findFirst()
                .orElseThrow(() -> new BusinessException("RULE_NOT_FOUND",
                        "Tipo de cliente no soportado: " + type));
    }

    private Credit initialize(Credit credit) {
        credit.setStatus(CreditStatus.ACTIVE);
        credit.setCreatedAt(LocalDateTime.now());
        if (credit.getDueDate() == null) {
            credit.setDueDate(LocalDate.now().plusMonths(properties.defaultTermMonths()));
        }
        if (credit.getType() == CreditType.CREDIT_CARD) {
            if (credit.getCreditLimit() == null) {
                throw new BusinessException("CREDIT_LIMIT_REQUIRED",
                        "La tarjeta de crédito requiere creditLimit");
            }
            credit.setAmount(null);
            credit.setOutstandingBalance(BigDecimal.ZERO);
        } else {
            if (credit.getAmount() == null) {
                throw new BusinessException("AMOUNT_REQUIRED", "El préstamo requiere amount");
            }
            credit.setCreditLimit(null);
            credit.setOutstandingBalance(credit.getAmount());
        }
        return credit;
    }

    /** Envía el movimiento a transaction-service; tarjeta o crédito según el tipo. */
    private Completable registerTransaction(Credit credit, String type, BigDecimal amount) {
        String productType = credit.getType() == CreditType.CREDIT_CARD ? "CREDIT_CARD" : "CREDIT";
        return transactionClient.register(new TransactionDto(
                credit.getId(),
                productType,
                credit.getCustomerId(),
                type,
                amount,
                BigDecimal.ZERO,
                type + " en " + credit.getType()));
    }
}