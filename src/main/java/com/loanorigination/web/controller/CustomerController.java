package com.loanorigination.web.controller;

import com.loanorigination.model.Customer;
import com.loanorigination.service.CustomerService;
import com.loanorigination.utility.InputValidator;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Handles customer registration and search using CustomerService.
 */
@Controller
@RequestMapping("/customers")
public class CustomerController {

    private final CustomerService customerService;

    public CustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    @GetMapping
    public String listAndSearchCustomers(@RequestParam(required = false) String searchType,
                                         @RequestParam(required = false) String query,
                                         Model model) {
        model.addAttribute("activePage", "customers");
        model.addAttribute("searchType", searchType != null ? searchType : "name");
        model.addAttribute("query", query != null ? query : "");

        List<Customer> customers = Collections.emptyList();
        try {
            if (InputValidator.isNotBlank(query)) {
                String trimmed = query.trim();
                switch (searchType != null ? searchType : "name") {
                    case "id" -> {
                        try {
                            long id = Long.parseLong(trimmed);
                            Optional<Customer> found = customerService.findById(id);
                            customers = found.map(List::of).orElse(Collections.emptyList());
                        } catch (NumberFormatException e) {
                            model.addAttribute("errorMessage", "Customer ID must be a valid number.");
                            customers = customerService.getAllCustomers();
                        }
                    }
                    case "mobile" -> {
                        Optional<Customer> found = customerService.findByMobileNumber(trimmed);
                        customers = found.map(List::of).orElse(Collections.emptyList());
                    }
                    default -> customers = customerService.searchByName(trimmed);
                }
            } else {
                customers = customerService.getAllCustomers();
            }
        } catch (IllegalArgumentException e) {
            model.addAttribute("errorMessage", e.getMessage());
        } catch (SQLException e) {
            model.addAttribute("errorMessage", "Database error: " + e.getMessage());
        }

        Map<Long, Integer> customerAges = new HashMap<>();
        LocalDate today = LocalDate.now();
        for (Customer c : customers) {
            if (c.getDateOfBirth() != null) {
                customerAges.put(c.getCustomerId(), InputValidator.calculateCompletedYears(c.getDateOfBirth(), today));
            }
        }

        model.addAttribute("customers", customers);
        model.addAttribute("customerAges", customerAges);
        return "customers";
    }

    @PostMapping
    public String registerCustomer(@RequestParam String customerName,
                                   @RequestParam String dateOfBirth,
                                   @RequestParam String mobileNumber,
                                   RedirectAttributes redirectAttributes) {
        try {
            LocalDate dob;
            try {
                dob = LocalDate.parse(dateOfBirth.trim());
            } catch (DateTimeParseException e) {
                throw new IllegalArgumentException("Date of birth must be a valid date (YYYY-MM-DD).");
            }

            Customer created = customerService.addCustomer(customerName, dob, mobileNumber);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Customer '" + created.getCustomerName() + "' registered with ID " + created.getCustomerId() + ".");
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
            redirectAttributes.addFlashAttribute("formCustomerName", customerName);
            redirectAttributes.addFlashAttribute("formDateOfBirth", dateOfBirth);
            redirectAttributes.addFlashAttribute("formMobileNumber", mobileNumber);
        } catch (SQLException e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Database error: " + e.getMessage());
        }
        return "redirect:/customers";
    }
}
