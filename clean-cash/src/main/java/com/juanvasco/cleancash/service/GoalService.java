package com.juanvasco.cleancash.service;

import com.juanvasco.cleancash.config.TimeProvider;
import com.juanvasco.cleancash.dto.goal.AddPaymentRequest;
import com.juanvasco.cleancash.dto.goal.CreateGoalRequest;
import com.juanvasco.cleancash.dto.goal.GoalResponse;
import com.juanvasco.cleancash.dto.goal.PaymentResponse;
import com.juanvasco.cleancash.dto.goal.UpdateGoalRequest;
import com.juanvasco.cleancash.entity.common.FinancialPeriod;
import com.juanvasco.cleancash.entity.goal.Goal;
import com.juanvasco.cleancash.entity.goal.GoalPayment;
import com.juanvasco.cleancash.exception.EndDateNotValidException;
import com.juanvasco.cleancash.exception.GoalCanNotAddPaymentException;
import com.juanvasco.cleancash.exception.GoalIsEndedException;
import com.juanvasco.cleancash.exception.GoalNotFoundException;
import com.juanvasco.cleancash.exception.InvalidAmountException;
import com.juanvasco.cleancash.exception.PaymentNotFoundException;
import com.juanvasco.cleancash.exception.PeriodicGoalNotValidException;
import com.juanvasco.cleancash.repository.GoalRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Savings goals and their payments. */
@Service
public class GoalService {

    private static final Logger log = LoggerFactory.getLogger(GoalService.class);

    private final GoalRepository goals;
    private final TimeProvider time;

    public GoalService(GoalRepository goals, TimeProvider time) {
        this.goals = goals;
        this.time = time;
    }

    @Transactional
    public UUID create(UUID userId, CreateGoalRequest request) {
        validatePeriodic(request.period(), request.amountPeriod());
        if (request.amount().signum() <= 0) {
            throw new InvalidAmountException();
        }
        Goal goal = goals.save(new Goal(userId, request.title(), request.description(), request.amount(),
                request.period(), request.amountPeriod(), request.startDate(), time.now()));
        log.info("Goal {} created for user {}", goal.getId(), userId);
        return goal.getId();
    }

    @Transactional
    public void update(UUID userId, UpdateGoalRequest request) {
        Goal goal = find(userId, request.id());
        if (goal.getAmountPeriod() != null) {
            validatePeriodic(request.period(), request.amountPeriod());
        }
        if (request.amount().signum() <= 0) {
            throw new InvalidAmountException();
        }
        goal.update(request.amount(), request.title(), request.period(), request.amountPeriod(),
                request.description(), time.now());
        log.info("Goal {} updated", goal.getId());
    }

    @Transactional
    public void finish(UUID userId, UUID goalId) {
        Goal goal = find(userId, goalId);
        if (goal.isEnded()) {
            throw new GoalIsEndedException();
        }
        LocalDate today = time.today();
        if (today.isBefore(goal.getStartDate())) {
            throw new EndDateNotValidException();
        }
        goal.end(today, time.now());
        log.info("Goal {} finished", goalId);
    }

    @Transactional
    public void delete(UUID userId, UUID goalId) {
        find(userId, goalId).delete(time.now());
        log.info("Goal {} deleted", goalId);
    }

    /** Only goals in progress (started and not completed) accept payments. */
    @Transactional
    public void addPayment(UUID userId, AddPaymentRequest request) {
        Goal goal = find(userId, request.id());
        LocalDate today = time.today();
        if (goal.status(today) != Goal.IN_PROGRESS) {
            throw new GoalCanNotAddPaymentException();
        }
        if (request.amount().signum() <= 0) {
            throw new InvalidAmountException();
        }
        GoalPayment payment = goal.addPayment(request.amount(), today, time.now());
        goals.saveAndFlush(goal);
        log.info("Payment {} added to goal {}", payment.getId(), goal.getId());
    }

    @Transactional
    public void deletePayment(UUID userId, UUID goalId, UUID paymentId) {
        Goal goal = find(userId, goalId);
        if (goal.status(time.today()) != Goal.IN_PROGRESS) {
            throw new GoalCanNotAddPaymentException();
        }
        GoalPayment payment = goal.findPayment(paymentId).orElseThrow(() -> new PaymentNotFoundException(paymentId));
        payment.delete(time.now());
        log.info("Payment {} deleted from goal {}", paymentId, goalId);
    }

    @Transactional(readOnly = true)
    public List<GoalResponse> list(UUID userId) {
        LocalDate today = time.today();
        return goals.findByUserIdAndDeletedAtIsNullOrderByCreatedAtAsc(userId).stream()
                .map(goal -> toResponse(goal, today))
                .toList();
    }

    static GoalResponse toResponse(Goal goal, LocalDate today) {
        List<PaymentResponse> payments = goal.getActivePayments().stream()
                .map(p -> new PaymentResponse(p.getId(), p.getAmount(), p.getPaymentDate()))
                .toList();
        return new GoalResponse(goal.getId(), goal.getAmount(), goal.getGoalAmount(), goal.getAmountPaid(),
                goal.getAmountRemaining(), goal.getAmountPeriod() == null ? 0 : goal.getAmountPeriod(),
                goal.getNumberOfPaymentsCompleted(), goal.getPercentageCompleted(), goal.getStartDate(),
                goal.getEndDate(), goal.getTitle(), goal.getDescription(), goal.isCompleted(), goal.getType(),
                goal.getFinancialPeriod(), goal.status(today), payments);
    }

    /** Period and number of payments go together, and a goal cannot be daily. */
    static void validatePeriodic(FinancialPeriod period, Integer amountPeriod) {
        boolean hasPayments = amountPeriod != null && amountPeriod != 0;
        if (period == null && hasPayments) {
            throw new PeriodicGoalNotValidException();
        }
        if (period != null && !hasPayments) {
            throw new PeriodicGoalNotValidException();
        }
        if (period == FinancialPeriod.DAILY || (amountPeriod != null && amountPeriod < 0)) {
            throw new PeriodicGoalNotValidException();
        }
    }

    private Goal find(UUID userId, UUID goalId) {
        return goals.findByIdAndUserIdAndDeletedAtIsNull(goalId, userId)
                .orElseThrow(() -> new GoalNotFoundException(goalId));
    }
}
