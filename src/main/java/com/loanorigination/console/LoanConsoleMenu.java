package com.loanorigination.console;

import com.loanorigination.config.LoanProductConfig;
import com.loanorigination.model.ApplicationHistory;
import com.loanorigination.model.ApplicationStatus;
import com.loanorigination.model.CoreBankingRecord;
import com.loanorigination.model.Customer;
import com.loanorigination.model.Disbursement;
import com.loanorigination.model.LoanApplication;
import com.loanorigination.model.LoanProduct;
import com.loanorigination.model.PendingReviewDto;
import com.loanorigination.model.ProductRule;
import com.loanorigination.model.ReportTable;
import com.loanorigination.model.UtilityRun;
import com.loanorigination.service.ApplicationFormService;
import com.loanorigination.service.CoreBankingService;
import com.loanorigination.service.CustomerService;
import com.loanorigination.service.DisbursementService;
import com.loanorigination.service.LoanApplicationService;
import com.loanorigination.service.OverdueReviewService;
import com.loanorigination.service.ReportService;
import com.loanorigination.service.ReviewerService;
import com.loanorigination.utility.ConsoleInputHelper;
import com.loanorigination.utility.InputValidator;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.Scanner;

/**
 * Menu-driven console interface for the Mini Loan Origination Application (Part 1 + Part 2).
 */
public class LoanConsoleMenu {

    private static final DateTimeFormatter DATE_TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final CustomerService customerService;
    private final LoanApplicationService loanApplicationService;
    private final ReviewerService reviewerService;
    private final DisbursementService disbursementService;
    private final ApplicationFormService applicationFormService;
    private final OverdueReviewService overdueReviewService;
    private final CoreBankingService coreBankingService;
    private final ReportService reportService;
    private final ConsoleInputHelper input;

    public LoanConsoleMenu(Scanner scanner) {
        this(scanner, new OverdueReviewService());
    }

    public LoanConsoleMenu(Scanner scanner, OverdueReviewService overdueReviewService) {
        this.customerService = new CustomerService();
        this.loanApplicationService = new LoanApplicationService();
        this.reviewerService = new ReviewerService();
        this.disbursementService = new DisbursementService();
        this.applicationFormService = new ApplicationFormService();
        this.overdueReviewService = overdueReviewService;
        this.coreBankingService = new CoreBankingService();
        this.reportService = new ReportService();
        this.input = new ConsoleInputHelper(scanner);
    }

    public void start() {
        System.out.println("============================================================");
        System.out.println("       MINI LOAN ORIGINATION APPLICATION (PART 1 & 2)       ");
        System.out.println("============================================================");

        boolean running = true;
        while (running) {
            printMainMenu();
            int choice = input.readInt("Enter your choice (1-14): ");

            try {
                switch (choice) {
                    case 1 -> handleAddCustomer();
                    case 2 -> handleSearchCustomer();
                    case 3 -> handleCreateLoanApplication();
                    case 4 -> handleViewLoanApplications();
                    case 5 -> handleEditDraftApplication();
                    case 6 -> handleSubmitLoanApplication();
                    case 7 -> handleViewApplicationHistory();
                    case 8 -> handleReviewerDecision();
                    case 9 -> handleDisburseLoan();
                    case 10 -> handleGenerateApplicationForm();
                    case 11 -> handleRunOverdueUtility();
                    case 12 -> handleRunCoreBankingPush();
                    case 13 -> handleViewSqlReports();
                    case 14 -> {
                        running = false;
                        overdueReviewService.stopScheduler();
                        System.out.println("\nExiting application. Goodbye!");
                    }
                    default -> System.out.println("Invalid option. Please choose between 1 and 14.");
                }
            } catch (IllegalArgumentException | IllegalStateException e) {
                System.out.println("\n[Validation Error] " + e.getMessage());
            } catch (SQLException e) {
                System.out.println("\n[Database Error] " + e.getMessage());
                System.out.println("Please verify MySQL is running and db.properties/db.local.properties credentials are correct.");
            } catch (IOException e) {
                System.out.println("\n[File Error] " + e.getMessage());
            }
        }
    }

