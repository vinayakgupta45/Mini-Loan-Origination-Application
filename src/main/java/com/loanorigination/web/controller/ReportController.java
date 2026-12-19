package com.loanorigination.web.controller;

import com.loanorigination.model.ReportTable;
import com.loanorigination.service.ReportService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.sql.SQLException;
import java.util.Collections;

/**
 * Displays the six Part 2 SQL reports using ReportService.
 */
@Controller
@RequestMapping("/reports")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping
    public String viewReport(@RequestParam(defaultValue = "register") String type, Model model) {
        model.addAttribute("activePage", "reports");
        model.addAttribute("reportType", type);

        try {
            ReportTable table = switch (type) {
                case "pipeline" -> reportService.getProductPipeline();
                case "disbursement-daily" -> reportService.getDailyDisbursementReport();
                case "disbursement-monthly" -> reportService.getMonthlyDisbursementReport();
                case "disbursement-quarterly" -> reportService.getQuarterlyDisbursementReport();
                case "overdue" -> reportService.getOverdueReviewsReport();
                case "no-disbursement" -> reportService.getCustomersWithoutDisbursement();
                case "repeat" -> reportService.getRepeatApplicants();
                default -> {
                    model.addAttribute("reportType", "register");
                    yield reportService.getApplicationRegister();
                }
            };
            model.addAttribute("reportTable", table);
        } catch (SQLException e) {
            model.addAttribute("errorMessage", "Unable to load SQL report: " + e.getMessage());
            model.addAttribute("reportTable",
                    new ReportTable("Report Error", Collections.emptyList(), Collections.emptyList()));
        }

        return "reports";
    }
}
