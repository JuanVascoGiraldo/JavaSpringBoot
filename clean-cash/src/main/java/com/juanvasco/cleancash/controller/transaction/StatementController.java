package com.juanvasco.cleancash.controller.transaction;

import com.juanvasco.cleancash.dto.transaction.ImportMovementsRequest;
import com.juanvasco.cleancash.dto.transaction.ImportMovementsResponse;
import com.juanvasco.cleancash.dto.transaction.StatementRequest;
import com.juanvasco.cleancash.dto.transaction.StatementResponse;
import com.juanvasco.cleancash.security.CurrentUser;
import com.juanvasco.cleancash.service.StatementImportService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Bank statement reading and import. Documentation in {@link StatementApi}. */
@RestController
@RequestMapping("/api/transactions")
public class StatementController implements StatementApi {

    private final StatementImportService statements;

    public StatementController(StatementImportService statements) {
        this.statements = statements;
    }

    @Override
    @PostMapping("/statement")
    public StatementResponse read(@CurrentUser UUID userId, @Valid @RequestBody StatementRequest request) {
        return statements.read(userId, request.file());
    }

    @Override
    @PostMapping("/import")
    public ImportMovementsResponse importMovements(@CurrentUser UUID userId,
                                                   @Valid @RequestBody ImportMovementsRequest request) {
        return statements.importMovements(userId, request);
    }
}
