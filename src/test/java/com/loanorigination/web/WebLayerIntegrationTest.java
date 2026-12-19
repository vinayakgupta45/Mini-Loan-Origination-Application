package com.loanorigination.web;

import com.loanorigination.config.DatabaseConfig;
import com.loanorigination.dao.CoreBankingDao;
import com.loanorigination.dao.CustomerDao;
import com.loanorigination.dao.LoanApplicationDao;
import com.loanorigination.dao.UtilityRunDao;
import com.loanorigination.model.ApplicationStatus;
import com.loanorigination.model.Customer;
import com.loanorigination.model.LoanApplication;
import com.loanorigination.model.UtilityRun;
import com.loanorigination.service.OverdueReviewService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end MockMvc tests for all Spring Boot + Thymeleaf web pages and workflows.
 */
@SpringBootTest(classes = LoanWebApplication.class)
@AutoConfigureMockMvc
class WebLayerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UtilityRunDao utilityRunDao;

    @Autowired
    private CoreBankingDao coreBankingDao;

    private final CustomerDao customerDao = new CustomerDao();
    private final LoanApplicationDao loanApplicationDao = new LoanApplicationDao();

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
    void allWebPagesAndFullLoanLifecycleWorkEndToEnd() throws Exception {
        // 1. Dashboard loads
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Operations Dashboard")));

        // 2. Customer page + validation error + valid registration + search
        mockMvc.perform(get("/customers"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Register New Customer")));

        mockMvc.perform(post("/customers")
                        .param("customerName", "Bad Mobile User")
                        .param("dateOfBirth", "1995-01-15")
                        .param("mobileNumber", "12345"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/customers"))
                .andExpect(flash().attributeExists("errorMessage"));

        mockMvc.perform(post("/customers")
                        .param("customerName", "Web Flow Customer")
                        .param("dateOfBirth", "1994-03-20")
                        .param("mobileNumber", "9000020001"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/customers"))
                .andExpect(flash().attributeExists("successMessage"));

        Customer customer = customerDao.findByMobileNumber("9000020001").orElseThrow();
        createdCustomerIds.add(customer.getCustomerId());

        mockMvc.perform(get("/customers").param("searchType", "mobile").param("query", "9000020001"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Web Flow Customer")));

        // 3. New Loan Application page + create DRAFT
        mockMvc.perform(get("/applications/new"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Create Loan Application")));

        MvcResult createResult = mockMvc.perform(post("/applications")
                        .param("customerId", String.valueOf(customer.getCustomerId()))
                        .param("product", "PERSONAL")
                        .param("branchCode", "BR050")
                        .param("branchName", "Web Branch")
                        .param("requestedAmount", "150000")
                        .param("tenureMonths", "24")
                        .param("monthlyNetIncome", "50000")
                        .param("existingMonthlyObligations", "2000"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/applications/*"))
                .andReturn();

        String location = createResult.getResponse().getRedirectedUrl();
        assertNotNull(location);
        long appId = Long.parseLong(location.substring(location.lastIndexOf('/') + 1));
        createdAppIds.add(appId);

        // 4. Listing with status filter + details + edit DRAFT + submit
        mockMvc.perform(get("/applications").param("status", "DRAFT"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Web Flow Customer")));

        mockMvc.perform(get("/applications/" + appId))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Edit DRAFT Financial Details")));

        mockMvc.perform(post("/applications/" + appId + "/edit")
                        .param("requestedAmount", "200000")
                        .param("tenureMonths", "36")
                        .param("monthlyNetIncome", "60000")
                        .param("existingMonthlyObligations", "3000"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("successMessage"));

        mockMvc.perform(post("/applications/" + appId + "/submit"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("successMessage"));

        LoanApplication afterSubmit = loanApplicationDao.findById(appId).orElseThrow();
        assertEquals(ApplicationStatus.UNDER_REVIEW, afterSubmit.getApplicationStatus());

        // After submission, DRAFT edit form must no longer appear
        mockMvc.perform(get("/applications/" + appId))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("6642.86")))
                .andExpect(content().string(containsString("no longer in <strong>DRAFT</strong>")));

        // 5. Reviewer Queue: reject without reason fails; approve succeeds
        mockMvc.perform(get("/reviewer"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(afterSubmit.getApplicationNumber())));

        mockMvc.perform(post("/reviewer/" + appId + "/decision")
                        .param("reviewerCode", "REV900")
                        .param("decision", "REJECT")
                        .param("reason", ""))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("errorMessage"));

        mockMvc.perform(post("/reviewer/" + appId + "/decision")
                        .param("reviewerCode", "REV900")
                        .param("decision", "APPROVE")
                        .param("reason", "Approved in web test"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("successMessage"));

        assertEquals(ApplicationStatus.APPROVED,
                loanApplicationDao.findById(appId).orElseThrow().getApplicationStatus());

        // 6. Disbursement page + disburse + TXT form download
        mockMvc.perform(get("/disbursements"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(afterSubmit.getApplicationNumber())));

        mockMvc.perform(post("/disbursements/" + appId)
                        .param("accountNumber", "556677889900")
                        .param("ifscCode", "ICIC0000100")
                        .param("disbursedBy", "WEB_TEST")
                        .param("remarks", "Web disbursement"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("successMessage"));

        assertEquals(ApplicationStatus.DISBURSED,
                loanApplicationDao.findById(appId).orElseThrow().getApplicationStatus());

        mockMvc.perform(get("/applications/" + appId + "/form"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition",
                        containsString("ApplicationForm_" + afterSubmit.getApplicationNumber() + ".txt")))
                .andExpect(content().string(containsString("Web Flow Customer")));

        // 7. Utilities page + Overdue run + CSV export + Core Banking Push (moves DISBURSED -> EXIT)
        mockMvc.perform(get("/utilities"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Overdue Review Utility")));

        mockMvc.perform(post("/utilities/overdue/run"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("successMessage"));

        List<UtilityRun> overdueRuns = utilityRunDao.findRecentByUtilityName(OverdueReviewService.UTILITY_NAME, 1);
        assertTrue(!overdueRuns.isEmpty());
        UtilityRun latestOverdueRun = overdueRuns.get(0);
        createdUtilityRunIds.add(latestOverdueRun.getRunId());

        mockMvc.perform(get("/utilities/overdue/export/" + latestOverdueRun.getRunId()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("OverdueFlag")));

        mockMvc.perform(post("/utilities/core-banking/push"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("successMessage"));

        List<UtilityRun> coreRuns = utilityRunDao.findRecentByUtilityName("CORE_BANKING_PUSH", 1);
        if (!coreRuns.isEmpty()) {
            createdUtilityRunIds.add(coreRuns.get(0).getRunId());
        }

        assertEquals(ApplicationStatus.EXIT,
                loanApplicationDao.findById(appId).orElseThrow().getApplicationStatus());
        assertTrue(coreBankingDao.findByApplicationId(appId).isPresent());

        // 8. All 6 SQL Reports load cleanly
        String[] reportTypes = {
                "register", "pipeline",
                "disbursement-daily", "disbursement-monthly", "disbursement-quarterly",
                "overdue", "no-disbursement", "repeat"
        };
        for (String type : reportTypes) {
            mockMvc.perform(get("/reports").param("type", type))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("SQL Reports")));
        }
    }

    private void deleteById(Connection conn, String sql, long id) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.executeUpdate();
        }
    }
}