    private void printMainMenu() {
        System.out.println("\n------------------------ MAIN MENU -------------------------");
        System.out.println("1.  Add Customer");
        System.out.println("2.  Search Customer");
        System.out.println("3.  Create Loan Application");
        System.out.println("4.  View Loan Applications");
        System.out.println("5.  Edit DRAFT Application");
        System.out.println("6.  Submit Loan Application");
        System.out.println("7.  View Application History");
        System.out.println("8.  Reviewer Approval/Rejection");
        System.out.println("9.  Disburse Approved Loan");
        System.out.println("10. Generate Application Form");
        System.out.println("11. Run Overdue Utility");
        System.out.println("12. Run Core Banking Data Push");
        System.out.println("13. View SQL Reports");
        System.out.println("14. Exit");
        System.out.println("------------------------------------------------------------");
    }

    private void handleAddCustomer() throws SQLException {
        System.out.println("\n--- Add New Customer ---");
        String name = input.readNonEmptyString("Customer Name: ");
        LocalDate dob = input.readDate("Date of Birth (YYYY-MM-DD): ");
        String mobile = input.readNonEmptyString("Mobile Number (10 digits): ");

        Customer created = customerService.addCustomer(name, dob, mobile);
        System.out.println("\nCustomer created successfully!");
        printCustomerDetails(created);
    }

    private void handleSearchCustomer() throws SQLException {
        System.out.println("\n--- Search Customer ---");
        System.out.println("1. Search by Customer ID");
        System.out.println("2. Search by Customer Name");
        System.out.println("3. Search by Mobile Number");
        System.out.println("4. View All Customers");

        int option = input.readInt("Choose search option (1-4): ");
        switch (option) {
            case 1 -> {
                long id = input.readLong("Enter Customer ID: ");
                Optional<Customer> customer = customerService.findById(id);
                if (customer.isPresent()) {
                    printCustomerDetails(customer.get());
                } else {
                    System.out.println("No customer found with ID: " + id);
                }
            }
            case 2 -> {
                String keyword = input.readNonEmptyString("Enter Customer Name (or partial name): ");
                List<Customer> customers = customerService.searchByName(keyword);
                printCustomerList(customers);
            }
            case 3 -> {
                String mobile = input.readNonEmptyString("Enter 10-digit Mobile Number: ");
                Optional<Customer> customer = customerService.findByMobileNumber(mobile);
                if (customer.isPresent()) {
                    printCustomerDetails(customer.get());
                } else {
                    System.out.println("No customer found with mobile number: " + mobile);
                }
            }
            case 4 -> printCustomerList(customerService.getAllCustomers());
            default -> System.out.println("Invalid search option.");
        }
    }

    private void handleCreateLoanApplication() throws SQLException {
        System.out.println("\n--- Create Loan Application (DRAFT) ---");
        long customerId = input.readLong("Enter Customer ID: ");
        Customer customer = customerService.findById(customerId)
                .orElseThrow(() -> new IllegalArgumentException("Customer not found with ID: " + customerId));
        System.out.println("Applicant: " + customer.getCustomerName()
                + " (DOB: " + customer.getDateOfBirth() + ", Mobile: " + customer.getMobileNumber() + ")");

        LoanProduct product = chooseProduct();
        if (loanApplicationService.hasActiveApplication(customerId, product)) {
            throw new IllegalStateException(
                    "Customer already has an active application (DRAFT, UNDER_REVIEW, or APPROVED) for "
                            + product + " loan.");
        }

        ProductRule rule = LoanProductConfig.getRule(product);
        System.out.printf("%n[%s Loan Rules] Amount: Rs. %s - Rs. %s | Tenure: %d - %d months | Min Income: Rs. %s | Rate: %s%%%n",
                product, rule.getMinAmount(), rule.getMaxAmount(),
                rule.getMinTenureMonths(), rule.getMaxTenureMonths(),
                rule.getMinMonthlyNetIncome(), rule.getAnnualInterestRate());

        String branchCode = input.readNonEmptyString("Branch Code (e.g., BR001): ");
        String branchName = input.readNonEmptyString("Branch Name: ");
        BigDecimal requestedAmount = input.readBigDecimal("Requested Loan Amount (Rs.): ");
        int tenureMonths = input.readInt("Tenure (in months): ");
        BigDecimal netIncome = input.readBigDecimal("Monthly Net Income (Rs.): ");
        BigDecimal existingObligations = input.readBigDecimal("Existing Monthly Obligations (Rs., enter 0 if none): ");

        LoanApplication created = loanApplicationService.createDraftApplication(
                customerId, product, branchCode, branchName,
                requestedAmount, tenureMonths, netIncome, existingObligations
        );

        System.out.println("\nDRAFT Loan Application created successfully!");
        printApplicationDetails(created);
    }

