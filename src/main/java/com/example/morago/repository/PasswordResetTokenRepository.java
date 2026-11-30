package com.example.morago.repository;

import com.example.morago.model.entity.PasswordResetToken;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Long> {
    Optional<PasswordResetToken> findFirstByPhoneAndUsedFalseOrderByIdDesc(String phone);
    List<PasswordResetToken> findAllByPhoneAndUsedFalse(String phone);
    Optional<PasswordResetToken> findByResetTokenAndUsedFalse(String resetToken);
}
