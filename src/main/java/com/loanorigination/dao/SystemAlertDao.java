package com.loanorigination.dao;

import com.loanorigination.config.DatabaseConfig;
import com.loanorigination.model.SystemAlert;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

/**
 * Data Access Object for the SYSTEM_ALERTS table using JDBC PreparedStatements.
 */
public class SystemAlertDao {

    public boolean existsAlert(Connection conn, long applicationId, String alertType) throws SQLException {
        String sql = "SELECT 1 FROM SYSTEM_ALERTS WHERE application_id = ? AND alert_type = ? LIMIT 1";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, applicationId);
            ps.setString(2, alertType);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public SystemAlert insert(Connection conn, SystemAlert alert) throws SQLException {
        String sql = "INSERT INTO SYSTEM_ALERTS (application_id, alert_type, severity, message, is_resolved) "
                + "VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            if (alert.getApplicationId() != null) {
                ps.setLong(1, alert.getApplicationId());
            } else {
                ps.setNull(1, Types.BIGINT);
            }
            ps.setString(2, alert.getAlertType());
            ps.setString(3, alert.getSeverity());
            ps.setString(4, alert.getMessage());
            ps.setBoolean(5, alert.isResolved());
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    alert.setAlertId(keys.getLong(1));
                }
            }
            return alert;
        }
    }

    public List<SystemAlert> findByApplicationId(long applicationId) throws SQLException {
        String sql = "SELECT alert_id, application_id, alert_type, severity, message, is_resolved, created_at, resolved_at "
                + "FROM SYSTEM_ALERTS WHERE application_id = ? ORDER BY alert_id DESC";
        List<SystemAlert> list = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, applicationId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        }
        return list;
    }

    public List<SystemAlert> findAll() throws SQLException {
        String sql = "SELECT alert_id, application_id, alert_type, severity, message, is_resolved, created_at, resolved_at "
                + "FROM SYSTEM_ALERTS ORDER BY alert_id DESC";
        List<SystemAlert> list = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
        }
        return list;
    }

    private SystemAlert mapRow(ResultSet rs) throws SQLException {
        SystemAlert alert = new SystemAlert();
        alert.setAlertId(rs.getLong("alert_id"));
        long appId = rs.getLong("application_id");
        alert.setApplicationId(rs.wasNull() ? null : appId);
        alert.setAlertType(rs.getString("alert_type"));
        alert.setSeverity(rs.getString("severity"));
        alert.setMessage(rs.getString("message"));
        alert.setResolved(rs.getBoolean("is_resolved"));
        Timestamp created = rs.getTimestamp("created_at");
        if (created != null) {
            alert.setCreatedAt(created.toLocalDateTime());
        }
        Timestamp resolved = rs.getTimestamp("resolved_at");
        if (resolved != null) {
            alert.setResolvedAt(resolved.toLocalDateTime());
        }
        return alert;
    }
}
