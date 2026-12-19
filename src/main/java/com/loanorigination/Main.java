package com.loanorigination;

import com.loanorigination.config.DatabaseConfig;
import com.loanorigination.console.LoanConsoleMenu;
import com.loanorigination.service.OverdueReviewService;

import java.sql.SQLException;
import java.util.Scanner;

/**
 * Application entry point for the Mini Loan Origination Application (Part 1 + Part 2).
 */
public class Main {

    public static void main(String[] args) {
        try {
            DatabaseConfig.verifyDatabaseConnectivity();
        } catch (SQLException e) {
            System.err.println("[Database Connection Error] " + e.getMessage());
            System.err.println("Please ensure MySQL is running, schema.sql has been executed on 'mini_loan_db',");
            System.err.println("and credentials are configured via DB_USER/DB_PASSWORD or db.local.properties.");
            System.exit(1);
        }

        OverdueReviewService overdueReviewService = new OverdueReviewService();
        overdueReviewService.startScheduler(60, 60);

        try (Scanner scanner = new Scanner(System.in)) {
            LoanConsoleMenu menu = new LoanConsoleMenu(scanner, overdueReviewService);
            menu.start();
        } finally {
            overdueReviewService.stopScheduler();
        }
    }
}
