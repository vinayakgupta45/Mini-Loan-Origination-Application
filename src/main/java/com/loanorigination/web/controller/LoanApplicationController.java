package com.loanorigination.web.controller;

import com.loanorigination.config.LoanProductConfig;
import com.loanorigination.dao.CoreBankingDao;
import com.loanorigination.dao.DisbursementDao;
import com.loanorigination.model.ApplicationHistory;
import com.loanorigination.model.ApplicationStatus;
import com.loanorigination.model.CoreBankingRecord;
import com.loanorigination.model.Customer;
import com.loanorigination.model.Disbursement;
import com.loanorigination.model.LoanApplication;
import com.loanorigination.model.LoanProduct;
import com.loanorigination.service.ApplicationFormService;
import com.loanorigination.service.CustomerService;
import com.loanorigination.service.LoanApplicationService;
import com.loanorigination.utility.InputValidator;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Handles loan application listing, creation, details, DRAFT editing, submission, and TXT form export.
 */
@Controller
@RequestMapping("/applications")
public class LoanApplicationController {

    private final LoanApplicationService loanApplicationService;
    private final CustomerService customerService;
    private final ApplicationFormService applicationFormService;
    private final DisbursementDao disbursementDao;
    private final CoreBankingDao coreBankingDao;

    public LoanApplicationController(LoanApplicationService loanApplicationService,
                                     CustomerService customerService,
                                     ApplicationFormService applicationFormService,
                                     DisbursementDao disbursementDao,
                                     CoreBankingDao coreBankingDao) {
        this.loanApplicationService = loanApplicationService;
        this.customerService = customerService;
        this.applicationFormService = applicationFormService;
        this.disbursementDao = disbursementDao;
        this.coreBankingDao = coreBankingDao;
    }

    @GetMapping
    public String listApplications(@RequestParam(required = false) String status,
                                   @RequestParam(required = false) String product,
                                   @RequestParam(required = false) String appNumber,
                                   Model model) {
        model.addAttribute("activePage", "applications");
        model.addAttribute("selectedStatus", status != null ? status : "ALL");
        model.addAttribute("selectedProduct", product != null ? product : "ALL");
        model.addAttribute("appNumber", appNumber != null ? appNumber : "");
        model.addAttribute("statuses", ApplicationStatus.values());
        model.addAttribute("products", LoanProduct.values());

        List<LoanApplication> applications = Collections.emptyList();
        try {
            if (InputValidator.isNotBlank(appNumber)) {
                Optional<LoanApplication> exact = loanApplicationService.findByApplicationNumber(appNumber.trim());
                applications = exact.map(List::of).orElse(Collections.emptyList());
            } else if (InputValidator.isNotBlank(status) && !"ALL".equalsIgnoreCase(status)) {
                applications = loanApplicationService.findByStatus(ApplicationStatus.valueOf(status.trim().toUpperCase()));
                if (InputValidator.isNotBlank(product) && !"ALL".equalsIgnoreCase(product)) {
                    LoanProduct filterProduct = LoanProduct.valueOf(product.trim().toUpperCase());
                    applications = applications.stream()
                            .filter(a -> a.getProduct() == filterProduct)
                            .toList();
                }
            } else if (InputValidator.isNotBlank(product) && !"ALL".equalsIgnoreCase(product)) {
                applications = loanApplicationService.findByProduct(LoanProduct.valueOf(product.trim().toUpperCase()));
            } else {
                applications = loanApplicationService.getAllApplications();
            }

            Map<Long, String> customerNames = new HashMap<>();
            for (Customer c : customerService.getAllCustomers()) {
                customerNames.put(c.getCustomerId(), c.getCustomerName());
            }
            model.addAttribute("customerNames", customerNames);
        } catch (IllegalArgumentException e) {
            model.addAttribute("errorMessage", "Invalid filter value: " + e.getMessage());
        } catch (SQLException e) {
            model.addAttribute("errorMessage", "Database error: " + e.getMessage());
        }

        model.addAttribute("applications", applications);
        return "applications";
    }

