package com.loanorigination.web.controller;

import com.loanorigination.dao.SystemAlertDao;
import com.loanorigination.dao.UtilityRunDao;
import com.loanorigination.model.CoreBankingRecord;
import com.loanorigination.model.PendingReviewDto;
import com.loanorigination.model.SystemAlert;
import com.loanorigination.model.UtilityRun;
import com.loanorigination.service.CoreBankingService;
import com.loanorigination.service.OverdueReviewService;
import com.loanorigination.service.ReviewerService;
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
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Collections;
import java.util.List;

/**
 * Exposes Overdue Review Utility and Core Banking Data Push operations in the web UI.
 */
@Controller
@RequestMapping("/utilities")
public class UtilityController {

    private final OverdueReviewService overdueReviewService;
    private final CoreBankingService coreBankingService;
    private final ReviewerService reviewerService;
    private final SystemAlertDao systemAlertDao;
    private final UtilityRunDao utilityRunDao;

    public UtilityController(OverdueReviewService overdueReviewService,
                             CoreBankingService coreBankingService,
                             ReviewerService reviewerService,
                             SystemAlertDao systemAlertDao,
                             UtilityRunDao utilityRunDao) {
        this.overdueReviewService = overdueReviewService;
        this.coreBankingService = coreBankingService;
        this.reviewerService = reviewerService;
        this.systemAlertDao = systemAlertDao;
        this.utilityRunDao = utilityRunDao;
    }

    @GetMapping
    public String showUtilitiesPage(Model model) {
        model.addAttribute("activePage", "utilities");
        try {
            List<PendingReviewDto> pendingReviews = reviewerService.getPendingReviews();
            long overdueCount = pendingReviews.stream().filter(PendingReviewDto::isOverdue).count();
            List<SystemAlert> alerts = systemAlertDao.findAll();
            List<UtilityRun> overdueRuns = utilityRunDao.findRecentByUtilityName(OverdueReviewService.UTILITY_NAME, 10);
            List<UtilityRun> coreRuns = utilityRunDao.findRecentByUtilityName(CoreBankingService.UTILITY_NAME, 10);
            List<CoreBankingRecord> coreCandidates = coreBankingService.getPendingOrFailedCandidates();
            List<CoreBankingRecord> coreRecords = coreBankingService.getAllCoreBankingRecords();

            model.addAttribute("pendingCount", pendingReviews.size());
            model.addAttribute("overdueCount", overdueCount);
            model.addAttribute("alerts", alerts);
            model.addAttribute("overdueRuns", overdueRuns);
            model.addAttribute("coreRuns", coreRuns);
            model.addAttribute("coreCandidates", coreCandidates);
            model.addAttribute("coreRecords", coreRecords);
        } catch (SQLException e) {
            model.addAttribute("errorMessage", "Unable to load utility status: " + e.getMessage());
            model.addAttribute("alerts", Collections.emptyList());
            model.addAttribute("overdueRuns", Collections.emptyList());
            model.addAttribute("coreRuns", Collections.emptyList());
            model.addAttribute("coreCandidates", Collections.emptyList());
            model.addAttribute("coreRecords", Collections.emptyList());
        }
        return "utilities";
    }

    @PostMapping("/overdue/run")
    public String runOverdueUtility(RedirectAttributes redirectAttributes) {
        try {
            UtilityRun run = overdueReviewService.runOverdueCheckNow();
            redirectAttributes.addFlashAttribute("successMessage",
                    "Overdue utility completed (Run #" + run.getRunId() + "): " + run.getSummary());
        } catch (SQLException | IOException e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Overdue utility failed: " + e.getMessage());
        }
        return "redirect:/utilities";
    }

    @GetMapping("/overdue/export/{runId}")
    public ResponseEntity<Resource> downloadOverdueCsv(@PathVariable long runId) throws SQLException {
        List<UtilityRun> runs = utilityRunDao.findRecentByUtilityName(OverdueReviewService.UTILITY_NAME, 50);
        UtilityRun match = runs.stream()
                .filter(r -> r.getRunId() != null && r.getRunId() == runId)
                .findFirst()
                .orElse(null);

        if (match == null || match.getOutputFilePath() == null) {
            return ResponseEntity.notFound().build();
        }

        Path exportsDir = Path.of("exports").toAbsolutePath().normalize();
        Path targetFile = Path.of(match.getOutputFilePath()).toAbsolutePath().normalize();
        if (!targetFile.startsWith(exportsDir) || !Files.exists(targetFile)) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + targetFile.getFileName() + "\"")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(new FileSystemResource(targetFile));
    }

    @PostMapping("/core-banking/push")
    public String runCoreBankingPush(RedirectAttributes redirectAttributes) {
        try {
            UtilityRun run = coreBankingService.pushDisbursedApplications();
            redirectAttributes.addFlashAttribute("successMessage",
                    "Core Banking Push completed (Run #" + run.getRunId() + "): " + run.getSummary());
        } catch (SQLException e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Core Banking Push failed: " + e.getMessage());
        }
        return "redirect:/utilities";
    }
}
