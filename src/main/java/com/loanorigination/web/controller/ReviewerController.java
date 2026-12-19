package com.loanorigination.web.controller;

import com.loanorigination.model.LoanApplication;
import com.loanorigination.model.PendingReviewDto;
import com.loanorigination.service.ReviewerService;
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
import java.util.List;

/**
 * Handles credit reviewer approval and rejection queue using ReviewerService.
 */
@Controller
@RequestMapping("/reviewer")
public class ReviewerController {

    private final ReviewerService reviewerService;

    public ReviewerController(ReviewerService reviewerService) {
        this.reviewerService = reviewerService;
    }

    @GetMapping
    public String showPendingReviews(Model model) {
        model.addAttribute("activePage", "reviewer");
        try {
            List<PendingReviewDto> pendingReviews = reviewerService.getPendingReviews();
            model.addAttribute("pendingReviews", pendingReviews);
        } catch (SQLException e) {
            model.addAttribute("errorMessage", "Unable to load pending reviews: " + e.getMessage());
            model.addAttribute("pendingReviews", Collections.emptyList());
        }
        return "reviewer";
    }

    @PostMapping("/{id}/decision")
    public String processDecision(@PathVariable long id,
                                  @RequestParam String reviewerCode,
                                  @RequestParam String decision,
                                  @RequestParam(required = false, defaultValue = "") String reason,
                                  RedirectAttributes redirectAttributes) {
        try {
            LoanApplication updated;
            if ("APPROVE".equalsIgnoreCase(decision)) {
                updated = reviewerService.approveApplication(id, reviewerCode, reason);
                redirectAttributes.addFlashAttribute("successMessage",
                        "Application " + updated.getApplicationNumber() + " approved (Status: APPROVED).");
            } else if ("REJECT".equalsIgnoreCase(decision)) {
                updated = reviewerService.rejectApplication(id, reviewerCode, reason);
                redirectAttributes.addFlashAttribute("successMessage",
                        "Application " + updated.getApplicationNumber() + " rejected (Status: REJECTED).");
            } else {
                throw new IllegalArgumentException("Invalid decision type: " + decision);
            }
        } catch (IllegalArgumentException | IllegalStateException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        } catch (SQLException e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Database error: " + e.getMessage());
        }
        return "redirect:/reviewer";
    }
}
