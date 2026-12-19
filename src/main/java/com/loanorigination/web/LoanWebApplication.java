package com.loanorigination.web;

import com.loanorigination.config.DatabaseConfig;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.sql.SQLException;

/**
 * Spring Boot web entry point for the Mini Loan Origination Application.
 * Reuses all existing Part 1 & Part 2 backend services, DAOs, models, and MySQL database.
 */
@SpringBootApplication
public class LoanWebApplication {

    public static void main(String[] args) {
        try {
            DatabaseConfig.verifyDatabaseConnectivity();
        } catch (SQLException e) {
            System.err.println("[Database Connection Error] " + e.getMessage());
            System.err.println("Please ensure MySQL is running, schema.sql has been executed on 'mini_loan_db',");
            System.err.println("and credentials are configured via DB_USER/DB_PASSWORD or db.local.properties.");
            System.exit(1);
        }
        SpringApplication.run(LoanWebApplication.class, args);
    }
}
