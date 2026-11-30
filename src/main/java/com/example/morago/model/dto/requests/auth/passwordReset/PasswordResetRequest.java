package com.example.morago.model.dto.requests.auth.passwordReset;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class PasswordResetRequest {
    @NotBlank(message = "Phone cannot be empty")
    private String phone;
}
