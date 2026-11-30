package com.example.morago.model.dto.requests.auth.passwordReset;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class OtpVerificationRequest {
    @NotBlank(message = "Phone cannot be empty")
    private String phone;

    @NotBlank(message = "Code cannot be empty")
    private String code;
}
