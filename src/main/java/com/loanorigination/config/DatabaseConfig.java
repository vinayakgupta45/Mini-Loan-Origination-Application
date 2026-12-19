package com.loanorigination.config;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Manages MySQL JDBC connection configuration.
 * Configuration priority (highest to lowest):
 * 1. Environment variables: DB_URL, DB_USER, DB_PASSWORD
 * 2. Local git-ignored file: db.local.properties (in project root)
 * 3. Classpath template: src/main/resources/db.properties
 */
public final class DatabaseConfig {

    private static final String PROPERTIES_FILE = "db.properties";
    private static final String LOCAL_PROPERTIES_FILE = "db.local.properties";

    private static final String url;
    private static final String username;
    private static final String password;

    static {
        Properties props = new Properties();
        try (InputStream input = DatabaseConfig.class.getClassLoader().getResourceAsStream(PROPERTIES_FILE)) {
            if (input != null) {
                props.load(input);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load " + PROPERTIES_FILE, e);
        }

        // Load optional local override file (not tracked in git)
        try (InputStream localInput = new FileInputStream(LOCAL_PROPERTIES_FILE)) {
            props.load(localInput);
        } catch (IOException ignored) {
            // Optional local override file may not exist
        }

        url = getConfigValue("DB_URL", props.getProperty("db.url",
                "jdbc:mysql://localhost:3306/mini_loan_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"));
        username = getConfigValue("DB_USER", props.getProperty("db.username", "root"));
        password = getConfigValue("DB_PASSWORD", props.getProperty("db.password", ""));

        String driver = props.getProperty("db.driver", "com.mysql.cj.jdbc.Driver");
        try {
            Class.forName(driver);
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("MySQL JDBC Driver not found: " + driver, e);
        }
    }

    private DatabaseConfig() {
        // Utility class
    }

    private static String getConfigValue(String envKey, String defaultValue) {
        String envValue = System.getenv(envKey);
        if (envValue != null && !envValue.isBlank()) {
            return envValue.trim();
        }
        return defaultValue;
    }

    /**
     * Opens and returns a new JDBC Connection to MySQL.
     * Callers must close the connection using try-with-resources.
     */
    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(url, username, password);
    }

    public static String getUrl() {
        return url;
    }

    /**
     * Verifies JDBC connection, active database availability,
     * and read access to CUSTOMER and LOAN_APPLICATION tables.
     */
    public static void verifyDatabaseConnectivity() throws SQLException {
        try (Connection conn = getConnection()) {
            String activeDb = null;
            try (PreparedStatement ps = conn.prepareStatement("SELECT DATABASE()");
                 ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    activeDb = rs.getString(1);
                }
            }
            if (activeDb == null || activeDb.isBlank()) {
                throw new SQLException("Connected to MySQL, but no active database is selected.");
            }

            try (PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM CUSTOMER");
                 ResultSet rs = ps.executeQuery()) {
                rs.next();
            }

            try (PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM LOAN_APPLICATION");
                 ResultSet rs = ps.executeQuery()) {
                rs.next();
            }

            System.out.println("Database connected successfully! (Schema: " + activeDb + ")");
        }
    }

    /**
     * Standalone entry point to verify database connectivity from Maven/CLI.
     */
    public static void main(String[] args) {
        try {
            verifyDatabaseConnectivity();
        } catch (SQLException e) {
            System.err.println("Database connection check failed: " + e.getMessage());
            System.exit(1);
        }
    }
}
