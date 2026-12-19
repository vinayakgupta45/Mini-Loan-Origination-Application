package com.loanorigination;

import com.loanorigination.config.DatabaseConfig;
import com.loanorigination.dao.ApplicationHistoryDao;
import com.loanorigination.dao.CoreBankingDao;
import com.loanorigination.dao.CustomerDao;
import com.loanorigination.dao.DisbursementDao;
import com.loanorigination.dao.LoanApplicationDao;
import com.loanorigination.dao.SystemAlertDao;
import com.loanorigination.dao.UtilityRunDao;
import com.loanorigination.model.ApplicationHistory;
import com.loanorigination.model.ApplicationStatus;
import com.loanorigination.model.CoreBankingRecord;
import com.loanorigination.model.Customer;
import com.loanorigination.model.Disbursement;
import com.loanorigination.model.LoanApplication;
import com.loanorigination.model.LoanProduct;
import com.loanorigination.model.ReportTable;
import com.loanorigination.model.SystemAlert;
import com.loanorigination.model.UtilityRun;
import com.loanorigination.service.ApplicationFormService;
import com.loanorigination.service.CoreBankingService;
import com.loanorigination.service.CustomerService;
import com.loanorigination.service.DisbursementService;
import com.loanorigination.service.LoanApplicationService;
import com.loanorigination.service.OverdueReviewService;
import com.loanorigination.service.ReportService;
import com.loanorigination.service.ReviewerService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * End-to-end integration tests for Part 2 features against MySQL (mini_loan_db).
 * Every test creates isolated test records and removes only those test records afterward.
 */
class Part2IntegrationTest {

    private final CustomerService customerService = new CustomerService();
    private final LoanApplicationService loanApplicationService = new LoanApplicationService();
    private final ReviewerService reviewerService = new ReviewerService();
    private final DisbursementService disbursementService = new DisbursementService();
    private final ApplicationFormService applicationFormService = new ApplicationFormService();
    private final OverdueReviewService overdueReviewService = new OverdueReviewService();
    private final ReportService reportService = new ReportService();

    private final LoanApplicationDao loanApplicationDao = new LoanApplicationDao();
    private final DisbursementDao disbursementDao = new DisbursementDao();
    private final SystemAlertDao systemAlertDao = new SystemAlertDao();
    private final CoreBankingDao coreBankingDao = new CoreBankingDao();

    private final List<Long> createdAppIds = new ArrayList<>();
    private final List<Long> createdCustomerIds = new ArrayList<>();
    private final List<Long> createdUtilityRunIds = new ArrayList<>();

