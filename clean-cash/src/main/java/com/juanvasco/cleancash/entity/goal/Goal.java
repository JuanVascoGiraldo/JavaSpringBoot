package com.juanvasco.cleancash.entity.goal;

import com.juanvasco.cleancash.entity.common.FinancialPeriod;
import com.juanvasco.cleancash.util.UuidV7;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Savings goal. A specific-amount goal has a target amount; a periodic goal has an amount per
 * period and a number of periods (target = amount x periods). It ends when the target is reached.
 */
@Entity
@Table(name = "goals")
public class Goal {

    /** Status codes returned by the API. */
    public static final int NOT_STARTED = 0;
    public static final int IN_PROGRESS = 1;
    public static final int COMPLETED = 2;

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(nullable = false, length = 50)
    private String title;

    @Column(nullable = false, length = 200)
    private String description;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(name = "amount_period")
    private Integer amountPeriod;

    @Column(name = "financial_period")
    private FinancialPeriod financialPeriod;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private Long version;

    @OneToMany(mappedBy = "goal", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("paymentDate ASC, createdAt ASC")
    private List<GoalPayment> payments = new ArrayList<>();

    protected Goal() {
    }

    public Goal(UUID userId, String title, String description, BigDecimal amount, FinancialPeriod period,
                Integer amountPeriod, LocalDate startDate, Instant now) {
        this.id = UuidV7.generate(now);
        this.userId = userId;
        this.title = title;
        this.description = description == null ? "" : description;
        this.amount = amount;
        this.financialPeriod = period;
        this.amountPeriod = amountPeriod != null && amountPeriod > 0 ? amountPeriod : null;
        this.startDate = startDate;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public GoalType getType() {
        return amountPeriod == null || amountPeriod <= 0 ? GoalType.SPECIFIC_AMOUNT : GoalType.PERIODIC_AMOUNT;
    }

    public BigDecimal getGoalAmount() {
        return getType() == GoalType.SPECIFIC_AMOUNT ? amount : amount.multiply(BigDecimal.valueOf(amountPeriod));
    }

    public List<GoalPayment> getActivePayments() {
        return payments.stream()
                .filter(payment -> !payment.isDeleted())
                .sorted(Comparator.comparing(GoalPayment::getPaymentDate))
                .toList();
    }

    public BigDecimal getAmountPaid() {
        return getActivePayments().stream().map(GoalPayment::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal getAmountRemaining() {
        return getGoalAmount().subtract(getAmountPaid());
    }

    public int getNumberOfPaymentsCompleted() {
        return getActivePayments().size();
    }

    public BigDecimal getPercentageCompleted() {
        BigDecimal target = getGoalAmount();
        if (target.signum() == 0) {
            return BigDecimal.ZERO;
        }
        return getAmountPaid().multiply(BigDecimal.valueOf(100)).divide(target, 2, RoundingMode.HALF_UP);
    }

    public boolean isEnded() {
        return endDate != null;
    }

    public boolean isDeleted() {
        return deletedAt != null;
    }

    public boolean isCompleted() {
        return getAmountRemaining().signum() <= 0 || isEnded();
    }

    /** 0 = not started yet, 1 = in progress (accepts payments), 2 = completed. */
    public int status(LocalDate today) {
        if (isCompleted()) {
            return COMPLETED;
        }
        return startDate.isAfter(today) ? NOT_STARTED : IN_PROGRESS;
    }

    /** Adds a payment dated today; reaching the target ends the goal. */
    public GoalPayment addPayment(BigDecimal paymentAmount, LocalDate today, Instant now) {
        GoalPayment payment = new GoalPayment(this, paymentAmount, today, now);
        payments.add(payment);
        updatedAt = now;
        if (isCompleted()) {
            end(today, now);
        }
        return payment;
    }

    public Optional<GoalPayment> findPayment(UUID paymentId) {
        return payments.stream().filter(p -> p.getId().equals(paymentId) && !p.isDeleted()).findFirst();
    }

    public void end(LocalDate today, Instant now) {
        this.endDate = today;
        this.updatedAt = now;
    }

    public void delete(Instant now) {
        this.deletedAt = now;
        this.updatedAt = now;
    }

    public void update(BigDecimal amount, String title, FinancialPeriod period, Integer amountPeriod,
                       String description, Instant now) {
        this.amount = amount;
        this.title = title;
        this.financialPeriod = period;
        this.amountPeriod = amountPeriod != null && amountPeriod > 0 ? amountPeriod : null;
        this.description = description == null ? "" : description;
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public BigDecimal getAmount() { return amount; }
    public Integer getAmountPeriod() { return amountPeriod; }
    public FinancialPeriod getFinancialPeriod() { return financialPeriod; }
    public LocalDate getStartDate() { return startDate; }
    public LocalDate getEndDate() { return endDate; }
    public Instant getCreatedAt() { return createdAt; }
}
