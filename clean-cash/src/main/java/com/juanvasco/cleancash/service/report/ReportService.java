package com.juanvasco.cleancash.service.report;

import com.juanvasco.cleancash.config.TimeProvider;
import com.juanvasco.cleancash.dto.report.GenerateReportRequest;
import com.juanvasco.cleancash.dto.report.ReportItemResponse;
import com.juanvasco.cleancash.dto.report.ReportsResponse;
import com.juanvasco.cleancash.entity.goal.Goal;
import com.juanvasco.cleancash.entity.report.ReportType;
import com.juanvasco.cleancash.entity.transaction.BillConcept;
import com.juanvasco.cleancash.entity.transaction.IncomeConcept;
import com.juanvasco.cleancash.entity.transaction.Transaction;
import com.juanvasco.cleancash.entity.transaction.TransactionType;
import com.juanvasco.cleancash.entity.user.User;
import com.juanvasco.cleancash.entity.user.UserEmail;
import com.juanvasco.cleancash.exception.UserNotFoundException;
import com.juanvasco.cleancash.integration.mail.EmailNotificationService;
import com.juanvasco.cleancash.repository.GoalRepository;
import com.juanvasco.cleancash.repository.TransactionRepository;
import com.juanvasco.cleancash.repository.UserEmailRepository;
import com.juanvasco.cleancash.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Reports: every bill and income as dated movements. Recurring movements are expanded into one
 * item per occurrence up to today (or their end date), goal payments count as bills and a
 * completed goal counts as an income.
 */
@Service
public class ReportService {

    private static final Logger log = LoggerFactory.getLogger(ReportService.class);

    private final TransactionRepository transactions;
    private final GoalRepository goals;
    private final UserRepository users;
    private final UserEmailRepository emails;
    private final PdfReportRenderer pdfRenderer;
    private final EmailNotificationService notifications;
    private final TimeProvider time;

    public ReportService(TransactionRepository transactions, GoalRepository goals, UserRepository users,
                         UserEmailRepository emails, PdfReportRenderer pdfRenderer,
                         EmailNotificationService notifications, TimeProvider time) {
        this.transactions = transactions;
        this.goals = goals;
        this.users = users;
        this.emails = emails;
        this.pdfRenderer = pdfRenderer;
        this.notifications = notifications;
        this.time = time;
    }

    @Transactional(readOnly = true)
    public ReportsResponse getAll(UUID userId) {
        ReportData data = collect(userId);
        return new ReportsResponse(toResponse(data.bills()), toResponse(data.incomes()));
    }

    /** Builds the PDF report for the requested type and dates and sends it to the primary email. */
    @Transactional(readOnly = true)
    public void generate(UUID userId, GenerateReportRequest request) {
        User user = users.findById(userId).orElseThrow(() -> new UserNotFoundException(userId.toString()));
        String email = emails.findFirstByUserIdAndPrimaryTrue(userId).map(UserEmail::getValue)
                .orElseThrow(() -> new UserNotFoundException(userId.toString()));

        ReportType type = request.typeReport();
        boolean includeBills = type != ReportType.INCOME;
        boolean includeIncomes = type != ReportType.BILLING;
        ReportData all = collect(userId);
        ReportData data = filter(new ReportData(includeBills ? all.bills() : List.of(),
                includeIncomes ? all.incomes() : List.of()), request.fromDate(), request.toDate());

        ReportSummary summary = ReportSummary.build(data, request.fromDate(), request.toDate(), user.getFullName(),
                includeBills, includeIncomes, time.today());
        byte[] pdf = pdfRenderer.render(data, summary);
        notifications.sendReport(email, pdf, summary);
        log.info("Report of type {} generated for user {} ({} bytes)", type, userId, pdf.length);
    }

    ReportData collect(UUID userId) {
        LocalDate today = time.today();
        // Goals that started before today; payments of future goals are not counted yet
        List<Goal> startedGoals = goals.findByUserIdAndDeletedAtIsNullOrderByCreatedAtAsc(userId).stream()
                .filter(goal -> goal.getStartDate().isBefore(today))
                .toList();

        List<ReportItem> bills = new ArrayList<>();
        transactionsOf(userId, TransactionType.BILL).forEach(t -> bills.addAll(expand(t, today)));
        for (Goal goal : startedGoals) {
            goal.getActivePayments().forEach(payment -> bills.add(new ReportItem(
                    "Abono a la meta \"" + goal.getTitle() + "\"", BillConcept.GOAL_PAYMENT.code(),
                    payment.getAmount(), payment.getPaymentDate())));
        }

        List<ReportItem> incomes = new ArrayList<>();
        transactionsOf(userId, TransactionType.INCOME).forEach(t -> incomes.addAll(expand(t, today)));
        for (Goal goal : startedGoals) {
            if (goal.isCompleted() && goal.getAmountPaid().signum() > 0) {
                incomes.add(new ReportItem("Meta \"" + goal.getTitle() + "\" alcanzada",
                        IncomeConcept.GOAL_PAYMENT.code(), goal.getAmountPaid(),
                        goal.getEndDate() != null ? goal.getEndDate() : today));
            }
        }
        return new ReportData(bills, incomes);
    }

    private List<Transaction> transactionsOf(UUID userId, TransactionType type) {
        return transactions.findByUserIdAndTypeAndDeletedAtIsNullOrderByStartDateAscCreatedAtAsc(userId, type);
    }

    static List<ReportItem> expand(Transaction t, LocalDate today) {
        if (t.isUnique() || t.getFinancialPeriod() == null) {
            return List.of(new ReportItem(t.getTitle(), t.conceptCode(), t.getAmount(), t.getStartDate()));
        }
        LocalDate limit = t.getEndDate() != null && t.getEndDate().isBefore(today) ? t.getEndDate() : today;
        String title = (t.isBill() ? "Gasto periodico: " : "Ingreso periodico: ") + "\"" + t.getTitle() + "\"";
        return PeriodicDates.between(t.getStartDate(), t.getFinancialPeriod(), limit).stream()
                .map(date -> new ReportItem(title, t.conceptCode(), t.getAmount(), date))
                .toList();
    }

    /** Inclusive date range; a missing date means no limit on that side. */
    static ReportData filter(ReportData data, LocalDate from, LocalDate to) {
        if (from == null && to == null) {
            return data;
        }
        LocalDate start = from == null ? LocalDate.MIN : from;
        LocalDate end = to == null ? LocalDate.MAX : to;
        return new ReportData(
                data.bills().stream().filter(i -> !i.date().isBefore(start) && !i.date().isAfter(end)).toList(),
                data.incomes().stream().filter(i -> !i.date().isBefore(start) && !i.date().isAfter(end)).toList());
    }

    private static List<ReportItemResponse> toResponse(List<ReportItem> items) {
        return items.stream()
                .map(i -> new ReportItemResponse(i.title(), i.concept(), i.amount(), i.date()))
                .toList();
    }
}