    private void handleViewLoanApplications() throws SQLException {
        System.out.println("\n--- View / Search Loan Applications ---");
        System.out.println("1. View All Applications");
        System.out.println("2. Search by Application ID");
        System.out.println("3. Search by Application Number");
        System.out.println("4. Search by Customer ID");
        System.out.println("5. Filter by Status");
        System.out.println("6. Filter by Product");

        int option = input.readInt("Choose option (1-6): ");
        switch (option) {
            case 1 -> printApplicationList(loanApplicationService.getAllApplications());
            case 2 -> {
                long appId = input.readLong("Enter Application ID: ");
                Optional<LoanApplication> app = loanApplicationService.findById(appId);
                if (app.isPresent()) {
                    printApplicationDetails(app.get());
                } else {
                    System.out.println("No loan application found with ID: " + appId);
                }
            }
            case 3 -> {
                String appNo = input.readNonEmptyString("Enter Application Number: ");
                Optional<LoanApplication> app = loanApplicationService.findByApplicationNumber(appNo);
                if (app.isPresent()) {
                    printApplicationDetails(app.get());
                } else {
                    System.out.println("No loan application found with number: " + appNo);
                }
            }
            case 4 -> {
                long customerId = input.readLong("Enter Customer ID: ");
                printApplicationList(loanApplicationService.findByCustomerId(customerId));
            }
            case 5 -> {
                ApplicationStatus status = chooseStatus();
                printApplicationList(loanApplicationService.findByStatus(status));
            }
            case 6 -> {
                LoanProduct product = chooseProduct();
                printApplicationList(loanApplicationService.findByProduct(product));
            }
            default -> System.out.println("Invalid option.");
        }
    }

    private void handleEditDraftApplication() throws SQLException {
        System.out.println("\n--- Edit DRAFT Loan Application ---");
        long appId = input.readLong("Enter Application ID: ");

        LoanApplication existing = loanApplicationService.findById(appId)
                .orElseThrow(() -> new IllegalArgumentException("Loan application not found with ID: " + appId));

        if (!existing.getApplicationStatus().isEditable()) {
            System.out.println("Cannot edit application " + existing.getApplicationNumber()
                    + ". Only DRAFT applications can be edited (Current status: "
                    + existing.getApplicationStatus() + ").");
            return;
        }

        System.out.println("Current Financial Details for " + existing.getApplicationNumber() + " (" + existing.getProduct() + "):");
        System.out.println("  Requested Amount            : Rs. " + existing.getRequestedAmount());
        System.out.println("  Tenure (Months)             : " + existing.getTenureMonths());
        System.out.println("  Monthly Net Income          : Rs. " + existing.getMonthlyNetIncome());
        System.out.println("  Existing Monthly Obligations: Rs. " + existing.getExistingMonthlyObligations());

        BigDecimal newAmount = input.readBigDecimal("New Requested Loan Amount (Rs.): ");
        int newTenure = input.readInt("New Tenure (in months): ");
        BigDecimal newIncome = input.readBigDecimal("New Monthly Net Income (Rs.): ");
        BigDecimal newObligations = input.readBigDecimal("New Existing Monthly Obligations (Rs.): ");

        LoanApplication updated = loanApplicationService.editDraftFinancialDetails(
                appId, newAmount, newTenure, newIncome, newObligations
        );

        System.out.println("\nDRAFT Application updated successfully!");
        printApplicationDetails(updated);
    }

