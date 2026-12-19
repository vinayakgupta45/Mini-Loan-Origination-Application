package com.loanorigination.service;

import com.loanorigination.config.DatabaseConfig;
import com.loanorigination.dao.LoanApplicationDao;
import com.loanorigination.dao.SystemAlertDao;
import com.loanorigination.dao.UtilityRunDao;
import com.loanorigination.model.LoanApplication;
import com.loanorigination.model.PendingReviewDto;
import com.loanorigination.model.SystemAlert;
import com.loanorigination.model.UtilityRun;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Scheduled and on-demand utility that detects UNDER_REVIEW applications pending
 * for more than 2 calendar days, raises REVIEW_OVERDUE alerts without duplicates,
 * exports pending reviews to CSV with an OverdueFlag column, and logs UTILITY_RUN.
 */
public class OverdueReviewService {

    public static final String UTILITY_NAME = "OVERDUE_REVIEW_UTILITY";
    public static final String ALERT_TYPE_OVERDUE = "REVIEW_OVERDUE";
    private static final DateTimeFormatter FILE_TS_FMT = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");
    private static final DateTimeFormatter CSV_DT_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final LoanApplicationDao loanApplicationDao;
    private final SystemAlertDao systemAlertDao;
    private final UtilityRunDao utilityRunDao;
    private ScheduledExecutorService scheduler;

    public OverdueReviewService() {
        this(new LoanApplicationDao(), new SystemAlertDao(), new UtilityRunDao());
    }

    public OverdueReviewService(LoanApplicationDao loanApplicationDao,
                                SystemAlertDao systemAlertDao,
                                UtilityRunDao utilityRunDao) {
        this.loanApplicationDao = loanApplicationDao;
        this.systemAlertDao = systemAlertDao;
        this.utilityRunDao = utilityRunDao;
    }

    /**
     * Starts a background ScheduledExecutorService that runs periodically.
     */
    public synchronized void startScheduler(long initialDelayMinutes, long periodMinutes) {
        if (scheduler != null && !scheduler.isShutdown()) {
            return;
        }
        scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread t = new Thread(runnable, "overdue-review-scheduler");
            t.setDaemon(true);
            return t;
        });
        scheduler.scheduleAtFixedRate(() -> {
            try {
                runOverdueCheckNow();
            } catch (Exception e) {
                System.err.println("[Scheduled Overdue Utility Error] " + e.getMessage());
            }
        }, initialDelayMinutes, periodMinutes, TimeUnit.MINUTES);
    }

    public synchronized void stopScheduler() {
        if (scheduler != null && !scheduler.isShutdown()) {
            scheduler.shutdownNow();
        }
    }

    public UtilityRun runOverdueCheckNow() throws SQLException, IOException {
        return runOverdueCheckNow(Path.of("exports"));
    }

    /**
     * Executes overdue review detection, alert creation, CSV export, and UTILITY_RUN logging.
     */
    public UtilityRun runOverdueCheckNow(Path exportDirectory) throws SQLException, IOException {
        LocalDateTime startedAt = LocalDateTime.now();
        UtilityRun run = new UtilityRun();
        run.setUtilityName(UTILITY_NAME);
        run.setStartedAt(startedAt);

        try {
            List<PendingReviewDto> pendingReviews = loanApplicationDao.findPendingReviewsWithCustomer();
            int overdueCount = 0;
            int alertsCreated = 0;

            try (Connection conn = DatabaseConfig.getConnection()) {
                conn.setAutoCommit(false);
                try {
                    for (PendingReviewDto dto : pendingReviews) {
                        if (!dto.isOverdue()) {
                            continue;
                        }
                        overdueCount++;
                        long appId = dto.getApplication().getApplicationId();
                        if (!systemAlertDao.existsAlert(conn, appId, ALERT_TYPE_OVERDUE)) {
                            SystemAlert alert = new SystemAlert();
                            alert.setApplicationId(appId);
                            alert.setAlertType(ALERT_TYPE_OVERDUE);
                            alert.setSeverity("HIGH");
                            alert.setResolved(false);
                            alert.setMessage(String.format(
                                    "Application %s for customer %s has been pending in UNDER_REVIEW for %d calendar days.",
                                    dto.getApplication().getApplicationNumber(),
                                    dto.getCustomer().getCustomerName(),
                                    dto.getDaysPending()));
                            systemAlertDao.insert(conn, alert);
                            alertsCreated++;
                        }
                    }
                    conn.commit();
                } catch (SQLException ex) {
                    conn.rollback();
                    throw ex;
                }
            }

            Path csvPath = exportPendingReviewsCsv(pendingReviews, exportDirectory, startedAt);

            run.setRunStatus("SUCCESS");
            run.setRecordsProcessed(pendingReviews.size());
            run.setRecordsSucceeded(alertsCreated);
            run.setRecordsFailed(0);
            run.setOutputFilePath(csvPath.toAbsolutePath().toString());
            run.setCompletedAt(LocalDateTime.now());
            run.setSummary(String.format(
                    "Checked %d pending review(s); found %d overdue (>2 days); created %d new alert(s).",
                    pendingReviews.size(), overdueCount, alertsCreated));

            return utilityRunDao.insert(run);
        } catch (SQLException | IOException ex) {
            run.setRunStatus("FAILED");
            run.setRecordsFailed(1);
            run.setCompletedAt(LocalDateTime.now());
            run.setErrorMessage(ex.getMessage());
            run.setSummary("Overdue review utility failed: " + ex.getMessage());
            try {
                utilityRunDao.insert(run);
            } catch (SQLException ignored) {
                // Best-effort logging when utility itself fails
            }
            throw ex;
        }
    }

    private Path exportPendingReviewsCsv(List<PendingReviewDto> pendingReviews,
                                         Path exportDirectory,
                                         LocalDateTime timestamp) throws IOException {
        Files.createDirectories(exportDirectory);
        Path csvFile = exportDirectory.resolve("pending_reviews_" + timestamp.format(FILE_TS_FMT) + ".csv");

        StringBuilder csv = new StringBuilder();
        csv.append("ApplicationId,ApplicationNumber,CustomerId,CustomerName,MobileNumber,Product,"
                + "RequestedAmount,SubmissionDate,DaysPending,OverdueFlag\n");

        for (PendingReviewDto dto : pendingReviews) {
            LoanApplication app = dto.getApplication();
            String subDate = dto.getReferenceSubmissionDate() != null
                    ? dto.getReferenceSubmissionDate().format(CSV_DT_FMT)
                    : "";
            csv.append(app.getApplicationId()).append(',')
                    .append(escapeCsv(app.getApplicationNumber())).append(',')
                    .append(app.getCustomerId()).append(',')
                    .append(escapeCsv(dto.getCustomer().getCustomerName())).append(',')
                    .append(escapeCsv(dto.getCustomer().getMobileNumber())).append(',')
                    .append(app.getProduct()).append(',')
                    .append(app.getRequestedAmount()).append(',')
                    .append(escapeCsv(subDate)).append(',')
                    .append(dto.getDaysPending()).append(',')
                    .append(dto.isOverdue() ? "YES" : "NO")
                    .append('\n');
        }

        Files.writeString(csvFile, csv.toString(), StandardCharsets.UTF_8);
        return csvFile;
    }

    private String escapeCsv(String value) {
        if (value == null) {
            return "";
        }
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }
}
