package com.bank.credit.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "credits")
public class Credit {
    @Id
    private String id;
    private String customerId;
    private CreditType type;
    private BigDecimal amount;             // préstamo: monto otorgado
    private BigDecimal creditLimit;        // tarjeta: línea de crédito
    private BigDecimal outstandingBalance; // deuda actual
    private LocalDate dueDate;             // fecha de pago
    private CreditStatus status;
    private LocalDateTime createdAt;
}