    private void handleSubmitLoanApplication() throws SQLException {
        System.out.println("\n--- Submit Loan Application ---");
        long appId = input.readLong("Enter Application ID to submit: ");

        LoanApplication submitted = loanApplicationService.submitApplication(appId);

        System.out.println("\n================= SUBMISSION ASSESSMENT ====================");
        System.out.println("Application Number : " + submitted.getApplicationNumber());
        System.out.println("Product            : " + submitted.getProduct());
        System.out.println("Loan Amount        : Rs. " + submitted.getRequestedAmount());
        System.out.println("Interest Rate      : " + submitted.getAnnualInterestRate() + "% p.a.");
        System.out.println("Tenure             : " + submitted.getTenureMonths() + " months");
        System.out.println("Monthly EMI        : "
                + (submitted.getProposedEmi() != null ? "Rs. " + submitted.getProposedEmi() : "N/A"));
        System.out.println("FOIR Percentage    : "
                + (submitted.getFoirPercentage() != null ? submitted.getFoirPercentage() + "%" : "N/A"));
        System.out.println("Eligibility Result : " + submitted.getEligibilityResult());
        System.out.println("New Status         : " + submitted.getApplicationStatus());

        if ("INELIGIBLE".equalsIgnoreCase(submitted.getEligibilityResult())) {
            System.out.println("Failed Rules:");
            String[] reasons = submitted.getEligibilityReasons().split(";\\s*");
            for (int i = 0; i < reasons.length; i++) {
                System.out.println("  " + (i + 1) + ". " + reasons[i]);
            }
        } else {
            System.out.println("Remarks            : " + submitted.getEligibilityReasons());
        }
        System.out.println("============================================================");
    }

    private void handleViewApplicationHistory() throws SQLException {
        System.out.println("\n--- View Application History ---");
        long appId = input.readLong("Enter Application ID: ");

        LoanApplication app = loanApplicationService.findById(appId)
                .orElseThrow(() -> new IllegalArgumentException("Loan application not found with ID: " + appId));
        List<ApplicationHistory> historyList = loanApplicationService.getApplicationHistory(appId);

        System.out.println("\nHistory for " + app.getApplicationNumber()
                + " (Current Status: " + app.getApplicationStatus() + ")");
        if (historyList.isEmpty()) {
            System.out.println("No history records found.");
            return;
        }

        System.out.println("----------------------------------------------------------------------------------------------------");
        System.out.printf("%-5s | %-12s | %-12s | %-12s | %-19s | %-12s | %s%n",
                "ID", "Action", "Old Status", "New Status", "Action Date", "Action By", "Remarks");
        System.out.println("----------------------------------------------------------------------------------------------------");
        for (ApplicationHistory entry : historyList) {
            String dateStr = entry.getActionDate() != null ? entry.getActionDate().format(DATE_TIME_FMT) : "-";
            System.out.printf("%-5d | %-12s | %-12s | %-12s | %-19s | %-12s | %s%n",
                    entry.getHistoryId(),
                    entry.getAction(),
                    entry.getOldStatus() != null ? entry.getOldStatus() : "-",
                    entry.getNewStatus(),
                    dateStr,
                    entry.getActionBy(),
                    entry.getRemarks() != null ? entry.getRemarks() : "-");
        }
        System.out.println("----------------------------------------------------------------------------------------------------");
    }

