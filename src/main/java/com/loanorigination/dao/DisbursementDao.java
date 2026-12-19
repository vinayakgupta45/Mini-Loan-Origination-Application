package com.loanorigination.dao;

import com.loanorigination.config.DatabaseConfig;
import com.loanorigination.model.Disbursement;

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
 * Data Access Object for the DISBURSEMENT table using JDBC PreparedStatements.
 */
public class DisbursementDao {

    public boolean existsByApplicationId(long applicationId) throws SQLException {
        String sql = "SELECT 1 FROM DISBURSEMENT WHERE application_id = ? LIMIT 1";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, applicationId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public Disbursement insert(Connection conn, Disbursement disbursement) throws SQLException {
        String sql = "INSERT INTO DISBURSEMENT ("
                + "application_id, disbursement_reference, disbursed_amount, "
                + "account_number, ifsc_code, disbursement_status, disbursed_by, remarks"
                + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?)";

        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, disbursement.getApplicationId());
            ps.setString(2, disbursement.getDisbursementReference());
            ps.setBigDecimal(3, disbursement.getDisbursedAmount());
            ps.setString(4, disbursement.getAccountNumber());
            ps.setString(5, disbursement.getIfscCode());
            ps.setString(6, disbursement.getDisbursementStatus());
            ps.setString(7, disbursement.getDisbursedBy());
            ps.setString(8, disbursement.getRemarks());

            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    disbursement.setDisbursementId(keys.getLong(1));
                }
            }
            return disbursement;
        }
    }

    public Optional<Disbursement> findByApplicationId(long applicationId) throws SQLException {
        String sql = "SELECT disbursement_id, application_id, disbursement_reference, disbursed_amount, "
                + "account_number, ifsc_code, disbursement_status, disbursed_by, disbursed_date, remarks "
                + "FROM DISBURSEMENT WHERE application_id = ?";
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

    public List<Disbursement> findAll() throws SQLException {
        String sql = "SELECT disbursement_id, application_id, disbursement_reference, disbursed_amount, "
                + "account_number, ifsc_code, disbursement_status, disbursed_by, disbursed_date, remarks "
                + "FROM DISBURSEMENT ORDER BY disbursement_id DESC";
        List<Disbursement> list = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
        }
        return list;
    }

    private Disbursement mapRow(ResultSet rs) throws SQLException {
        Disbursement d = new Disbursement();
        d.setDisbursementId(rs.getLong("disbursement_id"));
        d.setApplicationId(rs.getLong("application_id"));
        d.setDisbursementReference(rs.getString("disbursement_reference"));
        d.setDisbursedAmount(rs.getBigDecimal("disbursed_amount"));
        d.setAccountNumber(rs.getString("account_number"));
        d.setIfscCode(rs.getString("ifsc_code"));
        d.setDisbursementStatus(rs.getString("disbursement_status"));
        d.setDisbursedBy(rs.getString("disbursed_by"));
        Timestamp disbursedDate = rs.getTimestamp("disbursed_date");
        if (disbursedDate != null) {
            d.setDisbursedDate(disbursedDate.toLocalDateTime());
        }
        d.setRemarks(rs.getString("remarks"));
        return d;
    }
}
