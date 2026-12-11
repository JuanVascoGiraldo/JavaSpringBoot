package com.juanvasco.cleancash.service;

import com.juanvasco.cleancash.config.TimeProvider;
import com.juanvasco.cleancash.dto.transaction.ImportMovementRequest;
import com.juanvasco.cleancash.dto.transaction.ImportMovementsRequest;
import com.juanvasco.cleancash.dto.transaction.ImportMovementsResponse;
import com.juanvasco.cleancash.dto.transaction.StatementMovementResponse;
import com.juanvasco.cleancash.dto.transaction.StatementResponse;
import com.juanvasco.cleancash.dto.transaction.StatementSummaryResponse;
import com.juanvasco.cleancash.entity.transaction.Transaction;
import com.juanvasco.cleancash.exception.ImportLimitExceededException;
import com.juanvasco.cleancash.exception.InvalidAmountException;
import com.juanvasco.cleancash.exception.StatementNotReadableException;
import com.juanvasco.cleancash.exception.StatementTooLargeException;
import com.juanvasco.cleancash.repository.TransactionRepository;
import com.juanvasco.cleancash.service.statement.DuplicateFilter;
import com.juanvasco.cleancash.service.statement.MovementKey;
import com.juanvasco.cleancash.service.statement.StatementParser;
import com.juanvasco.cleancash.service.statement.StatementResult;
import com.juanvasco.cleancash.service.statement.StatementSummary;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

/**
 * Bank statement import in two steps: read the PDF (the user reviews the movements)
 * and import the confirmed ones as unique movements grouped by the statement hash.
 */
@Service
public class StatementImportService {

    /** The frontend sends the PDF in base64; 3 MB keeps the request under the hosting limits. */
    public static final int MAX_PDF_BYTES = 3 * 1024 * 1024;
    public static final int MAX_MOVEMENTS = 300;

    private static final Logger log = LoggerFactory.getLogger(StatementImportService.class);
    private static final byte[] PDF_MAGIC = "%PDF".getBytes(StandardCharsets.US_ASCII);

    private final StatementParser parser;
    private final TransactionRepository transactions;
    private final TimeProvider time;

    public StatementImportService(StatementParser parser, TransactionRepository transactions, TimeProvider time) {
        this.parser = parser;
        this.transactions = transactions;
        this.time = time;
    }

    /**
     * Reads the statement and marks the movements that were already imported from the same file.
     * Not transactional: the Claude call can take minutes and must not hold a database connection.
     */
    public StatementResponse read(UUID userId, String file) {
        byte[] pdf = decode(file);
        String groupId = groupId(pdf);
        DuplicateFilter duplicates = new DuplicateFilter(importedKeys(userId, groupId));
        log.info("Reading bank statement for user {} ({} bytes, group {})", userId, pdf.length, groupId);

        StatementResult result = parser.parse(pdf);
        List<StatementMovementResponse> movements = result.movements().stream()
                .map(m -> new StatementMovementResponse(m.date(), m.title(), m.description(), m.amount(),
                        m.type(), m.concept(), m.ownTransfer(),
                        duplicates.isDuplicate(MovementKey.of(m.date(), m.amount(), m.type(), m.description()))))
                .toList();
        StatementSummary s = result.summary();
        StatementSummaryResponse summary = new StatementSummaryResponse(s.bank(), s.periodStart(), s.periodEnd(),
                s.reportedCharges(), s.reportedCredits(), s.detectedCharges(), s.detectedCredits(), s.totalsMatch());
        int alreadyImported = (int) movements.stream().filter(StatementMovementResponse::alreadyImported).count();
        return new StatementResponse(groupId, movements, summary, alreadyImported);
    }

    /** Saves the confirmed movements. Those already imported from the same statement are skipped. */
    @Transactional
    public ImportMovementsResponse importMovements(UUID userId, ImportMovementsRequest request) {
        if (request.movements().size() > MAX_MOVEMENTS) {
            throw new ImportLimitExceededException();
        }
        if (request.movements().isEmpty()) {
            return new ImportMovementsResponse(true, 0, 0);
        }
        DuplicateFilter duplicates = request.groupId() == null
                ? DuplicateFilter.empty()
                : new DuplicateFilter(importedKeys(userId, request.groupId()));
        Instant now = time.now();
        List<Transaction> toSave = new ArrayList<>();
        int skipped = 0;
        for (ImportMovementRequest movement : request.movements()) {
            if (movement.amount().signum() <= 0) {
                throw new InvalidAmountException();
            }
            if (duplicates.isDuplicate(MovementKey.of(movement.date(), movement.amount(), movement.type(),
                    movement.description()))) {
                skipped++;
                continue;
            }
            toSave.add(Transaction.imported(userId, movement.type(), movement.concept(), movement.amount(),
                    movement.date(), movement.title(), movement.description(), request.groupId(), now));
        }
        transactions.saveAll(toSave);
        log.info("Movements imported for user {}: {} imported, {} skipped (group {})",
                userId, toSave.size(), skipped, request.groupId());
        return new ImportMovementsResponse(true, toSave.size(), skipped);
    }

    private List<MovementKey> importedKeys(UUID userId, String groupId) {
        return transactions.findByUserIdAndGroupIdAndDeletedAtIsNull(userId, groupId).stream()
                .map(t -> MovementKey.of(t.getStartDate(), t.getAmount(), t.getType(), t.getDescription()))
                .toList();
    }

    /** Accepts plain base64 or a data URL; it must be a PDF of at most 3 MB. */
    static byte[] decode(String file) {
        String data = file.startsWith("data:") ? file.substring(file.indexOf(',') + 1) : file;
        byte[] pdf;
        try {
            pdf = Base64.getDecoder().decode(data.strip());
        } catch (IllegalArgumentException invalid) {
            throw new StatementNotReadableException();
        }
        if (pdf.length > MAX_PDF_BYTES) {
            throw new StatementTooLargeException();
        }
        if (pdf.length < PDF_MAGIC.length) {
            throw new StatementNotReadableException();
        }
        for (int i = 0; i < PDF_MAGIC.length; i++) {
            if (pdf[i] != PDF_MAGIC[i]) {
                throw new StatementNotReadableException();
            }
        }
        return pdf;
    }

    /** The statement id is the SHA-256 of the file: reading the same PDF twice gives the same group. */
    static String groupId(byte[] pdf) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(pdf));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