    @AfterEach
    void cleanupOnlyTestRecords() throws SQLException {
        try (Connection conn = DatabaseConfig.getConnection()) {
            conn.setAutoCommit(false);
            try {
                for (Long appId : createdAppIds) {
                    deleteById(conn, "DELETE FROM NG_CORE_BANKING WHERE application_id = ?", appId);
                    deleteById(conn, "DELETE FROM DISBURSEMENT WHERE application_id = ?", appId);
                    deleteById(conn, "DELETE FROM SYSTEM_ALERTS WHERE application_id = ?", appId);
                    deleteById(conn, "DELETE FROM APPLICATION_HISTORY WHERE application_id = ?", appId);
                    deleteById(conn, "DELETE FROM LOAN_APPLICATION WHERE application_id = ?", appId);
                }
                for (Long custId : createdCustomerIds) {
                    deleteById(conn, "DELETE FROM CUSTOMER WHERE customer_id = ?", custId);
                }
                for (Long runId : createdUtilityRunIds) {
                    deleteById(conn, "DELETE FROM UTILITY_RUN WHERE run_id = ?", runId);
                }
                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        }
        createdAppIds.clear();
        createdCustomerIds.clear();
        createdUtilityRunIds.clear();
    }

    @Test
    void reviewerApprovalAndRejection_enforcesMandatoryReasonAndValidTransitions() throws Exception {
        Customer customer = createTestCustomer("Reviewer Test User", "9000010001");
        LoanApplication app = createAndSubmitEligiblePersonalLoan(customer.getCustomerId());

        // Missing rejection reason must fail and keep UNDER_REVIEW
        assertThrows(IllegalArgumentException.class, () ->
                reviewerService.rejectApplication(app.getApplicationId(), "REV101", "   "));
        assertEquals(ApplicationStatus.UNDER_REVIEW,
                loanApplicationDao.findById(app.getApplicationId()).orElseThrow().getApplicationStatus());

        // Approve UNDER_REVIEW -> APPROVED
        LoanApplication approved = reviewerService.approveApplication(app.getApplicationId(), "REV101", "Income verified");
        assertEquals(ApplicationStatus.APPROVED, approved.getApplicationStatus());
        assertEquals("REV101", approved.getReviewerCode());
        assertNotNull(approved.getReviewedDate());
        assertEquals("Income verified", approved.getDecisionReason());

        // Invalid status transition: cannot reject or re-approve an APPROVED application
        assertThrows(IllegalStateException.class, () ->
                reviewerService.rejectApplication(app.getApplicationId(), "REV102", "Late rejection"));

        // Second application tested for valid rejection with mandatory reason
        LoanApplication eduApp = createAndSubmitEligibleEducationLoan(customer.getCustomerId());
        LoanApplication rejected = reviewerService.rejectApplication(
                eduApp.getApplicationId(), "REV102", "Incomplete university documents");
        assertEquals(ApplicationStatus.REJECTED, rejected.getApplicationStatus());
        assertEquals("REV102", rejected.getReviewerCode());
        assertEquals("Incomplete university documents", rejected.getDecisionReason());

        List<ApplicationHistory> history = loanApplicationService.getApplicationHistory(eduApp.getApplicationId());
        assertEquals("REJECTED", history.get(history.size() - 1).getNewStatus());
    }

    @Test
    void disbursement_preventsDuplicatesAndRollsBackOnFailure(@TempDir Path tempDir) throws Exception {
        Customer customer = createTestCustomer("Disbursement Test User", "9000010002");
        LoanApplication app = createAndSubmitEligiblePersonalLoan(customer.getCustomerId());

        // Cannot disburse UNDER_REVIEW application
        assertThrows(IllegalStateException.class, () ->
                disbursementService.disburseLoan(app.getApplicationId(), "1234567890", "SBIN0001234", "OP01", "Test"));

        reviewerService.approveApplication(app.getApplicationId(), "REV201", "Approved");

        // Simulate mid-transaction failure during status update to verify JDBC rollback
        LoanApplicationDao failingStatusDao = new LoanApplicationDao() {
            @Override
            public void updateStatus(Connection conn, long applicationId,
                                     ApplicationStatus expectedOldStatus, ApplicationStatus newStatus) throws SQLException {
                throw new SQLException("Simulated mid-transaction failure");
            }
        };
        DisbursementService failingService = new DisbursementService(
                failingStatusDao, new DisbursementDao(), new ApplicationHistoryDao());

        assertThrows(SQLException.class, () ->
                failingService.disburseLoan(app.getApplicationId(), "1234567890", "SBIN0001234", "OP01", "Should rollback"));

        // Verify rollback: no disbursement inserted and application stays APPROVED
        assertFalse(disbursementDao.existsByApplicationId(app.getApplicationId()));
        assertEquals(ApplicationStatus.APPROVED,
                loanApplicationDao.findById(app.getApplicationId()).orElseThrow().getApplicationStatus());

        // Now disburse cleanly
        Disbursement disbursement = disbursementService.disburseLoan(
                app.getApplicationId(), "1234567890", "SBIN0001234", "OP01", "NEFT transfer");
        assertNotNull(disbursement.getDisbursementId());
        assertTrue(disbursement.getDisbursementReference().startsWith("DISB-"));
        assertEquals(app.getRequestedAmount(), disbursement.getDisbursedAmount());
        assertEquals(ApplicationStatus.DISBURSED,
                loanApplicationDao.findById(app.getApplicationId()).orElseThrow().getApplicationStatus());

        // Duplicate disbursement must be prevented
        assertThrows(IllegalStateException.class, () ->
                disbursementService.disburseLoan(app.getApplicationId(), "1234567890", "SBIN0001234", "OP01", "Duplicate"));

        // Generate TXT Application Form
        Path formPath = applicationFormService.generateApplicationForm(app.getApplicationId(), tempDir);
        assertTrue(Files.exists(formPath));
        String formText = Files.readString(formPath, StandardCharsets.UTF_8);
        assertTrue(formText.contains(app.getApplicationNumber()));
        assertTrue(formText.contains("Disbursement Test User"));
        assertTrue(formText.contains(disbursement.getDisbursementReference()));
        assertTrue(formText.contains("REV201"));
    }

    @Test
    void overdueUtility_createsAlertsWithoutDuplicatesAndExportsCsv(@TempDir Path tempDir) throws Exception {
        Customer customer = createTestCustomer("Overdue Test User", "9000010003");
        LoanApplication overdueApp = createAndSubmitEligiblePersonalLoan(customer.getCustomerId());
        LoanApplication freshApp = createAndSubmitEligibleEducationLoan(customer.getCustomerId());

        // Backdate overdueApp submission_date by 4 calendar days
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "UPDATE LOAN_APPLICATION SET submission_date = ? WHERE application_id = ?")) {
            ps.setTimestamp(1, Timestamp.valueOf(LocalDateTime.now().minusDays(4)));
            ps.setLong(2, overdueApp.getApplicationId());
            ps.executeUpdate();
        }

