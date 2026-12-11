package com.juanvasco.cleancash.dto.goal;

import com.juanvasco.cleancash.entity.common.FinancialPeriod;
import com.juanvasco.cleancash.entity.goal.GoalType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** status: 0 = not started, 1 = in progress (accepts payments), 2 = completed. */
public record GoalResponse(
        UUID id,
        BigDecimal amount,
        BigDecimal amountToPay,
        BigDecimal amountPaid,
        BigDecimal amountRemaining,
        int numberOfPayments,
        int numberOfPaymentsCompleted,
        BigDecimal percentageCompleted,
        LocalDate startDate,
        LocalDate endDate,
        String title,
        String description,
        boolean isCompleted,
        GoalType type,
        FinancialPeriod period,
        int status,
        List<PaymentResponse> payments) {
}
