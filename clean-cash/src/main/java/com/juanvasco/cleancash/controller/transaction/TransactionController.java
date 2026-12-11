package com.juanvasco.cleancash.controller.transaction;

import com.juanvasco.cleancash.dto.common.SuccessResponse;
import com.juanvasco.cleancash.dto.transaction.ModifyTransactionRequest;
import com.juanvasco.cleancash.dto.transaction.RegisterTransactionRequest;
import com.juanvasco.cleancash.dto.transaction.TransactionResponse;
import com.juanvasco.cleancash.security.CurrentUser;
import com.juanvasco.cleancash.service.TransactionService;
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

import static com.juanvasco.cleancash.controller.transaction.TransactionKind.PATTERN;

/**
 * Bills and incomes with one set of methods: {kind} is "bills" or "incomes",
 * so /api/transactions/bills and /api/transactions/incomes keep working as in the original API.
 * Documentation in {@link TransactionApi}.
 */
@RestController
@RequestMapping("/api/transactions")
public class TransactionController implements TransactionApi {

    private final TransactionService transactions;

    public TransactionController(TransactionService transactions) {
        this.transactions = transactions;
    }

    @Override
    @PostMapping("/" + PATTERN)
    public SuccessResponse register(@CurrentUser UUID userId, @PathVariable TransactionKind kind,
                                    @Valid @RequestBody RegisterTransactionRequest request) {
        transactions.register(userId, kind.type(), request);
        return SuccessResponse.OK;
    }

    @Override
    @PutMapping("/" + PATTERN + "/modify")
    public SuccessResponse modify(@CurrentUser UUID userId, @PathVariable TransactionKind kind,
                                  @Valid @RequestBody ModifyTransactionRequest request) {
        transactions.modify(userId, kind.type(), request);
        return SuccessResponse.OK;
    }

    @Override
    @PutMapping("/" + PATTERN + "/finish/{id}")
    public SuccessResponse finish(@CurrentUser UUID userId, @PathVariable TransactionKind kind,
                                  @PathVariable UUID id) {
        transactions.finish(userId, kind.type(), id);
        return SuccessResponse.OK;
    }

    @Override
    @PostMapping("/delete/" + PATTERN + "/{id}")
    public SuccessResponse delete(@CurrentUser UUID userId, @PathVariable TransactionKind kind,
                                  @PathVariable UUID id) {
        transactions.delete(userId, kind.type(), id);
        return SuccessResponse.OK;
    }

    @Override
    @GetMapping("/" + PATTERN)
    public List<TransactionResponse> list(@CurrentUser UUID userId, @PathVariable TransactionKind kind) {
        return transactions.list(userId, kind.type());
    }
}
