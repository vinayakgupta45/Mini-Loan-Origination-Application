package com.loanorigination.web.controller;

import com.loanorigination.dao.DisbursementDao;
import com.loanorigination.model.Customer;
import com.loanorigination.model.Disbursement;
import com.loanorigination.model.LoanApplication;
import com.loanorigination.service.CustomerService;
import com.loanorigination.service.DisbursementService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.sql.SQLException;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Handles loan disbursement for APPROVED applications using DisbursementService.
 */
@Controller
@RequestMapping("/disbursements")
public class DisbursementController {

    private final DisbursementService disbursementService;
    private final DisbursementDao disbursementDao;
    private final CustomerService customerService;

    public DisbursementController(DisbursementService disbursementService,
                                  DisbursementDao disbursementDao,
                                  CustomerService customerService) {
        this.disbursementService = disbursementService;
        this.disbursementDao = disbursementDao;
        this.customerService = customerService;
    }

    @GetMapping
    public String showDisbursementPage(Model model) {
        model.addAttribute("activePage", "disbursements");
        try {
            List<LoanApplication> approvedApps = disbursementService.getApprovedApplications();
            List<Disbursement> disbursements = disbursementDao.findAll();
            Map<Long, String> customerNames = new HashMap<>();
            for (Customer c : customerService.getAllCustomers()) {
                customerNames.put(c.getCustomerId(), c.getCustomerName());
            }

            model.addAttribute("approvedApplications", approvedApps);
            model.addAttribute("disbursements", disbursements);
            model.addAttribute("customerNames", customerNames);
        } catch (SQLException e) {
            model.addAttribute("errorMessage", "Unable to load disbursement data: " + e.getMessage());
            model.addAttribute("approvedApplications", Collections.emptyList());
            model.addAttribute("disbursements", Collections.emptyList());
            model.addAttribute("customerNames", Collections.emptyMap());
        }
        return "disbursements";
    }

    @PostMapping("/{appId}")
    public String disburseLoan(@PathVariable long appId,
                               @RequestParam String accountNumber,
                               @RequestParam String ifscCode,
                               @RequestParam(required = false, defaultValue = "WEB_USER") String disbursedBy,
                               @RequestParam(required = false, defaultValue = "") String remarks,
                               RedirectAttributes redirectAttributes) {
        try {
            Disbursement saved = disbursementService.disburseLoan(
                    appId, accountNumber, ifscCode, disbursedBy, remarks);
            redirectAttributes.addFlashAttribute("successMessage",
                    String.format("Loan disbursed! Reference: %s | Amount: Rs. %s | Status moved to DISBURSED.",
                            saved.getDisbursementReference(), saved.getDisbursedAmount()));
        } catch (IllegalArgumentException | IllegalStateException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        } catch (SQLException e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Database error: " + e.getMessage());
        }
        return "redirect:/disbursements";
    }
}
