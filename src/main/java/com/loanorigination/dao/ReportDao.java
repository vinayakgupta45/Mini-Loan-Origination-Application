package com.loanorigination.dao;

import com.loanorigination.config.DatabaseConfig;
import com.loanorigination.model.ReportTable;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Executes the six Part 2 SQL reports using JDBC PreparedStatements.
 */
public class ReportDao {

    public ReportTable getApplicationRegister() throws SQLException {
        String sql = "SELECT la.application_id AS 'App ID', la.application_number AS 'App Number', "
                + "c.customer_name AS 'Customer Name', c.mobile_number AS 'Mobile', "
                + "la.product AS 'Product', la.requested_amount AS 'Amount(Rs.)', "
                + "la.tenure_months AS 'Tenure', COALESCE(CAST(la.proposed_emi AS CHAR), '-') AS 'EMI(Rs.)', "
                + "COALESCE(CAST(la.foir_percentage AS CHAR), '-') AS 'FOIR(%)', "
                + "la.application_status AS 'Status', "
                + "DATE_FORMAT(la.created_date, '%Y-%m-%d %H:%i') AS 'Created On' "
                + "FROM LOAN_APPLICATION la "
                + "JOIN CUSTOMER c ON la.customer_id = c.customer_id "
                + "ORDER BY la.application_id DESC";
        return runQuery("Report 1: Application Register", sql);
    }

    public ReportTable getProductPipeline() throws SQLException {
        String sql = "SELECT product AS 'Product', application_status AS 'Status', "
                + "COUNT(*) AS 'Application Count', "
                + "COALESCE(SUM(requested_amount), 0.00) AS 'Total Amount(Rs.)' "
                + "FROM LOAN_APPLICATION "
                + "GROUP BY product, application_status "
                + "ORDER BY product ASC, application_status ASC";
        return runQuery("Report 2: Product Pipeline", sql);
    }

    public ReportTable getDailyDisbursementReport() throws SQLException {
        String sql = "SELECT DATE(disbursed_date) AS 'Disbursement Date', "
                + "COUNT(*) AS 'Loans Disbursed', "
                + "COALESCE(SUM(disbursed_amount), 0.00) AS 'Total Disbursed(Rs.)' "
                + "FROM DISBURSEMENT "
                + "GROUP BY DATE(disbursed_date) "
                + "ORDER BY DATE(disbursed_date) DESC";
        return runQuery("Report 3A: Daily Disbursement Report", sql);
    }

    public ReportTable getMonthlyDisbursementReport() throws SQLException {
        String sql = "SELECT DATE_FORMAT(disbursed_date, '%Y-%m') AS 'Month (YYYY-MM)', "
                + "COUNT(*) AS 'Loans Disbursed', "
                + "COALESCE(SUM(disbursed_amount), 0.00) AS 'Total Disbursed(Rs.)' "
                + "FROM DISBURSEMENT "
                + "GROUP BY DATE_FORMAT(disbursed_date, '%Y-%m') "
                + "ORDER BY DATE_FORMAT(disbursed_date, '%Y-%m') DESC";
        return runQuery("Report 3B: Monthly Disbursement Report", sql);
    }

    public ReportTable getQuarterlyDisbursementReport() throws SQLException {
        String sql = "SELECT CONCAT(YEAR(disbursed_date), '-Q', QUARTER(disbursed_date)) AS 'Quarter', "
                + "COUNT(*) AS 'Loans Disbursed', "
                + "COALESCE(SUM(disbursed_amount), 0.00) AS 'Total Disbursed(Rs.)' "
                + "FROM DISBURSEMENT "
                + "GROUP BY CONCAT(YEAR(disbursed_date), '-Q', QUARTER(disbursed_date)) "
                + "ORDER BY CONCAT(YEAR(disbursed_date), '-Q', QUARTER(disbursed_date)) DESC";
        return runQuery("Report 3C: Quarterly Disbursement Report", sql);
    }

