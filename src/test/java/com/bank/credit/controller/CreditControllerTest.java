package com.bank.credit.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.bank.credit.exception.BusinessException;
import com.bank.credit.model.Credit;
import com.bank.credit.model.CreditStatus;
import com.bank.credit.model.CreditType;
import com.bank.credit.service.CreditService;
import io.reactivex.rxjava3.core.Completable;
import io.reactivex.rxjava3.core.Flowable;
import io.reactivex.rxjava3.core.Single;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.WebFluxTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;

/** Pruebas del controlador REST de créditos. */
@WebFluxTest(CreditController.class)
class CreditControllerTest {

    @Autowired
    private WebTestClient webTestClient;

    @MockitoBean
    private CreditService service;

    private Credit card() {
        return Credit.builder().id("cr2").customerId("c1").type(CreditType.CREDIT_CARD)
                .creditLimit(new BigDecimal("3000")).outstandingBalance(new BigDecimal("1000"))
                .status(CreditStatus.ACTIVE).build();
    }

    @Test
    void create_returns201() {
        when(service.create(any(Credit.class))).thenReturn(Single.just(card()));

        webTestClient.post().uri("/api/v1/credits")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"customerId\":\"c1\",\"type\":\"CREDIT_CARD\",\"creditLimit\":3000}")
                .exchange()
                .expectStatus().isCreated()
                .expectBody().jsonPath("$.id").isEqualTo("cr2");
    }

    @Test
    void find_withCustomerId_filtersByCustomer() {
        when(service.findByCustomerId("c1")).thenReturn(Flowable.just(card()));

        webTestClient.get().uri("/api/v1/credits?customerId=c1")
                .exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$[0].type").isEqualTo("CREDIT_CARD");
    }

    @Test
    void charge_whenOverLimit_returns400WithCode() {
        when(service.charge(eq("cr2"), any(BigDecimal.class))).thenReturn(Single.error(
                new BusinessException("CREDIT_LIMIT_EXCEEDED", "Supera el disponible")));

        webTestClient.post().uri("/api/v1/credits/cr2/charges")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"amount\":5000}")
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody().jsonPath("$.code").isEqualTo("CREDIT_LIMIT_EXCEEDED");
    }

    @Test
    void pay_returns200() {
        when(service.pay(eq("cr2"), any(BigDecimal.class))).thenReturn(Single.just(card()));

        webTestClient.post().uri("/api/v1/credits/cr2/payments")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"amount\":100}")
                .exchange()
                .expectStatus().isOk();
    }

    @Test
    void balance_forCard_returnsAvailableCredit() {
        when(service.findById("cr2")).thenReturn(Single.just(card()));

        webTestClient.get().uri("/api/v1/credits/cr2/balance")
                .exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.availableCredit").isEqualTo(2000);
    }

    @Test
    void delete_returns204() {
        when(service.delete("cr2")).thenReturn(Completable.complete());

        webTestClient.delete().uri("/api/v1/credits/cr2")
                .exchange()
                .expectStatus().isNoContent();
    }
}