        UtilityRun run1 = overdueReviewService.runOverdueCheckNow(tempDir);
        createdUtilityRunIds.add(run1.getRunId());
        assertEquals("SUCCESS", run1.getRunStatus());
        assertTrue(run1.getRecordsSucceeded() >= 1);

        List<SystemAlert> overdueAlerts = systemAlertDao.findByApplicationId(overdueApp.getApplicationId());
        assertEquals(1, overdueAlerts.size());
        assertEquals("REVIEW_OVERDUE", overdueAlerts.get(0).getAlertType());

        // Fresh app (0 days pending) must NOT have an alert
        assertTrue(systemAlertDao.findByApplicationId(freshApp.getApplicationId()).isEmpty());

        // Verify CSV contains OverdueFlag YES for overdueApp and NO for freshApp
        String csvContent = Files.readString(Path.of(run1.getOutputFilePath()), StandardCharsets.UTF_8);
        assertTrue(csvContent.contains("OverdueFlag"));
        assertTrue(csvContent.contains(overdueApp.getApplicationNumber()));
        assertTrue(csvContent.contains(",YES"));
        assertTrue(csvContent.contains(",NO"));

        // Repeated utility run must NOT create duplicate alerts for the same application
        UtilityRun run2 = overdueReviewService.runOverdueCheckNow(tempDir);
        createdUtilityRunIds.add(run2.getRunId());
        assertEquals(1, systemAlertDao.findByApplicationId(overdueApp.getApplicationId()).size());
    }

    @Test
    void coreBankingPush_supportsRetriesPreventsDuplicatesAndMovesToExitOnSuccess() throws Exception {
        Customer customer = createTestCustomer("Core Banking Test User", "9000010004");
        LoanApplication app = createAndSubmitEligiblePersonalLoan(customer.getCustomerId());
        reviewerService.approveApplication(app.getApplicationId(), "REV301", "Approved for Core Banking test");
        disbursementService.disburseLoan(app.getApplicationId(), "9988776655", "HDFC0000123", "OP02", "Disbursed");

        // Gateway fails on attempt 1, succeeds on attempt 2
        AtomicInteger callCount = new AtomicInteger(0);
        CoreBankingService retryableService = new CoreBankingService(record -> {
            if (record.getApplicationId().equals(app.getApplicationId()) && callCount.incrementAndGet() == 1) {
                throw new RuntimeException("Simulated Core Banking timeout");
            }
        });

        // Attempt 1 -> fails; record stays DISBURSED and NG_CORE_BANKING marks FAILED
        UtilityRun failedRun = retryableService.pushDisbursedApplications();
        createdUtilityRunIds.add(failedRun.getRunId());
        assertEquals(ApplicationStatus.DISBURSED,
                loanApplicationDao.findById(app.getApplicationId()).orElseThrow().getApplicationStatus());

        CoreBankingRecord afterFail = coreBankingDao.findByApplicationId(app.getApplicationId()).orElseThrow();
        assertEquals("FAILED", afterFail.getPushStatus());
        assertEquals(1, afterFail.getRetryCount());
        assertNull(afterFail.getSyncedAt());

        // Attempt 2 (retry) -> succeeds; updates existing row, moves application to EXIT
        UtilityRun successRun = retryableService.pushDisbursedApplications();
        createdUtilityRunIds.add(successRun.getRunId());
        assertEquals(ApplicationStatus.EXIT,
                loanApplicationDao.findById(app.getApplicationId()).orElseThrow().getApplicationStatus());

        CoreBankingRecord afterSuccess = coreBankingDao.findByApplicationId(app.getApplicationId()).orElseThrow();
        assertEquals(afterFail.getCoreRecordId(), afterSuccess.getCoreRecordId()); // No duplicate row
        assertEquals("SUCCESS", afterSuccess.getPushStatus());
        assertEquals(2, afterSuccess.getRetryCount());
        assertNotNull(afterSuccess.getSyncedAt());

        // Attempt 3 -> already EXIT/SUCCESS, nothing pushed again
        UtilityRun repeatRun = retryableService.pushDisbursedApplications();
        createdUtilityRunIds.add(repeatRun.getRunId());
        assertFalse(retryableService.getPendingOrFailedCandidates().stream()
                .anyMatch(r -> r.getApplicationId().equals(app.getApplicationId())));

        // Verify all 6 SQL reports execute cleanly
        ReportTable r1 = reportService.getApplicationRegister();
        ReportTable r2 = reportService.getProductPipeline();
        ReportTable r3a = reportService.getDailyDisbursementReport();
        ReportTable r3b = reportService.getMonthlyDisbursementReport();
        ReportTable r3c = reportService.getQuarterlyDisbursementReport();
        ReportTable r4 = reportService.getOverdueReviewsReport();
        ReportTable r5 = reportService.getCustomersWithoutDisbursement();
        ReportTable r6 = reportService.getRepeatApplicants();

        assertFalse(r1.getRows().isEmpty());
        assertFalse(r2.getRows().isEmpty());
        assertFalse(r3a.getRows().isEmpty());
        assertFalse(r3b.getRows().isEmpty());
        assertFalse(r3c.getRows().isEmpty());
        assertNotNull(r4.getHeaders());
        assertFalse(r5.getRows().isEmpty());
        assertFalse(r6.getRows().isEmpty());
    }

    private Customer createTestCustomer(String name, String mobile) throws SQLException {
        Customer created = customerService.addCustomer(name, LocalDate.of(1994, 6, 15), mobile);
        createdCustomerIds.add(created.getCustomerId());
        return created;
    }

    private LoanApplication createAndSubmitEligiblePersonalLoan(long customerId) throws SQLException {
        LoanApplication draft = loanApplicationService.createDraftApplication(
                customerId, LoanProduct.PERSONAL, "BR999", "Test Branch",
                new BigDecimal("200000.00"), 36, new BigDecimal("60000.00"), new BigDecimal("2000.00"));
        createdAppIds.add(draft.getApplicationId());
        return loanApplicationService.submitApplication(draft.getApplicationId());
    }

    private LoanApplication createAndSubmitEligibleEducationLoan(long customerId) throws SQLException {
        LoanApplication draft = loanApplicationService.createDraftApplication(
                customerId, LoanProduct.EDUCATION, "BR999", "Test Branch",
                new BigDecimal("300000.00"), 60, new BigDecimal("60000.00"), new BigDecimal("2000.00"));
        createdAppIds.add(draft.getApplicationId());
        return loanApplicationService.submitApplication(draft.getApplicationId());
    }

    private void deleteById(Connection conn, String sql, long id) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.executeUpdate();
        }
    }
}
