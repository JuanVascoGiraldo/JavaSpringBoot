package com.juanvasco.cleancash.controller.report;

import com.juanvasco.cleancash.dto.common.SuccessResponse;
import com.juanvasco.cleancash.dto.report.GenerateReportRequest;
import com.juanvasco.cleancash.dto.report.ReportsResponse;
import com.juanvasco.cleancash.security.CurrentUser;
import com.juanvasco.cleancash.service.report.ReportService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Report data and PDF reports. Documentation in {@link ReportApi}. */
@RestController
@RequestMapping("/api/reports")
public class ReportController implements ReportApi {

    private final ReportService reports;

    public ReportController(ReportService reports) {
        this.reports = reports;
    }

    @Override
    @GetMapping
    public ReportsResponse getAll(@CurrentUser UUID userId) {
        return reports.getAll(userId);
    }

    @Override
    @PostMapping
    public SuccessResponse generate(@CurrentUser UUID userId, @Valid @RequestBody GenerateReportRequest request) {
        reports.generate(userId, request);
        return SuccessResponse.OK;
    }
}
