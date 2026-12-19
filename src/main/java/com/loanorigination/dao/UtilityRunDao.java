package com.loanorigination.dao;

import com.loanorigination.config.DatabaseConfig;
import com.loanorigination.model.UtilityRun;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

/**
 * Data Access Object for the UTILITY_RUN table using JDBC PreparedStatements.
 */
public class UtilityRunDao {

    public UtilityRun insert(UtilityRun run) throws SQLException {
        String sql = "INSERT INTO UTILITY_RUN ("
                + "utility_name, run_status, records_processed, records_succeeded, "
                + "records_failed, output_file_path, started_at, completed_at, summary, error_message"
                + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, run.getUtilityName());
            ps.setString(2, run.getRunStatus());
            ps.setInt(3, run.getRecordsProcessed());
            ps.setInt(4, run.getRecordsSucceeded());
            ps.setInt(5, run.getRecordsFailed());
            ps.setString(6, run.getOutputFilePath());
            ps.setTimestamp(7, Timestamp.valueOf(run.getStartedAt()));
            ps.setTimestamp(8, run.getCompletedAt() != null ? Timestamp.valueOf(run.getCompletedAt()) : null);
            ps.setString(9, run.getSummary());
            ps.setString(10, run.getErrorMessage());

            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    run.setRunId(keys.getLong(1));
                }
            }
            return run;
        }
    }

    public List<UtilityRun> findRecentByUtilityName(String utilityName, int limit) throws SQLException {
        String sql = "SELECT run_id, utility_name, run_status, records_processed, records_succeeded, "
                + "records_failed, output_file_path, started_at, completed_at, summary, error_message "
                + "FROM UTILITY_RUN WHERE utility_name = ? ORDER BY run_id DESC LIMIT ?";

        List<UtilityRun> list = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, utilityName);
            ps.setInt(2, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        }
        return list;
    }

    private UtilityRun mapRow(ResultSet rs) throws SQLException {
        UtilityRun run = new UtilityRun();
        run.setRunId(rs.getLong("run_id"));
        run.setUtilityName(rs.getString("utility_name"));
        run.setRunStatus(rs.getString("run_status"));
        run.setRecordsProcessed(rs.getInt("records_processed"));
        run.setRecordsSucceeded(rs.getInt("records_succeeded"));
        run.setRecordsFailed(rs.getInt("records_failed"));
        run.setOutputFilePath(rs.getString("output_file_path"));
        Timestamp started = rs.getTimestamp("started_at");
        if (started != null) {
            run.setStartedAt(started.toLocalDateTime());
        }
        Timestamp completed = rs.getTimestamp("completed_at");
        if (completed != null) {
            run.setCompletedAt(completed.toLocalDateTime());
        }
        run.setSummary(rs.getString("summary"));
        run.setErrorMessage(rs.getString("error_message"));
        return run;
    }
}