    private void handleReviewerDecision() throws SQLException {
        System.out.println("\n--- Reviewer Approval / Rejection ---");
        List<PendingReviewDto> pendingList = reviewerService.getPendingReviews();
        if (pendingList.isEmpty()) {
            System.out.println("No applications are currently in UNDER_REVIEW status.");
            return;
        }

        System.out.println("----------------------------------------------------------------------------------------------------------------");
        System.out.printf("%-4s | %-20s | %-20s | %-10s | %-11s | %-9s | %-7s | %-5s | %-7s%n",
                "ID", "App Number", "Customer", "Product", "Amount(Rs.)", "EMI(Rs.)", "FOIR(%)", "Days", "Overdue");
        System.out.println("----------------------------------------------------------------------------------------------------------------");
        for (PendingReviewDto dto : pendingList) {
            LoanApplication app = dto.getApplication();
            System.out.printf("%-4d | %-20s | %-20s | %-10s | %-11s | %-9s | %-7s | %-5d | %-7s%n",
                    app.getApplicationId(),
                    app.getApplicationNumber(),
                    truncate(dto.getCustomer().getCustomerName(), 20),
                    app.getProduct(),
                    app.getRequestedAmount(),
                    app.getProposedEmi() != null ? app.getProposedEmi() : "-",
                    app.getFoirPercentage() != null ? app.getFoirPercentage() : "-",
                    dto.getDaysPending(),
                    dto.isOverdue() ? "YES" : "NO");
        }
        System.out.println("----------------------------------------------------------------------------------------------------------------");

        long appId = input.readLong("Enter Application ID to review (0 to cancel): ");
        if (appId == 0) {
            return;
        }

        LoanApplication app = loanApplicationService.findById(appId)
                .orElseThrow(() -> new IllegalArgumentException("Loan application not found with ID: " + appId));
        Customer customer = customerService.findById(app.getCustomerId())
                .orElseThrow(() -> new IllegalStateException("Customer not found with ID: " + app.getCustomerId()));

        System.out.println("\n--- Selected Application Details ---");
        printCustomerDetails(customer);
        printApplicationDetails(app);

        String reviewerCode = input.readNonEmptyString("Enter Reviewer Code (e.g., REV001): ");
        System.out.println("Decision Options:");
        System.out.println("1. Approve (UNDER_REVIEW -> APPROVED)");
        System.out.println("2. Reject  (UNDER_REVIEW -> REJECTED)");
        int decisionChoice = input.readInt("Choose decision (1-2): ");

        LoanApplication decided;
        if (decisionChoice == 1) {
            String remarks = input.readOptionalString("Approval Remarks (optional): ");
            decided = reviewerService.approveApplication(appId, reviewerCode, remarks);
        } else if (decisionChoice == 2) {
            String reason = input.readNonEmptyString("Rejection Reason (mandatory): ");
            decided = reviewerService.rejectApplication(appId, reviewerCode, reason);
        } else {
            System.out.println("Invalid decision choice.");
            return;
        }

        System.out.println("\nReviewer decision saved successfully!");
        System.out.println("Application Number : " + decided.getApplicationNumber());
        System.out.println("New Status         : " + decided.getApplicationStatus());
        System.out.println("Reviewer Code      : " + decided.getReviewerCode());
        System.out.println("Decision Date      : "
                + (decided.getReviewedDate() != null ? decided.getReviewedDate().format(DATE_TIME_FMT) : "-"));
        System.out.println("Decision Reason    : " + decided.getDecisionReason());
    }

    private void handleDisburseLoan() throws SQLException {
        System.out.println("\n--- Disburse Approved Loan ---");
        List<LoanApplication> approvedApps = disbursementService.getApprovedApplications();
        if (approvedApps.isEmpty()) {
            System.out.println("No applications are currently in APPROVED status.");
            return;
        }

        printApplicationList(approvedApps);
        long appId = input.readLong("Enter Application ID to disburse (0 to cancel): ");
        if (appId == 0) {
            return;
        }

        String accountNumber = input.readNonEmptyString("Beneficiary Account Number: ");
        String ifscCode = input.readNonEmptyString("Beneficiary IFSC Code: ");
        String operator = input.readOptionalString("Disbursed By (default CONSOLE_USER): ");
        String remarks = input.readOptionalString("Disbursement Remarks (optional): ");

        Disbursement saved = disbursementService.disburseLoan(appId, accountNumber, ifscCode, operator, remarks);

        System.out.println("\nLoan disbursed successfully!");
        System.out.println("============================================================");
        System.out.println("Disbursement ID       : " + saved.getDisbursementId());
        System.out.println("Disbursement Reference: " + saved.getDisbursementReference());
        System.out.println("Application ID        : " + saved.getApplicationId());
        System.out.println("Disbursed Amount      : Rs. " + saved.getDisbursedAmount());
        System.out.println("Beneficiary Account   : " + saved.getAccountNumber());
        System.out.println("IFSC Code             : " + saved.getIfscCode());
        System.out.println("Disbursed Date        : "
                + (saved.getDisbursedDate() != null ? saved.getDisbursedDate().format(DATE_TIME_FMT) : "-"));
        System.out.println("Application Status    : DISBURSED");
        System.out.println("============================================================");
    }

