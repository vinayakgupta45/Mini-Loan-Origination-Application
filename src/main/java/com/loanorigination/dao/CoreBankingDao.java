package com.loanorigination.dao;

import com.loanorigination.config.DatabaseConfig;
import com.loanorigination.model.CoreBankingRecord;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Data Access Object for the NG_CORE_BANKING table using JDBC PreparedStatements.
 */
public class CoreBankingDao {

    /**
     * Finds DISBURSED loan applications that have not yet been pushed to Core Banking
     * or whose previous push attempt FAILED (eligible for retry).
     */
    public List<CoreBankingRecord> findPushCandidates() throws SQLException {
        String sql = "SELECT la.application_id, la.application_number, la.customer_id, "
                + "la.annual_interest_rate, la.tenure_months, la.proposed_emi, la.requested_amount, "
                + "c.customer_name, c.mobile_number, "
                + "d.disbursement_id, d.disbursement_reference, d.disbursed_amount, d.disbursed_date, "
                + "ng.core_record_id, ng.loan_account_number, ng.push_status, ng.retry_count "
                + "FROM LOAN_APPLICATION la "
                + "JOIN CUSTOMER c ON la.customer_id = c.customer_id "
                + "JOIN DISBURSEMENT d ON la.application_id = d.application_id "
                + "LEFT JOIN NG_CORE_BANKING ng ON la.application_id = ng.application_id "
                + "WHERE la.application_status = 'DISBURSED' "
                + "  AND (ng.core_record_id IS NULL OR ng.push_status = 'FAILED') "
                + "ORDER BY la.application_id ASC";

        List<CoreBankingRecord> candidates = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                CoreBankingRecord rec = new CoreBankingRecord();
                long existingCoreId = rs.getLong("core_record_id");
                rec.setCoreRecordId(rs.wasNull() ? null : existingCoreId);
                rec.setApplicationId(rs.getLong("application_id"));
                rec.setApplicationNumber(rs.getString("application_number"));
                rec.setCustomerId(rs.getLong("customer_id"));
                rec.setCustomerName(rs.getString("customer_name"));
                rec.setMobileNumber(rs.getString("mobile_number"));
                rec.setDisbursementId(rs.getLong("disbursement_id"));
                rec.setDisbursementReference(rs.getString("disbursement_reference"));
                rec.setDisbursedAmount(rs.getBigDecimal("disbursed_amount"));
                Timestamp disbursedDate = rs.getTimestamp("disbursed_date");
                if (disbursedDate != null) {
                    rec.setDisbursedDate(disbursedDate.toLocalDateTime());
                }
                rec.setSanctionedAmount(rs.getBigDecimal("requested_amount"));
                rec.setInterestRate(rs.getBigDecimal("annual_interest_rate"));
                rec.setTenureMonths(rs.getInt("tenure_months"));
                rec.setEmiAmount(rs.getBigDecimal("proposed_emi"));
                rec.setLoanAccountNumber(rs.getString("loan_account_number"));
                rec.setPushStatus(rs.getString("push_status"));
                rec.setRetryCount(rs.getInt("retry_count"));
                candidates.add(rec);
            }
        }
        return candidates;
    }

    /**
     * Inserts a new NG_CORE_BANKING record or updates an existing FAILED record on retry.
     */
    public void saveOrUpdateAttempt(Connection conn, CoreBankingRecord record) throws SQLException {
        if (record.getCoreRecordId() == null) {
            String insertSql = "INSERT INTO NG_CORE_BANKING ("
                    + "application_id, application_number, customer_id, customer_name, mobile_number, "
                    + "disbursement_id, disbursement_reference, disbursed_amount, disbursed_date, "
                    + "loan_account_number, sanctioned_amount, interest_rate, tenure_months, emi_amount, "
                    + "account_status, push_status, retry_count, last_attempt_at, synced_at, error_message"
                    + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

            try (PreparedStatement ps = conn.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setLong(1, record.getApplicationId());
                ps.setString(2, record.getApplicationNumber());
                ps.setLong(3, record.getCustomerId());
                ps.setString(4, record.getCustomerName());
                ps.setString(5, record.getMobileNumber());
                ps.setLong(6, record.getDisbursementId());
                ps.setString(7, record.getDisbursementReference());
                ps.setBigDecimal(8, record.getDisbursedAmount());
                ps.setTimestamp(9, record.getDisbursedDate() != null ? Timestamp.valueOf(record.getDisbursedDate()) : null);
                ps.setString(10, record.getLoanAccountNumber());
                ps.setBigDecimal(11, record.getSanctionedAmount());
                ps.setBigDecimal(12, record.getInterestRate());
                ps.setInt(13, record.getTenureMonths());
                ps.setBigDecimal(14, record.getEmiAmount());
                ps.setString(15, record.getAccountStatus());
                ps.setString(16, record.getPushStatus());
                ps.setInt(17, record.getRetryCount());
                ps.setTimestamp(18, Timestamp.valueOf(record.getLastAttemptAt()));
                ps.setTimestamp(19, record.getSyncedAt() != null ? Timestamp.valueOf(record.getSyncedAt()) : null);
                ps.setString(20, record.getErrorMessage());

                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        record.setCoreRecordId(keys.getLong(1));
                    }
                }
            }
        } else {
            String updateSql = "UPDATE NG_CORE_BANKING SET "
                    + "account_status = ?, push_status = ?, retry_count = ?, "
                    + "last_attempt_at = ?, synced_at = ?, error_message = ? "
                    + "WHERE core_record_id = ? AND push_status <> 'SUCCESS'";

            try (PreparedStatement ps = conn.prepareStatement(updateSql)) {
                ps.setString(1, record.getAccountStatus());
                ps.setString(2, record.getPushStatus());
                ps.setInt(3, record.getRetryCount());
                ps.setTimestamp(4, Timestamp.valueOf(record.getLastAttemptAt()));
                ps.setTimestamp(5, record.getSyncedAt() != null ? Timestamp.valueOf(record.getSyncedAt()) : null);
                ps.setString(6, record.getErrorMessage());
                ps.setLong(7, record.getCoreRecordId());

                int updated = ps.executeUpdate();
                if (updated == 0) {
                    throw new SQLException("Duplicate Core Banking push prevented for application ID: "
                            + record.getApplicationId());
                }
            }
        }
    }

    public Optional<CoreBankingRecord> findByApplicationId(long applicationId) throws SQLException {
        String sql = "SELECT core_record_id, application_id, application_number, customer_id, customer_name, "
                + "mobile_number, disbursement_id, disbursement_reference, disbursed_amount, disbursed_date, "
                + "loan_account_number, sanctioned_amount, interest_rate, tenure_months, emi_amount, "
                + "account_status, push_status, retry_count, last_attempt_at, synced_at, error_message "
                + "FROM NG_CORE_BANKING WHERE application_id = ?";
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

    public List<CoreBankingRecord> findAll() throws SQLException {
        String sql = "SELECT core_record_id, application_id, application_number, customer_id, customer_name, "
                + "mobile_number, disbursement_id, disbursement_reference, disbursed_amount, disbursed_date, "
                + "loan_account_number, sanctioned_amount, interest_rate, tenure_months, emi_amount, "
                + "account_status, push_status, retry_count, last_attempt_at, synced_at, error_message "
                + "FROM NG_CORE_BANKING ORDER BY core_record_id DESC";
        List<CoreBankingRecord> list = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
        }
        return list;
    }

    private CoreBankingRecord mapRow(ResultSet rs) throws SQLException {
        CoreBankingRecord rec = new CoreBankingRecord();
        rec.setCoreRecordId(rs.getLong("core_record_id"));
        rec.setApplicationId(rs.getLong("application_id"));
        rec.setApplicationNumber(rs.getString("application_number"));
        rec.setCustomerId(rs.getLong("customer_id"));
        rec.setCustomerName(rs.getString("customer_name"));
        rec.setMobileNumber(rs.getString("mobile_number"));
        long disbId = rs.getLong("disbursement_id");
        rec.setDisbursementId(rs.wasNull() ? null : disbId);
        rec.setDisbursementReference(rs.getString("disbursement_reference"));
        rec.setDisbursedAmount(rs.getBigDecimal("disbursed_amount"));
        Timestamp disbDate = rs.getTimestamp("disbursed_date");
        if (disbDate != null) {
            rec.setDisbursedDate(disbDate.toLocalDateTime());
        }
        rec.setLoanAccountNumber(rs.getString("loan_account_number"));
        rec.setSanctionedAmount(rs.getBigDecimal("sanctioned_amount"));
        rec.setInterestRate(rs.getBigDecimal("interest_rate"));
        rec.setTenureMonths(rs.getInt("tenure_months"));
        rec.setEmiAmount(rs.getBigDecimal("emi_amount"));
        rec.setAccountStatus(rs.getString("account_status"));
        rec.setPushStatus(rs.getString("push_status"));
        rec.setRetryCount(rs.getInt("retry_count"));
        Timestamp lastAttempt = rs.getTimestamp("last_attempt_at");
        if (lastAttempt != null) {
            rec.setLastAttemptAt(lastAttempt.toLocalDateTime());
        }
        Timestamp synced = rs.getTimestamp("synced_at");
        if (synced != null) {
            rec.setSyncedAt(synced.toLocalDateTime());
        }
        rec.setErrorMessage(rs.getString("error_message"));
        return rec;
    }
}
