package com.loanorigination.web.config;

import com.loanorigination.dao.CoreBankingDao;
import com.loanorigination.dao.DisbursementDao;
import com.loanorigination.dao.SystemAlertDao;
import com.loanorigination.dao.UtilityRunDao;
import com.loanorigination.service.ApplicationFormService;
import com.loanorigination.service.CoreBankingService;
import com.loanorigination.service.CustomerService;
import com.loanorigination.service.DisbursementService;
import com.loanorigination.service.EligibilityService;
import com.loanorigination.service.LoanApplicationService;
import com.loanorigination.service.OverdueReviewService;
import com.loanorigination.service.ReportService;
import com.loanorigination.service.ReviewerService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Exposes the existing pure-Java Part 1 & Part 2 services and DAOs as Spring beans
 * without adding Spring dependencies to the console application layer.
 */
@Configuration
public class WebBackendConfig {

    @Bean
    public CustomerService customerService() {
        return new CustomerService();
    }

    @Bean
    public EligibilityService eligibilityService() {
        return new EligibilityService();
    }

    @Bean
    public LoanApplicationService loanApplicationService() {
        return new LoanApplicationService();
    }

    @Bean
    public ReviewerService reviewerService() {
        return new ReviewerService();
    }

    @Bean
    public DisbursementService disbursementService() {
        return new DisbursementService();
    }

    @Bean
    public ApplicationFormService applicationFormService() {
        return new ApplicationFormService();
    }

    @Bean(destroyMethod = "stopScheduler")
    public OverdueReviewService overdueReviewService() {
        return new OverdueReviewService();
    }

    @Bean
    public CoreBankingService coreBankingService() {
        return new CoreBankingService();
    }

    @Bean
    public ReportService reportService() {
        return new ReportService();
    }

    @Bean
    public DisbursementDao disbursementDao() {
        return new DisbursementDao();
    }

    @Bean
    public SystemAlertDao systemAlertDao() {
        return new SystemAlertDao();
    }

    @Bean
    public UtilityRunDao utilityRunDao() {
        return new UtilityRunDao();
    }

    @Bean
    public CoreBankingDao coreBankingDao() {
        return new CoreBankingDao();
    }
}