    private void handleGenerateApplicationForm() throws SQLException, IOException {
        System.out.println("\n--- Generate Application Form (TXT) ---");
        long appId = input.readLong("Enter Application ID: ");
        Path outputPath = applicationFormService.generateApplicationForm(appId);

        System.out.println("\nApplication form generated successfully!");
        System.out.println("Saved to: " + outputPath);
        System.out.println("\n--- Preview ---");
        System.out.println(Files.readString(outputPath, StandardCharsets.UTF_8));
    }

    private void handleRunOverdueUtility() throws SQLException, IOException {
        System.out.println("\n--- Run Overdue Review Utility ---");
        UtilityRun run = overdueReviewService.runOverdueCheckNow();

        System.out.println("============================================================");
        System.out.println("Utility Run ID    : " + run.getRunId());
        System.out.println("Utility Name      : " + run.getUtilityName());
        System.out.println("Run Status        : " + run.getRunStatus());
        System.out.println("Pending Reviewed  : " + run.getRecordsProcessed());
        System.out.println("New Alerts Created: " + run.getRecordsSucceeded());
        System.out.println("CSV Export Path   : " + run.getOutputFilePath());
        System.out.println("Summary           : " + run.getSummary());
        System.out.println("============================================================");
    }

    private void handleRunCoreBankingPush() throws SQLException {
        System.out.println("\n--- Run Core Banking Data Push ---");
        List<CoreBankingRecord> candidates = coreBankingService.getPendingOrFailedCandidates();
        System.out.println("Pending/Retry DISBURSED applications found: " + candidates.size());

        UtilityRun run = coreBankingService.pushDisbursedApplications();
        System.out.println("============================================================");
        System.out.println("Utility Run ID   : " + run.getRunId());
        System.out.println("Utility Name     : " + run.getUtilityName());
        System.out.println("Run Status       : " + run.getRunStatus());
        System.out.println("Processed        : " + run.getRecordsProcessed());
        System.out.println("Moved to EXIT    : " + run.getRecordsSucceeded());
        System.out.println("Failed (Retry)   : " + run.getRecordsFailed());
        System.out.println("Summary          : " + run.getSummary());
        System.out.println("============================================================");
    }

    private void handleViewSqlReports() throws SQLException {
        System.out.println("\n--- SQL Reports ---");
        System.out.println("1. Application Register");
        System.out.println("2. Product Pipeline");
        System.out.println("3. Disbursement Reports (Daily / Monthly / Quarterly)");
        System.out.println("4. Overdue Reviews (> 2 Calendar Days)");
        System.out.println("5. Customers Without Disbursement");
        System.out.println("6. Repeat Applicants");

        int choice = input.readInt("Choose report (1-6): ");
        switch (choice) {
            case 1 -> printReportTable(reportService.getApplicationRegister());
            case 2 -> printReportTable(reportService.getProductPipeline());
            case 3 -> {
                System.out.println("Select Disbursement Report Granularity:");
                System.out.println("1. Daily");
                System.out.println("2. Monthly");
                System.out.println("3. Quarterly");
                int sub = input.readInt("Enter choice (1-3): ");
                switch (sub) {
                    case 1 -> printReportTable(reportService.getDailyDisbursementReport());
                    case 2 -> printReportTable(reportService.getMonthlyDisbursementReport());
                    case 3 -> printReportTable(reportService.getQuarterlyDisbursementReport());
                    default -> System.out.println("Invalid disbursement report choice.");
                }
            }
            case 4 -> printReportTable(reportService.getOverdueReviewsReport());
            case 5 -> printReportTable(reportService.getCustomersWithoutDisbursement());
            case 6 -> printReportTable(reportService.getRepeatApplicants());
            default -> System.out.println("Invalid report choice.");
        }
    }

