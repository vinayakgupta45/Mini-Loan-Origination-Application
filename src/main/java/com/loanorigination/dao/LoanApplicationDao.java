package com.loanorigination.dao;

import com.loanorigination.config.DatabaseConfig;
import com.loanorigination.model.ApplicationStatus;
import com.loanorigination.model.LoanApplication;
import com.loanorigination.model.LoanProduct;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Data Access Object for the LOAN_APPLICATION table using JDBC PreparedStatements.
 */
public class LoanApplicationDao {

    private static final String BASE_SELECT =
            "SELECT application_id, application_number, customer_id, product, branch_code, branch_name, "
            + "requested_amount, tenure_months, monthly_net_income, existing_monthly_obligations, "
            + "annual_interest_rate, proposed_emi, foir_percentage, eligibility_result, eligibility_reasons, "
            + "application_status, created_date, submission_date, reviewer_name, reviewed_date, decision_reason "
            + "FROM LOAN_APPLICATION ";

    public LoanApplication insert(Connection conn, LoanApplication app) throws SQLException {
        String sql = "INSERT INTO LOAN_APPLICATION ("
                + "application_number, customer_id, product, branch_code, branch_name, "
                + "requested_amount, tenure_months, monthly_net_income, existing_monthly_obligations, "
                + "annual_interest_rate, application_status"
                + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, app.getApplicationNumber());
            ps.setLong(2, app.getCustomerId());
            ps.setString(3, app.getProduct().name());
            ps.setString(4, app.getBranchCode());
            ps.setString(5, app.getBranchName());
            ps.setBigDecimal(6, app.getRequestedAmount());
            ps.setInt(7, app.getTenureMonths());
            ps.setBigDecimal(8, app.getMonthlyNetIncome());
            ps.setBigDecimal(9, app.getExistingMonthlyObligations());
            ps.setBigDecimal(10, app.getAnnualInterestRate());
            ps.setString(11, app.getApplicationStatus().name());

            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    app.setApplicationId(keys.getLong(1));
                }
            }
            return app;
        }
    }

    public void updateDraftFinancialDetails(Connection conn, LoanApplication app) throws SQLException {
        String sql = "UPDATE LOAN_APPLICATION SET "
                + "requested_amount = ?, tenure_months = ?, monthly_net_income = ?, "
                + "existing_monthly_obligations = ? "
                + "WHERE application_id = ? AND application_status = 'DRAFT'";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBigDecimal(1, app.getRequestedAmount());
            ps.setInt(2, app.getTenureMonths());
            ps.setBigDecimal(3, app.getMonthlyNetIncome());
            ps.setBigDecimal(4, app.getExistingMonthlyObligations());
            ps.setLong(5, app.getApplicationId());

            int updatedRows = ps.executeUpdate();
            if (updatedRows == 0) {
                throw new SQLException("Update failed: application not found or no longer in DRAFT status.");
            }
        }
    }

    public void updateSubmissionAssessment(Connection conn, LoanApplication app) throws SQLException {
        String sql = "UPDATE LOAN_APPLICATION SET "
                + "proposed_emi = ?, foir_percentage = ?, eligibility_result = ?, eligibility_reasons = ?, "
                + "application_status = ?, submission_date = ?, reviewer_name = ?, reviewed_date = ?, decision_reason = ? "
                + "WHERE application_id = ? AND application_status = 'DRAFT'";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            if (app.getProposedEmi() != null) {
                ps.setBigDecimal(1, app.getProposedEmi());
            } else {
                ps.setNull(1, Types.DECIMAL);
            }

            if (app.getFoirPercentage() != null) {
                ps.setBigDecimal(2, app.getFoirPercentage());
            } else {
                ps.setNull(2, Types.DECIMAL);
            }

            ps.setString(3, app.getEligibilityResult());
            ps.setString(4, app.getEligibilityReasons());
            ps.setString(5, app.getApplicationStatus().name());
            ps.setTimestamp(6, Timestamp.valueOf(app.getSubmissionDate()));

            if (app.getReviewerName() != null) {
                ps.setString(7, app.getReviewerName());
            } else {
                ps.setNull(7, Types.VARCHAR);
            }

            if (app.getReviewedDate() != null) {
                ps.setTimestamp(8, Timestamp.valueOf(app.getReviewedDate()));
            } else {
                ps.setNull(8, Types.TIMESTAMP);
            }

            if (app.getDecisionReason() != null) {
                ps.setString(9, app.getDecisionReason());
            } else {
                ps.setNull(9, Types.VARCHAR);
            }

            ps.setLong(10, app.getApplicationId());

            int updatedRows = ps.executeUpdate();
            if (updatedRows == 0) {
                throw new SQLException("Submission update failed: application not found or not in DRAFT status.");
            }
        }
    }

    public boolean hasActiveApplicationForCustomerAndProduct(long customerId, LoanProduct product) throws SQLException {
        String sql = "SELECT 1 FROM LOAN_APPLICATION "
                + "WHERE customer_id = ? AND product = ? "
                + "AND application_status IN ('DRAFT', 'UNDER_REVIEW', 'APPROVED') LIMIT 1";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, customerId);
            ps.setString(2, product.name());

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public Optional<LoanApplication> findById(long applicationId) throws SQLException {
        String sql = BASE_SELECT + "WHERE application_id = ?";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, applicationId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }
        }
    }

    public Optional<LoanApplication> findByApplicationNumber(String applicationNumber) throws SQLException {
        String sql = BASE_SELECT + "WHERE application_number = ?";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, applicationNumber.trim());

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }
        }
    }

    public List<LoanApplication> findByCustomerId(long customerId) throws SQLException {
        String sql = BASE_SELECT + "WHERE customer_id = ? ORDER BY application_id DESC";
        return queryListWithSingleParam(sql, ps -> ps.setLong(1, customerId));
    }

    public List<LoanApplication> findByStatus(ApplicationStatus status) throws SQLException {
        String sql = BASE_SELECT + "WHERE application_status = ? ORDER BY application_id DESC";
        return queryListWithSingleParam(sql, ps -> ps.setString(1, status.name()));
    }

    public List<LoanApplication> findByProduct(LoanProduct product) throws SQLException {
        String sql = BASE_SELECT + "WHERE product = ? ORDER BY application_id DESC";
        return queryListWithSingleParam(sql, ps -> ps.setString(1, product.name()));
    }

    public List<LoanApplication> findAll() throws SQLException {
        String sql = BASE_SELECT + "ORDER BY application_id DESC";
        List<LoanApplication> applications = new ArrayList<>();

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                applications.add(mapRow(rs));
            }
        }
        return applications;
    }

    @FunctionalInterface
    private interface StatementBinder {
        void bind(PreparedStatement ps) throws SQLException;
    }

    private List<LoanApplication> queryListWithSingleParam(String sql, StatementBinder binder) throws SQLException {
        List<LoanApplication> applications = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            binder.bind(ps);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    applications.add(mapRow(rs));
                }
            }
        }
        return applications;
    }

    private LoanApplication mapRow(ResultSet rs) throws SQLException {
        LoanApplication app = new LoanApplication();
        app.setApplicationId(rs.getLong("application_id"));
        app.setApplicationNumber(rs.getString("application_number"));
        app.setCustomerId(rs.getLong("customer_id"));
        app.setProduct(LoanProduct.valueOf(rs.getString("product")));
        app.setBranchCode(rs.getString("branch_code"));
        app.setBranchName(rs.getString("branch_name"));
        app.setRequestedAmount(rs.getBigDecimal("requested_amount"));
        app.setTenureMonths(rs.getInt("tenure_months"));
        app.setMonthlyNetIncome(rs.getBigDecimal("monthly_net_income"));
        app.setExistingMonthlyObligations(rs.getBigDecimal("existing_monthly_obligations"));
        app.setAnnualInterestRate(rs.getBigDecimal("annual_interest_rate"));
        app.setProposedEmi(rs.getBigDecimal("proposed_emi"));
        app.setFoirPercentage(rs.getBigDecimal("foir_percentage"));
        app.setEligibilityResult(rs.getString("eligibility_result"));
        app.setEligibilityReasons(rs.getString("eligibility_reasons"));
        app.setApplicationStatus(ApplicationStatus.valueOf(rs.getString("application_status")));

        Timestamp created = rs.getTimestamp("created_date");
        if (created != null) {
            app.setCreatedDate(created.toLocalDateTime());
        }
        Timestamp submitted = rs.getTimestamp("submission_date");
        if (submitted != null) {
            app.setSubmissionDate(submitted.toLocalDateTime());
        }
        app.setReviewerName(rs.getString("reviewer_name"));
        Timestamp reviewed = rs.getTimestamp("reviewed_date");
        if (reviewed != null) {
            app.setReviewedDate(reviewed.toLocalDateTime());
        }
        app.setDecisionReason(rs.getString("decision_reason"));

        return app;
    }
}
