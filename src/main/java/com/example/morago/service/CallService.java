package com.example.morago.service;

import com.example.morago.model.dto.requests.call.CallCreateRequest;
import com.example.morago.model.dto.requests.call.CallPayload;
import com.example.morago.model.dto.requests.call.CallRateRequest;
import com.example.morago.model.dto.response.calls.CallsGetHistoryResponse;
import com.example.morago.model.dto.response.calls.RatedCallResponse;
import com.example.morago.model.entity.Call;
import com.example.morago.model.entity.Theme;
import com.example.morago.model.entity.Translator;
import com.example.morago.model.entity.UserProfile;
import com.example.morago.model.entity.base.User;
import com.example.morago.model.enums.CallStatusEnum;
import com.example.morago.model.enums.RoleEnum;
import com.example.morago.repository.CallRepository;
import com.example.morago.repository.UserRepository;
import com.example.morago.util.exception.HandledException;
import jakarta.persistence.EntityNotFoundException;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.logging.log4j.message.SimpleMessage;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class CallService {

    private final CallRepository repository;
    private final UserRepository userRepository;
    private final UserService userService;
    private final ThemeService themeService;

    private final ScheduledExecutorService scheduler;
    private final SimpMessagingTemplate messagingTemplate;
    private final Map<Long, ScheduledFuture<?>> timeoutTasks = new ConcurrentHashMap<>();

    public Page<CallsGetHistoryResponse> getCallHistory(Long userId, Pageable pageable) {
        User user = userService.getUserById(userId);

        if (user.getRolesAsEnumSet().contains(RoleEnum.ROLE_USER)) {
            return repository.findByCallerId(userId, pageable)
                .map(c -> CallsGetHistoryResponse.mapToDto(c, c.getCaller()));
        } else if (user.getRolesAsEnumSet().contains(RoleEnum.ROLE_TRANSLATOR)) {
            return repository.findByRecipientId(userId, pageable)
                .map(c -> CallsGetHistoryResponse.mapToDto(c, c.getRecipient()));
        }

        return Page.empty();
    }

    public boolean isNotRecipient(Long userId, Long callId) {
        Call call = getById(callId);
        return !call.getRecipient().getId().equals(userId);
    }

    public boolean isNotParticipant(Long userId, Long callId) {
        Call call = getById(callId);
        return !call.getCaller().getId().equals(userId) && !call.getRecipient().getId().equals(userId);
    }

    public CallPayload createCall(Long userId, CallCreateRequest request) {
        UserProfile caller = (UserProfile) userService.getUserById(userId);
        Translator translator = (Translator) userService.getUserById(request.getRecipientId());
        Theme theme = themeService.getThemeOrThrow(request.getThemeId());

        if (caller.getBalance().compareTo(BigDecimal.ZERO) < 0) {
            throw new HandledException("Caller balance is negative");
        }

        Call call = Call.builder()
            .isEndCall(false)
            .isFirst(!repository.hasEndedCall(translator.getId(), caller.getId()))
            .caller(caller)
            .recipient(translator)
            .theme(theme)
            .status(CallStatusEnum.INCOMING)
            .createdTime(LocalDateTime.now())
            .build();

        if (repository.hasActiveCall(translator.getId())) {
            call.setIsEndCall(true);
            call.setStatus(CallStatusEnum.BUSY);
            repository.save(call);

            throw new HandledException("Recipient is busy");
        }

        repository.save(call);

        ScheduledFuture<?> timeout = scheduler.schedule(() -> handleCallTimeout(call.getId()), 60, TimeUnit.SECONDS);
        timeoutTasks.put(call.getId(), timeout);

        log.info("Call created: caller={}, translator={}, status={}",
            caller.getId(),
            translator.getId(),
            call.getStatus()
        );

        return CallPayload.build(call);
    }

    @Transactional
    public CallPayload acceptCall(Long id) {
        Call call = getIncomingCall(id);
        call.setStatus(CallStatusEnum.STARTED);
        call.setStartTime(LocalDateTime.now());
        repository.save(call);
        cancelTimeout(call.getId());

        log.info("Call accepted: caller={}, translator={}, status={}",
            call.getCaller().getId(),
            call.getRecipient().getId(),
            call.getStatus()
        );

        return CallPayload.build(call);
    }

    @Transactional
    public CallPayload rejectCall(Long callId) {
        Call call = getIncomingCall(callId);
        call.setStatus(CallStatusEnum.REJECTED);
        call.setEndTime(LocalDateTime.now());
        call.setIsEndCall(true);
        repository.save(call);
        cancelTimeout(call.getId());

        log.info("Call rejected: caller={}, translator={}, status={}",
            call.getCaller().getId(),
            call.getRecipient().getId(),
            call.getStatus()
        );

        return CallPayload.build(call);
    }

    @Transactional
    public CallPayload endCall(Long callId) {
        Call call = getByIdForUpdate(callId);

        if (call.getStatus() != CallStatusEnum.STARTED) {
            throw new HandledException("Call is not active");
        }

        call.setStatus(CallStatusEnum.COMPLETED);
        call.setIsEndCall(true);
        call.setEndTime(LocalDateTime.now());

        Integer duration = (int) Duration.between(call.getStartTime(), call.getEndTime()).getSeconds();
        call.setDuration(duration);

        applyCallPayment(call);
        repository.save(call);

        log.info("Call is ended: caller={}, translator={}, status={}, sum={}",
            call.getCaller().getId(),
            call.getRecipient().getId(),
            call.getStatus(),
            call.getSum()
        );

        return CallPayload.build(call);
    }

    public Call getById(Long id) {
        return repository.findById(id)
            .orElseThrow(() -> new EntityNotFoundException("Call " + id + " not found"));
    }

    @Transactional
    public RatedCallResponse rateCall(Long callId, Long raterId, CallRateRequest request) {
        log.info("Attempting to rate call with id={} by userId={} with rating={}", callId, raterId, request.getRating());

        Call call = repository.findById(callId).orElseThrow(() -> {
            log.error("Call not found with id={}", callId);
            return new EntityNotFoundException("Call not found");
        });

        if (call.getCaller().getId().equals(raterId)) {
            if (Boolean.TRUE.equals(call.getUserHasRated())) {
                log.warn("User with id={} has already rated call id={}", raterId, callId);
                throw new IllegalStateException("User already rated this call");
            }
            call.setUserRating(request.getRating());
            call.setUserHasRated(true);
            log.info("User with id={} rated call id={} with {}", raterId, callId, request.getRating());

        } else if (call.getRecipient().getId().equals(raterId)) {
            if (Boolean.TRUE.equals(call.getTranslatorHasRated())) {
                log.warn("Translator with id={} has already rated call id={}", raterId, callId);
                throw new IllegalStateException("Translator already rated this call");
            }
            call.setTranslatorRating(request.getRating());
            call.setTranslatorHasRated(true);
            log.info("Translator with id={} rated call id={} with {}", raterId, callId, request.getRating());

        } else {
            log.error("Unauthorized rating attempt: userId={} is neither caller nor recipient of call id={}", raterId, callId);
            throw new SecurityException("You are not allowed to rate this call");
        }

        Call savedCall = repository.save(call);

        Double avgUserRatingObj = repository.getAverageUserRatingForTranslator(savedCall.getRecipient().getId());
        Double avgTranslatorRatingObj = repository.getAverageTranslatorRatingForUser(savedCall.getCaller().getId());

        return new RatedCallResponse(
                savedCall,
                avgUserRatingObj != null ? avgUserRatingObj.doubleValue() : 0.0,
                avgTranslatorRatingObj != null ? avgTranslatorRatingObj.doubleValue() : 0.0
        );
    }

    private Call getByIdForUpdate(Long id) {
        return repository.findByIdForUpdate(id)
            .orElseThrow(() -> new EntityNotFoundException("Call " + id + " not found"));
    }

    private Call getIncomingCall(Long id) {
        Call call = getByIdForUpdate(id);
        if (call.getStatus() != CallStatusEnum.INCOMING) {
            throw new HandledException("Call is no longer incoming");
        }
        return call;
    }

    private void cancelTimeout(Long callId) {
        ScheduledFuture<?> task = timeoutTasks.remove(callId);
        if (task != null) {
            task.cancel(false);
        }
    }

    private void handleCallTimeout(Long callId) {
        timeoutTasks.remove(callId);

        int updated = repository.finishIfStatus(callId, CallStatusEnum.INCOMING, CallStatusEnum.TIMEOUT, LocalDateTime.now());
        if (updated == 0) {
            return;
        }

        Call call = getById(callId);

        messagingTemplate.convertAndSendToUser(
            String.valueOf(call.getCaller().getId()),
            "/topic/call-timeout",
            new SimpleMessage("timeout")
        );

        messagingTemplate.convertAndSendToUser(
            String.valueOf(call.getRecipient().getId()),
            "/topic/call-timeout",
            new SimpleMessage("missed")
        );
    }

    private void applyCallPayment(Call call) {
        BigDecimal totalPrice = call.getTotalPrice();

        BigDecimal commission = totalPrice.multiply(BigDecimal.valueOf(0.1));
        BigDecimal toTranslator = totalPrice.subtract(commission);

        User caller = getUserForUpdate(call.getCaller().getId());
        User recipient = getUserForUpdate(call.getRecipient().getId());

        caller.setBalance(caller.getBalance().subtract(totalPrice));
        recipient.setBalance(recipient.getBalance().add(toTranslator));

        userRepository.save(caller);
        userRepository.save(recipient);

        call.setSum(totalPrice);
        call.setCommission(commission);
    }

    private User getUserForUpdate(Long id) {
        return userRepository.findByIdForUpdate(id)
            .orElseThrow(() -> new HandledException("User profile not found"));
    }
}