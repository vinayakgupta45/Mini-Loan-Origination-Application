package com.loanorigination.service;

import com.loanorigination.dao.CustomerDao;
import com.loanorigination.dao.DisbursementDao;
import com.loanorigination.dao.LoanApplicationDao;
import com.loanorigination.model.Customer;
import com.loanorigination.model.Disbursement;
import com.loanorigination.model.LoanApplication;
import com.loanorigination.utility.InputValidator;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

/**
 * Generates a formatted TXT application form for a loan application.
 */
public class ApplicationFormService {

    private static final DateTimeFormatter DT_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final String DEFAULT_OUTPUT_DIR = "generated-forms";

    private final LoanApplicationDao loanApplicationDao;
    private final CustomerDao customerDao;
    private final DisbursementDao disbursementDao;

    public ApplicationFormService() {
        this(new LoanApplicationDao(), new CustomerDao(), new DisbursementDao());
    }

    public ApplicationFormService(LoanApplicationDao loanApplicationDao,
                                  CustomerDao customerDao,
                                  DisbursementDao disbursementDao) {
        this.loanApplicationDao = loanApplicationDao;
        this.customerDao = customerDao;
        this.disbursementDao = disbursementDao;
    }

    /**
     * Generates a TXT application form in the default output directory.
     */
    public Path generateApplicationForm(long applicationId) throws SQLException, IOException {
        return generateApplicationForm(applicationId, Path.of(DEFAULT_OUTPUT_DIR));
    }

    /**
     * Generates a TXT application form for the given application ID in the specified directory.
     */
    public Path generateApplicationForm(long applicationId, Path outputDir) throws SQLException, IOException {
        LoanApplication app = loanApplicationDao.findById(applicationId)
                .orElseThrow(() -> new IllegalArgumentException("Loan application not found with ID: " + applicationId));

        Customer customer = customerDao.findById(app.getCustomerId())
                .orElseThrow(() -> new IllegalStateException("Customer not found with ID: " + app.getCustomerId()));

        Optional<Disbursement> disbursementOpt = disbursementDao.findByApplicationId(applicationId);

        Files.createDirectories(outputDir);
        Path outputFile = outputDir.resolve("ApplicationForm_" + app.getApplicationNumber() + ".txt");

        String content = buildFormContent(customer, app, disbursementOpt.orElse(null));
        Files.writeString(outputFile, content, StandardCharsets.UTF_8);
        return outputFile.toAbsolutePath();
    }

    private String buildFormContent(Customer customer, LoanApplication app, Disbursement disbursement) {
        int age = InputValidator.calculateCompletedYears(customer.getDateOfBirth(), LocalDate.now());
        StringBuilder sb = new StringBuilder();
        sb.append("========================================================================\n");
        sb.append("                  MINI LOAN ORIGINATION APPLICATION FORM                \n");
        sb.append("========================================================================\n");
        sb.append("Generated On         : ").append(LocalDateTime.now().format(DT_FMT)).append('\n');
        sb.append("Application ID       : ").append(app.getApplicationId()).append('\n');
        sb.append("Application Number   : ").append(app.getApplicationNumber()).append('\n');
        sb.append("Application Status   : ").append(app.getApplicationStatus()).append('\n');
        sb.append("Branch               : ").append(app.getBranchCode()).append(" - ").append(app.getBranchName()).append('\n');
        sb.append('\n');
        sb.append("------------------------- 1. CUSTOMER DETAILS --------------------------\n");
        sb.append("Customer ID          : ").append(customer.getCustomerId()).append('\n');
        sb.append("Customer Name        : ").append(customer.getCustomerName()).append('\n');
        sb.append("Date of Birth        : ").append(customer.getDateOfBirth()).append(" (Age: ").append(age).append(" years)\n");
        sb.append("Mobile Number        : ").append(customer.getMobileNumber()).append('\n');
        sb.append('\n');
        sb.append("----------------------- 2. LOAN & EMI DETAILS --------------------------\n");
        sb.append("Loan Product         : ").append(app.getProduct()).append('\n');
        sb.append("Requested Amount     : Rs. ").append(app.getRequestedAmount()).append('\n');
        sb.append("Tenure               : ").append(app.getTenureMonths()).append(" months\n");
        sb.append("Annual Interest Rate : ").append(app.getAnnualInterestRate()).append("% p.a.\n");
        sb.append("Monthly Net Income   : Rs. ").append(app.getMonthlyNetIncome()).append('\n');
        sb.append("Existing Obligations : Rs. ").append(app.getExistingMonthlyObligations()).append('\n');
        sb.append("Monthly EMI          : ")
                .append(app.getProposedEmi() != null ? "Rs. " + app.getProposedEmi() : "Not calculated").append('\n');
        sb.append("FOIR Percentage      : ")
                .append(app.getFoirPercentage() != null ? app.getFoirPercentage() + "%" : "Not calculated").append('\n');
        sb.append('\n');
        sb.append("------------------- 3. ELIGIBILITY & APPROVAL DETAILS ------------------\n");
        sb.append("Created Date         : ")
                .append(app.getCreatedDate() != null ? app.getCreatedDate().format(DT_FMT) : "-").append('\n');
        sb.append("Submission Date      : ")
                .append(app.getSubmissionDate() != null ? app.getSubmissionDate().format(DT_FMT) : "-").append('\n');
        sb.append("Eligibility Result   : ")
                .append(app.getEligibilityResult() != null ? app.getEligibilityResult() : "Pending submission").append('\n');
        sb.append("Eligibility Reasons  : ")
                .append(app.getEligibilityReasons() != null ? app.getEligibilityReasons() : "-").append('\n');
        sb.append("Reviewer Code        : ")
                .append(app.getReviewerCode() != null ? app.getReviewerCode() : (app.getReviewerName() != null ? app.getReviewerName() : "-")).append('\n');
        sb.append("Decision Date        : ")
                .append(app.getReviewedDate() != null ? app.getReviewedDate().format(DT_FMT) : "-").append('\n');
        sb.append("Decision Reason      : ")
                .append(app.getDecisionReason() != null ? app.getDecisionReason() : "-").append('\n');

        if (disbursement != null) {
            sb.append('\n');
            sb.append("----------------------- 4. DISBURSEMENT DETAILS ------------------------\n");
            sb.append("Disbursement Ref     : ").append(disbursement.getDisbursementReference()).append('\n');
            sb.append("Disbursed Amount     : Rs. ").append(disbursement.getDisbursedAmount()).append('\n');
            sb.append("Beneficiary Account  : ").append(disbursement.getAccountNumber()).append('\n');
            sb.append("IFSC Code            : ").append(disbursement.getIfscCode()).append('\n');
            sb.append("Disbursed Date       : ")
                    .append(disbursement.getDisbursedDate() != null ? disbursement.getDisbursedDate().format(DT_FMT) : "-").append('\n');
            sb.append("Disbursed By         : ")
                    .append(disbursement.getDisbursedBy() != null ? disbursement.getDisbursedBy() : "-").append('\n');
        }

        sb.append("========================================================================\n");
        return sb.toString();
    }
}