    @GetMapping("/new")
    public String showNewApplicationForm(@RequestParam(required = false) Long customerId, Model model) {
        model.addAttribute("activePage", "new-application");
        model.addAttribute("selectedCustomerId", customerId);
        model.addAttribute("products", LoanProduct.values());
        model.addAttribute("personalRule", LoanProductConfig.getRule(LoanProduct.PERSONAL));
        model.addAttribute("educationRule", LoanProductConfig.getRule(LoanProduct.EDUCATION));

        try {
            model.addAttribute("customers", customerService.getAllCustomers());
        } catch (SQLException e) {
            model.addAttribute("errorMessage", "Unable to load customers: " + e.getMessage());
            model.addAttribute("customers", Collections.emptyList());
        }
        return "application-new";
    }

    @PostMapping
    public String createDraftApplication(@RequestParam String customerId,
                                         @RequestParam String product,
                                         @RequestParam String branchCode,
                                         @RequestParam String branchName,
                                         @RequestParam String requestedAmount,
                                         @RequestParam String tenureMonths,
                                         @RequestParam String monthlyNetIncome,
                                         @RequestParam(defaultValue = "0") String existingMonthlyObligations,
                                         RedirectAttributes redirectAttributes) {
        try {
            long parsedCustomerId = parsePositiveLong(customerId, "Customer");
            LoanProduct parsedProduct = LoanProduct.valueOf(product.trim().toUpperCase());
            BigDecimal amount = parseDecimal(requestedAmount, "Requested loan amount");
            int tenure = parseInteger(tenureMonths, "Tenure (months)");
            BigDecimal income = parseDecimal(monthlyNetIncome, "Monthly net income");
            BigDecimal obligations = parseDecimal(existingMonthlyObligations, "Existing monthly obligations");

            LoanApplication created = loanApplicationService.createDraftApplication(
                    parsedCustomerId, parsedProduct, branchCode, branchName,
                    amount, tenure, income, obligations);

            redirectAttributes.addFlashAttribute("successMessage",
                    "DRAFT application " + created.getApplicationNumber() + " created successfully.");
            return "redirect:/applications/" + created.getApplicationId();
        } catch (IllegalArgumentException | IllegalStateException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
            redirectAttributes.addFlashAttribute("formCustomerId", customerId);
            redirectAttributes.addFlashAttribute("formProduct", product);
            redirectAttributes.addFlashAttribute("formBranchCode", branchCode);
            redirectAttributes.addFlashAttribute("formBranchName", branchName);
            redirectAttributes.addFlashAttribute("formRequestedAmount", requestedAmount);
            redirectAttributes.addFlashAttribute("formTenureMonths", tenureMonths);
            redirectAttributes.addFlashAttribute("formMonthlyNetIncome", monthlyNetIncome);
            redirectAttributes.addFlashAttribute("formExistingObligations", existingMonthlyObligations);
            return "redirect:/applications/new";
        } catch (SQLException e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Database error: " + e.getMessage());
            return "redirect:/applications/new";
        }
    }

    @GetMapping("/{id}")
    public String viewApplicationDetails(@PathVariable long id, Model model, RedirectAttributes redirectAttributes) {
        model.addAttribute("activePage", "applications");
        try {
            LoanApplication app = loanApplicationService.findById(id)
                    .orElseThrow(() -> new IllegalArgumentException("Loan application not found with ID: " + id));
            Customer customer = customerService.findById(app.getCustomerId())
                    .orElseThrow(() -> new IllegalStateException("Customer not found with ID: " + app.getCustomerId()));
            List<ApplicationHistory> history = loanApplicationService.getApplicationHistory(id);
            Optional<Disbursement> disbursement = disbursementDao.findByApplicationId(id);
            Optional<CoreBankingRecord> coreRecord = coreBankingDao.findByApplicationId(id);

            int customerAge = InputValidator.calculateCompletedYears(customer.getDateOfBirth(), LocalDate.now());
            List<String> failedRules = ("INELIGIBLE".equalsIgnoreCase(app.getEligibilityResult())
                    && InputValidator.isNotBlank(app.getEligibilityReasons()))
                    ? Arrays.stream(app.getEligibilityReasons().split(";\\s*")).toList()
                    : Collections.emptyList();

            model.addAttribute("app", app);
            model.addAttribute("customer", customer);
            model.addAttribute("customerAge", customerAge);
            model.addAttribute("productRule", LoanProductConfig.getRule(app.getProduct()));
            model.addAttribute("failedRules", failedRules);
            model.addAttribute("historyList", history);
            model.addAttribute("disbursement", disbursement.orElse(null));
            model.addAttribute("coreRecord", coreRecord.orElse(null));
            return "application-details";
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/applications";
        } catch (SQLException e) {
            model.addAttribute("errorMessage", "Database error: " + e.getMessage());
            return "redirect:/applications";
        }
    }

