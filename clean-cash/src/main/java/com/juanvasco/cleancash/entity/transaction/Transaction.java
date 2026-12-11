package com.juanvasco.cleancash.entity.transaction;

import com.juanvasco.cleancash.entity.common.FinancialPeriod;
import com.juanvasco.cleancash.util.UuidV7;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * An income or a bill. It can be unique (one movement), periodic (repeats with no end)
 * or estimated (repeats until an end date). Deleting is a soft delete.
 */
@Entity
@Table(name = "transactions")
public class Transaction {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(nullable = false)
    private TransactionType type;

    @Column(nullable = false, length = 16)
    private TransactionSubtype subtype;

    @Column(name = "is_unique", nullable = false)
    private boolean unique;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(name = "financial_period")
    private FinancialPeriod financialPeriod;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    @Column(nullable = false, length = 50)
    private String title;

    @Column(nullable = false, length = 200)
    private String description;

    @Column(name = "income_concept")
    private IncomeConcept incomeConcept;

    @Column(name = "bill_concept")
    private BillConcept billConcept;

    /** SHA-256 of the bank statement it was imported from; null when registered by hand. */
    @Column(name = "group_id", length = 64)
    private String groupId;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private Long version;

    protected Transaction() {
    }

    private Transaction(UUID userId, TransactionType type, TransactionSubtype subtype, BigDecimal amount,
                        FinancialPeriod period, LocalDate startDate, LocalDate endDate, String title,
                        String description, int concept, String groupId, Instant now) {
        this.id = UuidV7.generate(now);
        this.userId = userId;
        this.type = type;
        this.subtype = subtype;
        this.unique = subtype == TransactionSubtype.UNIQUE;
        this.amount = amount;
        this.financialPeriod = period;
        this.startDate = startDate;
        this.endDate = endDate;
        this.title = title;
        this.description = description == null ? "" : description;
        this.groupId = groupId;
        this.createdAt = now;
        this.updatedAt = now;
        setConcept(concept);
    }

    /** Registered by the user: the subtype comes from the period and dates. */
    public static Transaction register(UUID userId, TransactionType type, int concept, BigDecimal amount,
                                       FinancialPeriod period, boolean unique, LocalDate startDate,
                                       LocalDate endDate, String title, String description, Instant now) {
        TransactionSubtype subtype = unique ? TransactionSubtype.UNIQUE
                : endDate != null ? TransactionSubtype.ESTIMATED
                : TransactionSubtype.PERIODIC;
        return new Transaction(userId, type, subtype, amount, unique ? null : period, startDate,
                unique ? null : endDate, title, description, concept, null, now);
    }

    /** Movement imported from a bank statement: always unique. */
    public static Transaction imported(UUID userId, TransactionType type, int concept, BigDecimal amount,
                                       LocalDate date, String title, String description, String groupId,
                                       Instant now) {
        return new Transaction(userId, type, TransactionSubtype.UNIQUE, amount, null, date, null,
                title, description, concept, groupId, now);
    }

    public boolean isBill() {
        return type == TransactionType.BILL;
    }

    public boolean isIncome() {
        return type == TransactionType.INCOME;
    }

    public boolean isEnded() {
        return endDate != null;
    }

    public boolean isEstimated() {
        return subtype == TransactionSubtype.ESTIMATED;
    }

    public boolean isPeriodic() {
        return subtype == TransactionSubtype.PERIODIC;
    }

    public boolean isDeleted() {
        return deletedAt != null;
    }

    /** Unique movements never change; estimated ones until their end date; periodic ones while open. */
    public boolean canBeUpdated(LocalDate today) {
        if (unique) {
            return false;
        }
        if (isEstimated()) {
            return endDate == null || today.isBefore(endDate);
        }
        return isPeriodic() && endDate == null;
    }

    /** Same as canBeUpdated, but it must also have started before today. */
    public boolean canBeFinished(LocalDate today) {
        if (unique || !today.isAfter(startDate)) {
            return false;
        }
        return canBeUpdated(today);
    }

    public void finish(LocalDate today, Instant now) {
        this.endDate = today;
        this.updatedAt = now;
    }

    public void delete(Instant now) {
        this.deletedAt = now;
        this.updatedAt = now;
    }

    /** Replaces the editable fields. Period and end date only change when they are sent. */
    public void update(String title, String description, int concept, BigDecimal amount, LocalDate startDate,
                       FinancialPeriod period, LocalDate endDate, Instant now) {
        setConcept(concept);
        this.title = title;
        this.description = description == null ? "" : description;
        this.amount = amount;
        this.startDate = startDate;
        if (period != null) {
            this.financialPeriod = period;
        }
        if (endDate != null) {
            this.endDate = endDate;
        }
        this.updatedAt = now;
    }

    /** Category code of the movement, whichever its type. */
    public int conceptCode() {
        return isBill() ? billConcept.code() : incomeConcept.code();
    }

    private void setConcept(int concept) {
        if (isBill()) {
            this.billConcept = BillConcept.fromCode(concept);
        } else {
            this.incomeConcept = IncomeConcept.fromCode(concept);
        }
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public TransactionType getType() { return type; }
    public TransactionSubtype getSubtype() { return subtype; }
    public boolean isUnique() { return unique; }
    public BigDecimal getAmount() { return amount; }
    public FinancialPeriod getFinancialPeriod() { return financialPeriod; }
    public LocalDate getStartDate() { return startDate; }
    public LocalDate getEndDate() { return endDate; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public IncomeConcept getIncomeConcept() { return incomeConcept; }
    public BillConcept getBillConcept() { return billConcept; }
    public String getGroupId() { return groupId; }
    public Instant getDeletedAt() { return deletedAt; }
}
