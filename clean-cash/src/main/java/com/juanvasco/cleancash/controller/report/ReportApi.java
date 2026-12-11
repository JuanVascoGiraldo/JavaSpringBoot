package com.juanvasco.cleancash.controller.report;

import com.juanvasco.cleancash.dto.common.SuccessResponse;
import com.juanvasco.cleancash.dto.report.GenerateReportRequest;
import com.juanvasco.cleancash.dto.report.ReportsResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.util.UUID;

/** OpenAPI documentation of the report endpoints. */
@Tag(name = "reports", description = "Movements for charts and PDF reports sent by email")
@SecurityRequirement(name = "session")
public interface ReportApi {

    @Operation(summary = "All bills and incomes as dated movements",
            description = "Recurring movements are expanded up to today; goal payments appear as bills "
                    + "and completed goals as incomes (concept 99).")
    ReportsResponse getAll(UUID userId);

    @Operation(summary = "Generate the PDF report and send it to the user's email",
            description = "type_report: 0 = bills and incomes, 1 = bills, 2 = incomes. Dates are optional and inclusive.")
    @ApiResponse(responseCode = "200", description = "Report sent")
    @ApiResponse(responseCode = "422", description = "Invalid report type or dates")
    SuccessResponse generate(UUID userId, GenerateReportRequest request);
}
