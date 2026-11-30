package com.example.morago.model.dto.requests.transactions;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;

@Getter
@Setter
public class TransactionCreateRequest {
    private String accountHolder;
    private String nameOfBank;

    @NotNull(message = "Sum cannot be empty")
    @Positive(message = "Sum must be positive")
    private BigDecimal won;
}