    @PostMapping("/{id}/edit")
    public String editDraftFinancialDetails(@PathVariable long id,
                                            @RequestParam String requestedAmount,
                                            @RequestParam String tenureMonths,
                                            @RequestParam String monthlyNetIncome,
                                            @RequestParam(defaultValue = "0") String existingMonthlyObligations,
                                            RedirectAttributes redirectAttributes) {
        try {
            BigDecimal amount = parseDecimal(requestedAmount, "Requested loan amount");
            int tenure = parseInteger(tenureMonths, "Tenure (months)");
            BigDecimal income = parseDecimal(monthlyNetIncome, "Monthly net income");
            BigDecimal obligations = parseDecimal(existingMonthlyObligations, "Existing monthly obligations");

            loanApplicationService.editDraftFinancialDetails(id, amount, tenure, income, obligations);
            redirectAttributes.addFlashAttribute("successMessage",
                    "DRAFT financial details updated successfully.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        } catch (SQLException e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Database error: " + e.getMessage());
        }
        return "redirect:/applications/" + id;
    }

    @PostMapping("/{id}/submit")
    public String submitApplication(@PathVariable long id, RedirectAttributes redirectAttributes) {
        try {
            LoanApplication submitted = loanApplicationService.submitApplication(id);
            if (submitted.getApplicationStatus() == ApplicationStatus.UNDER_REVIEW) {
                redirectAttributes.addFlashAttribute("successMessage",
                        String.format("Application %s submitted! Eligible (EMI: Rs. %s, FOIR: %s%%) — moved to UNDER_REVIEW.",
                                submitted.getApplicationNumber(), submitted.getProposedEmi(), submitted.getFoirPercentage()));
            } else {
                redirectAttributes.addFlashAttribute("errorMessage",
                        String.format("Application %s evaluated as INELIGIBLE and moved to REJECTED. See failed rules below.",
                                submitted.getApplicationNumber()));
            }
        } catch (IllegalArgumentException | IllegalStateException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        } catch (SQLException e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Database error: " + e.getMessage());
        }
        return "redirect:/applications/" + id;
    }

    @GetMapping("/{id}/form")
    public ResponseEntity<Resource> downloadApplicationForm(@PathVariable long id) throws SQLException, IOException {
        Path filePath = applicationFormService.generateApplicationForm(id);
        Resource resource = new FileSystemResource(filePath);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filePath.getFileName() + "\"")
                .contentType(MediaType.TEXT_PLAIN)
                .body(resource);
    }

    private long parsePositiveLong(String raw, String fieldName) {
        try {
            long val = Long.parseLong(raw.trim());
            if (val <= 0) {
                throw new IllegalArgumentException(fieldName + " must be selected.");
            }
            return val;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(fieldName + " must be a valid numeric ID.");
        }
    }

    private int parseInteger(String raw, String fieldName) {
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(fieldName + " must be a valid whole number.");
        }
    }

    private BigDecimal parseDecimal(String raw, String fieldName) {
        try {
            return new BigDecimal(raw.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(fieldName + " must be a valid decimal number.");
        }
    }
}
