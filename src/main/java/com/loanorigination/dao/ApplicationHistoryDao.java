package com.loanorigination.dao;

import com.loanorigination.config.DatabaseConfig;
import com.loanorigination.model.ApplicationHistory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

/**
 * Data Access Object for the APPLICATION_HISTORY table using JDBC PreparedStatements.
 */
public class ApplicationHistoryDao {

    public void insert(ApplicationHistory history) throws SQLException {
        try (Connection conn = DatabaseConfig.getConnection()) {
            insert(conn, history);
        }
    }

    /**
     * Inserts a history record using an existing Connection (useful inside a transaction).
     */
    public void insert(Connection conn, ApplicationHistory history) throws SQLException {
        String sql = "INSERT INTO APPLICATION_HISTORY "
                + "(application_id, action, old_status, new_status, remarks, action_by) "
                + "VALUES (?, ?, ?, ?, ?, ?)";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, history.getApplicationId());
            ps.setString(2, history.getAction());
            ps.setString(3, history.getOldStatus());
            ps.setString(4, history.getNewStatus());
            ps.setString(5, history.getRemarks());
            ps.setString(6, history.getActionBy());
            ps.executeUpdate();
        }
    }

    public List<ApplicationHistory> findByApplicationId(long applicationId) throws SQLException {
        String sql = "SELECT history_id, application_id, action, old_status, new_status, remarks, action_by, action_date "
                + "FROM APPLICATION_HISTORY WHERE application_id = ? ORDER BY action_date ASC, history_id ASC";

        List<ApplicationHistory> historyList = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, applicationId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    historyList.add(mapRow(rs));
                }
            }
        }
        return historyList;
    }

    private ApplicationHistory mapRow(ResultSet rs) throws SQLException {
        ApplicationHistory history = new ApplicationHistory();
        history.setHistoryId(rs.getLong("history_id"));
        history.setApplicationId(rs.getLong("application_id"));
        history.setAction(rs.getString("action"));
        history.setOldStatus(rs.getString("old_status"));
        history.setNewStatus(rs.getString("new_status"));
        history.setRemarks(rs.getString("remarks"));
        history.setActionBy(rs.getString("action_by"));
        Timestamp actionDate = rs.getTimestamp("action_date");
        if (actionDate != null) {
            history.setActionDate(actionDate.toLocalDateTime());
        }
        return history;
    }
}
