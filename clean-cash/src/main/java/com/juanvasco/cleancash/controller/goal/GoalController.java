package com.juanvasco.cleancash.controller.goal;

import com.juanvasco.cleancash.dto.common.SuccessResponse;
import com.juanvasco.cleancash.dto.goal.AddPaymentRequest;
import com.juanvasco.cleancash.dto.goal.CreateGoalRequest;
import com.juanvasco.cleancash.dto.goal.GoalResponse;
import com.juanvasco.cleancash.dto.goal.UpdateGoalRequest;
import com.juanvasco.cleancash.security.CurrentUser;
import com.juanvasco.cleancash.service.GoalService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Savings goals and their payments. Documentation in {@link GoalApi}. */
@RestController
@RequestMapping("/api/goals")
public class GoalController implements GoalApi {

    private final GoalService goals;

    public GoalController(GoalService goals) {
        this.goals = goals;
    }

    @Override
    @PostMapping
    public SuccessResponse create(@CurrentUser UUID userId, @Valid @RequestBody CreateGoalRequest request) {
        goals.create(userId, request);
        return SuccessResponse.OK;
    }

    @Override
    @PutMapping
    public SuccessResponse update(@CurrentUser UUID userId, @Valid @RequestBody UpdateGoalRequest request) {
        goals.update(userId, request);
        return SuccessResponse.OK;
    }

    @Override
    @PostMapping("/delete/{id}")
    public SuccessResponse delete(@CurrentUser UUID userId, @PathVariable UUID id) {
        goals.delete(userId, id);
        return SuccessResponse.OK;
    }

    @Override
    @PutMapping("/finish/{id}")
    public SuccessResponse finish(@CurrentUser UUID userId, @PathVariable UUID id) {
        goals.finish(userId, id);
        return SuccessResponse.OK;
    }

    @Override
    @PostMapping("/payment")
    public SuccessResponse addPayment(@CurrentUser UUID userId, @Valid @RequestBody AddPaymentRequest request) {
        goals.addPayment(userId, request);
        return SuccessResponse.OK;
    }

    @Override
    @PostMapping("/delete/payment/{goalId}/{paymentId}")
    public SuccessResponse deletePayment(@CurrentUser UUID userId, @PathVariable UUID goalId,
                                         @PathVariable UUID paymentId) {
        goals.deletePayment(userId, goalId, paymentId);
        return SuccessResponse.OK;
    }

    @Override
    @GetMapping
    public List<GoalResponse> list(@CurrentUser UUID userId) {
        return goals.list(userId);
    }
}