    private void printReportTable(ReportTable table) {
        System.out.println("\n=== " + table.getTitle() + " ===");
        List<String> headers = table.getHeaders();
        List<List<String>> rows = table.getRows();
        if (rows.isEmpty()) {
            System.out.println("No records found for this report.");
            return;
        }

        int colCount = headers.size();
        int[] widths = new int[colCount];
        for (int i = 0; i < colCount; i++) {
            widths[i] = headers.get(i).length();
        }
        for (List<String> row : rows) {
            for (int i = 0; i < colCount; i++) {
                widths[i] = Math.max(widths[i], row.get(i).length());
            }
        }

        StringBuilder separator = new StringBuilder();
        for (int w : widths) {
            separator.append("-".repeat(w + 3));
        }

        System.out.println(separator);
        for (int i = 0; i < colCount; i++) {
            System.out.printf("%-" + widths[i] + "s | ", headers.get(i));
        }
        System.out.println();
        System.out.println(separator);

        for (List<String> row : rows) {
            for (int i = 0; i < colCount; i++) {
                System.out.printf("%-" + widths[i] + "s | ", row.get(i));
            }
            System.out.println();
        }
        System.out.println(separator);
    }

    private LoanProduct chooseProduct() {
        while (true) {
            System.out.println("Select Loan Product:");
            System.out.println("1. PERSONAL");
            System.out.println("2. EDUCATION");
            int choice = input.readInt("Enter choice (1-2): ");
            if (choice == 1) {
                return LoanProduct.PERSONAL;
            }
            if (choice == 2) {
                return LoanProduct.EDUCATION;
            }
            System.out.println("Invalid product choice. Please enter 1 or 2.");
        }
    }

    private ApplicationStatus chooseStatus() {
        ApplicationStatus[] statuses = ApplicationStatus.values();
        while (true) {
            System.out.println("Select Application Status:");
            for (int i = 0; i < statuses.length; i++) {
                System.out.println((i + 1) + ". " + statuses[i]);
            }
            int choice = input.readInt("Enter choice (1-" + statuses.length + "): ");
            if (choice >= 1 && choice <= statuses.length) {
                return statuses[choice - 1];
            }
            System.out.println("Invalid status choice.");
        }
    }

    private void printCustomerDetails(Customer customer) {
        int age = InputValidator.calculateCompletedYears(customer.getDateOfBirth(), LocalDate.now());
        System.out.println("------------------------------------------------------------");
        System.out.println("Customer ID   : " + customer.getCustomerId());
        System.out.println("Name          : " + customer.getCustomerName());
        System.out.println("Date of Birth : " + customer.getDateOfBirth() + " (Age: " + age + " years)");
        System.out.println("Mobile Number : " + customer.getMobileNumber());
        System.out.println("Created At    : "
                + (customer.getCreatedAt() != null ? customer.getCreatedAt().format(DATE_TIME_FMT) : "-"));
        System.out.println("------------------------------------------------------------");
    }

    private void printCustomerList(List<Customer> customers) {
        if (customers.isEmpty()) {
            System.out.println("No matching customers found.");
            return;
        }
        System.out.println("--------------------------------------------------------------------------");
        System.out.printf("%-6s | %-25s | %-12s | %-5s | %-12s%n",
                "ID", "Customer Name", "DOB", "Age", "Mobile");
        System.out.println("--------------------------------------------------------------------------");
        for (Customer c : customers) {
            int age = InputValidator.calculateCompletedYears(c.getDateOfBirth(), LocalDate.now());
            System.out.printf("%-6d | %-25s | %-12s | %-5d | %-12s%n",
                    c.getCustomerId(),
                    truncate(c.getCustomerName(), 25),
                    c.getDateOfBirth(),
                    age,
                    c.getMobileNumber());
        }
        System.out.println("--------------------------------------------------------------------------");
    }

