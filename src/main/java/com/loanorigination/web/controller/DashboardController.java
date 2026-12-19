package com.loanorigination.web.controller;

import com.loanorigination.dao.DisbursementDao;
import com.loanorigination.dao.SystemAlertDao;
import com.loanorigination.model.ApplicationStatus;
import com.loanorigination.model.Customer;
import com.loanorigination.model.Disbursement;
import com.loanorigination.model.LoanApplication;
import com.loanorigination.model.PendingReviewDto;
import com.loanorigination.model.SystemAlert;
import com.loanorigination.service.CustomerService;
import com.loanorigination.service.LoanApplicationService;
import com.loanorigination.service.ReviewerService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Displays the main banking dashboard with live statistics from MySQL.
 */
@Controller
public class DashboardController {

    private final CustomerService customerService;
    private final LoanApplicationService loanApplicationService;
    private final ReviewerService reviewerService;
    private final DisbursementDao disbursementDao;
    private final SystemAlertDao systemAlertDao;

    public DashboardController(CustomerService customerService,
                               LoanApplicationService loanApplicationService,
                               ReviewerService reviewerService,
                               DisbursementDao disbursementDao,
                               SystemAlertDao systemAlertDao) {
        this.customerService = customerService;
        this.loanApplicationService = loanApplicationService;
        this.reviewerService = reviewerService;
        this.disbursementDao = disbursementDao;
        this.systemAlertDao = systemAlertDao;
    }

    @GetMapping({"/", "/dashboard"})
    public String dashboard(Model model) {
        model.addAttribute("activePage", "dashboard");

        try {
            List<Customer> customers = customerService.getAllCustomers();
            List<LoanApplication> applications = loanApplicationService.getAllApplications();
            List<PendingReviewDto> pendingReviews = reviewerService.getPendingReviews();
            List<Disbursement> disbursements = disbursementDao.findAll();
            List<SystemAlert> alerts = systemAlertDao.findAll();

            Map<ApplicationStatus, Long> statusCounts = new EnumMap<>(ApplicationStatus.class);
            for (ApplicationStatus status : ApplicationStatus.values()) {
                statusCounts.put(status, 0L);
            }
            for (LoanApplication app : applications) {
                statusCounts.merge(app.getApplicationStatus(), 1L, Long::sum);
            }

            BigDecimal totalDisbursedAmount = disbursements.stream()
                    .map(Disbursement::getDisbursedAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            long overdueCount = pendingReviews.stream().filter(PendingReviewDto::isOverdue).count();

            Map<Long, String> customerNames = new HashMap<>();
            for (Customer c : customers) {
                customerNames.put(c.getCustomerId(), c.getCustomerName());
            }

            model.addAttribute("totalCustomers", customers.size());
            model.addAttribute("totalApplications", applications.size());
            model.addAttribute("statusCounts", statusCounts);
            model.addAttribute("totalDisbursements", disbursements.size());
            model.addAttribute("totalDisbursedAmount", totalDisbursedAmount);
            model.addAttribute("overdueCount", overdueCount);
            model.addAttribute("alertCount", alerts.size());
            model.addAttribute("recentApplications", applications.stream().limit(8).toList());
            model.addAttribute("customerNames", customerNames);
        } catch (SQLException e) {
            model.addAttribute("errorMessage", "Unable to load dashboard data: " + e.getMessage());
        }

        return "dashboard";
    }
}
