package com.example.morago.model.dto.requests.transactions.deposit;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;

public record DepositApproveRequest(
    @Schema(description = "Name, Surname", example = "Dmitrii Kim")
    String fullName,

    @Schema(description = "phone", example = "01012345678")
    String phone,

    @Schema(description = "Sum", example = "20000")
    @NotNull(message = "Sum cannot be empty")
    @Positive(message = "Sum must be positive")
    BigDecimal sum
) {}