    private void printApplicationDetails(LoanApplication app) {
        System.out.println("============================================================");
        System.out.println("Application ID      : " + app.getApplicationId());
        System.out.println("Application Number  : " + app.getApplicationNumber());
        System.out.println("Customer ID         : " + app.getCustomerId());
        System.out.println("Product             : " + app.getProduct());
        System.out.println("Branch              : " + app.getBranchCode() + " - " + app.getBranchName());
        System.out.println("Status              : " + app.getApplicationStatus());
        System.out.println("Requested Amount    : Rs. " + app.getRequestedAmount());
        System.out.println("Tenure (Months)     : " + app.getTenureMonths());
        System.out.println("Annual Interest Rate: " + app.getAnnualInterestRate() + "%");
        System.out.println("Monthly Net Income  : Rs. " + app.getMonthlyNetIncome());
        System.out.println("Existing Obligations: Rs. " + app.getExistingMonthlyObligations());
        System.out.println("Proposed EMI        : "
                + (app.getProposedEmi() != null ? "Rs. " + app.getProposedEmi() : "Not calculated yet"));
        System.out.println("FOIR Percentage     : "
                + (app.getFoirPercentage() != null ? app.getFoirPercentage() + "%" : "Not calculated yet"));
        System.out.println("Eligibility Result  : "
                + (app.getEligibilityResult() != null ? app.getEligibilityResult() : "Pending submission"));
        System.out.println("Eligibility Reasons : "
                + (app.getEligibilityReasons() != null ? app.getEligibilityReasons() : "-"));
        System.out.println("Created Date        : "
                + (app.getCreatedDate() != null ? app.getCreatedDate().format(DATE_TIME_FMT) : "-"));
        System.out.println("Submission Date     : "
                + (app.getSubmissionDate() != null ? app.getSubmissionDate().format(DATE_TIME_FMT) : "-"));
        System.out.println("Reviewer Code       : "
                + (app.getReviewerCode() != null ? app.getReviewerCode() : (app.getReviewerName() != null ? app.getReviewerName() : "-")));
        System.out.println("Decision Date       : "
                + (app.getReviewedDate() != null ? app.getReviewedDate().format(DATE_TIME_FMT) : "-"));
        System.out.println("Decision Reason     : "
                + (app.getDecisionReason() != null ? app.getDecisionReason() : "-"));
        System.out.println("============================================================");
    }

    private void printApplicationList(List<LoanApplication> applications) {
        if (applications.isEmpty()) {
            System.out.println("No matching loan applications found.");
            return;
        }
        System.out.println("------------------------------------------------------------------------------------------------------------");
        System.out.printf("%-4s | %-20s | %-6s | %-10s | %-12s | %-6s | %-10s | %-7s | %-12s%n",
                "ID", "App Number", "CustID", "Product", "Amount(Rs.)", "Tenure", "EMI(Rs.)", "FOIR(%)", "Status");
        System.out.println("------------------------------------------------------------------------------------------------------------");
        for (LoanApplication app : applications) {
            System.out.printf("%-4d | %-20s | %-6d | %-10s | %-12s | %-6d | %-10s | %-7s | %-12s%n",
                    app.getApplicationId(),
                    app.getApplicationNumber(),
                    app.getCustomerId(),
                    app.getProduct(),
                    app.getRequestedAmount(),
                    app.getTenureMonths(),
                    app.getProposedEmi() != null ? app.getProposedEmi() : "-",
                    app.getFoirPercentage() != null ? app.getFoirPercentage() : "-",
                    app.getApplicationStatus());
        }
        System.out.println("------------------------------------------------------------------------------------------------------------");
    }

    private String truncate(String text, int maxLength) {
        if (text == null || text.length() <= maxLength) {
            return text;
        }
        return text.substring(0, maxLength - 3) + "...";
    }
}