    public ReportTable getOverdueReviewsReport() throws SQLException {
        String sql = "SELECT la.application_id AS 'App ID', la.application_number AS 'App Number', "
                + "c.customer_name AS 'Customer Name', c.mobile_number AS 'Mobile', "
                + "la.product AS 'Product', la.requested_amount AS 'Amount(Rs.)', "
                + "DATE_FORMAT(COALESCE(la.submission_date, la.created_date), '%Y-%m-%d') AS 'Submitted Date', "
                + "DATEDIFF(CURDATE(), DATE(COALESCE(la.submission_date, la.created_date))) AS 'Days Pending', "
                + "CASE WHEN sa.alert_id IS NOT NULL THEN 'YES' ELSE 'NO' END AS 'Alert Raised' "
                + "FROM LOAN_APPLICATION la "
                + "JOIN CUSTOMER c ON la.customer_id = c.customer_id "
                + "LEFT JOIN SYSTEM_ALERTS sa ON la.application_id = sa.application_id AND sa.alert_type = 'REVIEW_OVERDUE' "
                + "WHERE la.application_status = 'UNDER_REVIEW' "
                + "  AND DATEDIFF(CURDATE(), DATE(COALESCE(la.submission_date, la.created_date))) > 2 "
                + "ORDER BY DATEDIFF(CURDATE(), DATE(COALESCE(la.submission_date, la.created_date))) DESC, la.application_id ASC";
        return runQuery("Report 4: Overdue Reviews (> 2 Calendar Days)", sql);
    }

    public ReportTable getCustomersWithoutDisbursement() throws SQLException {
        String sql = "SELECT c.customer_id AS 'Customer ID', c.customer_name AS 'Customer Name', "
                + "c.mobile_number AS 'Mobile', "
                + "COUNT(la.application_id) AS 'Total Applications' "
                + "FROM CUSTOMER c "
                + "LEFT JOIN LOAN_APPLICATION la ON c.customer_id = la.customer_id "
                + "LEFT JOIN DISBURSEMENT d ON la.application_id = d.application_id "
                + "GROUP BY c.customer_id, c.customer_name, c.mobile_number "
                + "HAVING COUNT(d.disbursement_id) = 0 "
                + "ORDER BY c.customer_id ASC";
        return runQuery("Report 5: Customers Without Disbursement", sql);
    }

    public ReportTable getRepeatApplicants() throws SQLException {
        String sql = "SELECT c.customer_id AS 'Customer ID', c.customer_name AS 'Customer Name', "
                + "c.mobile_number AS 'Mobile', "
                + "COUNT(la.application_id) AS 'Total Apps', "
                + "SUM(CASE WHEN la.application_status IN ('DRAFT', 'UNDER_REVIEW', 'APPROVED') THEN 1 ELSE 0 END) AS 'Active', "
                + "SUM(CASE WHEN la.application_status IN ('DISBURSED', 'EXIT') THEN 1 ELSE 0 END) AS 'Disbursed/Exit', "
                + "SUM(CASE WHEN la.application_status = 'REJECTED' THEN 1 ELSE 0 END) AS 'Rejected' "
                + "FROM CUSTOMER c "
                + "JOIN LOAN_APPLICATION la ON c.customer_id = la.customer_id "
                + "GROUP BY c.customer_id, c.customer_name, c.mobile_number "
                + "HAVING COUNT(la.application_id) > 1 "
                + "ORDER BY COUNT(la.application_id) DESC, c.customer_id ASC";
        return runQuery("Report 6: Repeat Applicants", sql);
    }

    private ReportTable runQuery(String title, String sql) throws SQLException {
        List<String> headers = new ArrayList<>();
        List<List<String>> rows = new ArrayList<>();

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            ResultSetMetaData meta = rs.getMetaData();
            int colCount = meta.getColumnCount();
            for (int i = 1; i <= colCount; i++) {
                headers.add(meta.getColumnLabel(i));
            }

            while (rs.next()) {
                List<String> row = new ArrayList<>(colCount);
                for (int i = 1; i <= colCount; i++) {
                    String val = rs.getString(i);
                    row.add(val != null ? val : "-");
                }
                rows.add(row);
            }
        }
        return new ReportTable(title, headers, rows);
    }
}
