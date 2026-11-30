package com.example.morago.repository;

import com.example.morago.model.entity.Call;
import com.example.morago.model.enums.CallStatusEnum;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface CallRepository extends JpaRepository<Call, Long> {
    Page<Call> findByCallerId(Long userId, Pageable pageable);
    Page<Call> findByRecipientId(Long userId, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Call c WHERE c.id = :id")
    Optional<Call> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            SELECT COUNT(c) > 0
            FROM Call c
            WHERE c.recipient.id = :translatorId
              AND c.caller.id = :callerId
              AND c.isEndCall = true
        """)
    boolean hasEndedCall(@Param("translatorId") Long translatorId,
                         @Param("callerId") Long callerId);

    @Query("""
            SELECT COUNT(c) > 0
            FROM Call c
            WHERE c.recipient.id = :translatorId
              AND c.isEndCall = false
        """)
    boolean hasActiveCall(@Param("translatorId") Long translatorId);

    @Transactional
    @Modifying
    @Query("""
            UPDATE Call c
            SET c.status = :newStatus, c.endTime = :endTime, c.isEndCall = true
            WHERE c.id = :id
              AND c.status = :currentStatus
        """)
    int finishIfStatus(@Param("id") Long id,
                       @Param("currentStatus") CallStatusEnum currentStatus,
                       @Param("newStatus") CallStatusEnum newStatus,
                       @Param("endTime") LocalDateTime endTime);

    @Query("""
    SELECT AVG(c.userRating)
    FROM Call c
    WHERE c.recipient.id = :translatorId AND c.userRating IS NOT NULL
""")
    Double getAverageUserRatingForTranslator(@Param("translatorId") Long translatorId);

    @Query("""
    SELECT AVG(c.translatorRating)
    FROM Call c
    WHERE c.caller.id = :userId AND c.translatorRating IS NOT NULL
""")
    Double getAverageTranslatorRatingForUser(@Param("userId") Long userId);

}
