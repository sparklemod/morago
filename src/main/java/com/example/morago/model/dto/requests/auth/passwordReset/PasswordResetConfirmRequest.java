package com.example.morago.model.dto.requests.auth.passwordReset;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class PasswordResetConfirmRequest {
    @NotBlank(message = "Token cannot be empty")
    private String resetToken;

    @NotBlank(message = "Password cannot be empty")
    @Size(min = 9, message = "Password must be at least 9 characters")
    private String newPassword;
}
