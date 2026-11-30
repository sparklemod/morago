package com.example.morago.service;

import com.example.morago.model.dto.requests.auth.passwordReset.OtpVerificationRequest;
import com.example.morago.model.dto.requests.auth.passwordReset.PasswordResetConfirmRequest;
import com.example.morago.model.dto.requests.auth.passwordReset.PasswordResetRequest;
import com.example.morago.model.entity.PasswordResetToken;
import com.example.morago.model.entity.base.User;
import com.example.morago.repository.PasswordResetTokenRepository;
import com.example.morago.repository.UserRepository;
import com.example.morago.service.notification.sms.SmsService;
import com.example.morago.util.exception.HandledException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class PasswordResetService {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int MAX_ATTEMPTS = 5;

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final SmsService smsService;
    private final UserService userService;

    // «Сбросить пароль» — выдаём код
    public void requestReset(PasswordResetRequest request) {
        if (!userRepository.existsByPhone(request.getPhone())) {
            return;
        }

        List<PasswordResetToken> activeTokens = tokenRepository.findAllByPhoneAndUsedFalse(request.getPhone());
        activeTokens.forEach(t -> t.setUsed(true));
        tokenRepository.saveAll(activeTokens);

        String otpCode = String.format("%06d", RANDOM.nextInt(1_000_000));

        PasswordResetToken token = new PasswordResetToken();
        token.setPhone(request.getPhone());
        token.setOtpCode(otpCode);
        token.setExpirationAt(LocalDateTime.now().plusMinutes(3));
        tokenRepository.save(token);

        smsService.send(request.getPhone(), "Код для сброса пароля: " + otpCode);
    }

    //«Подтвердить код» — отдаём resetToken
    public String verifyCode(OtpVerificationRequest request) {
        PasswordResetToken token = tokenRepository
                .findFirstByPhoneAndUsedFalseOrderByIdDesc(request.getPhone())
                .orElseThrow(() -> new HandledException("Invalid OTP code"));

        if (token.getExpirationAt().isBefore(LocalDateTime.now())) {
            throw new HandledException("Otp code has expired");
        }
        if (token.getAttempts() >= MAX_ATTEMPTS) {
            throw new HandledException("Too many attempts");
        }
        if (!token.getOtpCode().equals(request.getCode())) {
            token.setAttempts(token.getAttempts() + 1);
            tokenRepository.save(token);
            throw new HandledException("Invalid OTP code");
        }

        String resetToken = UUID.randomUUID().toString();
        token.setResetToken(resetToken);
        tokenRepository.save(token);
        return resetToken;
    }
    // Шаг «Новый пароль» — меняем пароль
    @Transactional
    public void confirmPasswordReset(PasswordResetConfirmRequest request) {
        PasswordResetToken token = tokenRepository
                .findByResetTokenAndUsedFalse(request.getResetToken())
                .orElseThrow(() -> new HandledException("Invalid/Used token"));

        if (token.getExpirationAt().isBefore(LocalDateTime.now())) {
            throw new HandledException("Token has expired");
        }

        User user = userService.getUserByPhone(token.getPhone());
        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        token.setUsed(true);
        tokenRepository.save(token);
        userRepository.save(user);

        log.info("Пароль сброшен для {}", user.getPhone());
    }
}
