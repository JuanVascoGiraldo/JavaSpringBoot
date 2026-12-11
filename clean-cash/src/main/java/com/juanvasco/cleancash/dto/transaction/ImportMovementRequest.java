package com.juanvasco.cleancash.dto.transaction;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.juanvasco.cleancash.entity.common.CodedEnum;
import com.juanvasco.cleancash.entity.transaction.BillConcept;
import com.juanvasco.cleancash.entity.transaction.IncomeConcept;
import com.juanvasco.cleancash.entity.transaction.TransactionType;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ImportMovementRequest(
        @NotNull LocalDate date,
        @NotNull @Size(min = 3, max = 50) String title,
        @NotNull @Size(min = 3, max = 200) String description,
        @NotNull @DecimalMin("0") @DecimalMax("1000000") BigDecimal amount,
        @NotNull TransactionType type,
        @NotNull Integer concept) {

    /** The concept must exist for the movement type; goal payments cannot be imported. */
    @JsonIgnore
    @AssertTrue(message = "Concept is not valid for this type of movement.")
    public boolean isConceptValid() {
        if (type == null || concept == null) {
            return true;
        }
        return type == TransactionType.INCOME
                ? CodedEnum.find(IncomeConcept.class, concept).filter(c -> c != IncomeConcept.GOAL_PAYMENT).isPresent()
                : CodedEnum.find(BillConcept.class, concept).filter(c -> c != BillConcept.GOAL_PAYMENT).isPresent();
    }
}
