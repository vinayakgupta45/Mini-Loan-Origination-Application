package com.loanorigination.service;

import com.loanorigination.dao.ReportDao;
import com.loanorigination.model.ReportTable;

import java.sql.SQLException;

/**
 * Service layer providing the six SQL reports for the Mini Loan Origination Application.
 */
public class ReportService {

    private final ReportDao reportDao;

    public ReportService() {
        this(new ReportDao());
    }

    public ReportService(ReportDao reportDao) {
        this.reportDao = reportDao;
    }

    public ReportTable getApplicationRegister() throws SQLException {
        return reportDao.getApplicationRegister();
    }

    public ReportTable getProductPipeline() throws SQLException {
        return reportDao.getProductPipeline();
    }

    public ReportTable getDailyDisbursementReport() throws SQLException {
        return reportDao.getDailyDisbursementReport();
    }

    public ReportTable getMonthlyDisbursementReport() throws SQLException {
        return reportDao.getMonthlyDisbursementReport();
    }

    public ReportTable getQuarterlyDisbursementReport() throws SQLException {
        return reportDao.getQuarterlyDisbursementReport();
    }

    public ReportTable getOverdueReviewsReport() throws SQLException {
        return reportDao.getOverdueReviewsReport();
    }

    public ReportTable getCustomersWithoutDisbursement() throws SQLException {
        return reportDao.getCustomersWithoutDisbursement();
    }

    public ReportTable getRepeatApplicants() throws SQLException {
        return reportDao.getRepeatApplicants();
    }
}
