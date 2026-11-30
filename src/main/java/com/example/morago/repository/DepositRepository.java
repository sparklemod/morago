package com.example.morago.repository;

import com.example.morago.model.entity.Deposit;
import com.example.morago.model.enums.PaymentStatusEnum;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.stereotype.Repository;

@Repository
public interface DepositRepository extends JpaRepository<Deposit, Long> {
    Optional<Deposit> findFirstByUserIdAndStatusOrderByCreatedAtDesc(Long userId, PaymentStatusEnum status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Deposit> findDepositById(Long id);

    Page<Deposit> findByUserId(Long userId, Pageable pageable);
}
