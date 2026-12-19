# Mini Loan Origination Application (Part 1 & Part 2)

A beginner-friendly, layered Java 17 + JDBC + MySQL console application modeled on the Newgen Java & SQL campus assignment.

## 1. Prerequisites
- **Java JDK 17+** (`java -version`)
- **Apache Maven 3.8+** (`mvn -version`)
- **MySQL Server 8.0+** running on `localhost:3306`

## 2. Database Setup (`mini_loan_db`)
1. Open **MySQL Workbench** or **MySQL Command Line Client**.
2. Execute [schema.sql](schema.sql) to create `mini_loan_db` and all 7 tables (`CUSTOMER`, `LOAN_APPLICATION`, `APPLICATION_HISTORY`, `DISBURSEMENT`, `SYSTEM_ALERTS`, `UTILITY_RUN`, `NG_CORE_BANKING`):
   ```sql
   SOURCE schema.sql;
   ```
3. *(Optional)* Load initial sample data without duplicates using [sample_data.sql](sample_data.sql):
   ```sql
   SOURCE sample_data.sql;
   ```
4. View the entity relationships and status lifecycle in [ER_DIAGRAM.md](ER_DIAGRAM.md), and standalone SQL report queries in [reports.sql](reports.sql).

## 3. MySQL Configuration
Credentials are **never** hardcoded in Java source code or committed to Git. Configure them using either:

- **Option A — Git-ignored local file (`db.local.properties` in project root):**
  ```properties
  db.url=jdbc:mysql://localhost:3306/mini_loan_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC
  db.username=root
  db.password=YOUR_MYSQL_PASSWORD
  ```
- **Option B — Environment variables:**
  ```powershell
  $env:DB_URL="jdbc:mysql://localhost:3306/mini_loan_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
  $env:DB_USER="root"
  $env:DB_PASSWORD="YOUR_MYSQL_PASSWORD"
  ```

## 4. Compile & Run Automated Tests
```powershell
mvn clean test
```
See [TEST_CASES.md](TEST_CASES.md) for all unit and integration test cases.

## 5. Verify JDBC Connectivity
```powershell
mvn -q exec:java "-Dexec.mainClass=com.loanorigination.config.DatabaseConfig"
```
Expected output:
```text
Database connected successfully! (Schema: mini_loan_db)
```

## 6. Run the Application
```powershell
mvn -q exec:java
```
The entry point is `com.loanorigination.Main`. On startup it verifies MySQL connectivity, starts the `ScheduledExecutorService` background overdue-review monitor, and opens the 14-option console menu:

### Part 1 Menu Options
1. **Add Customer** — Validates name, non-future DOB, and unique 10-digit mobile.
2. **Search Customer** — Search by ID, name, mobile, or list all.
3. **Create Loan Application** — Creates a `DRAFT` `PERSONAL` or `EDUCATION` loan (enforces 1 active app per customer per product).
4. **View Loan Applications** — View all or search by ID, number, customer ID, status, or product.
5. **Edit DRAFT Application** — Updates financial details while status is `DRAFT`.
6. **Submit Loan Application** — Calculates `BigDecimal` EMI & FOIR, evaluates all rules, moves to `UNDER_REVIEW` or `REJECTED`, and logs history.
7. **View Application History** — Shows chronological audit trail from `APPLICATION_HISTORY`.

### Part 2 Menu Options
8. **Reviewer Approval/Rejection** — Lists `UNDER_REVIEW` applications, allows approval (`APPROVED`) or rejection (`REJECTED`, mandatory reason), saves reviewer code/date/reason, and logs history.
9. **Disburse Approved Loan** — Disburses full approved amount for `APPROVED` loans inside a JDBC transaction, generates a unique `DISB-*` reference, prevents duplicates, and moves status to `DISBURSED`.
10. **Generate Application Form** — Exports a formatted `.txt` form under `generated-forms/`.
11. **Run Overdue Utility** — Runs overdue detection (>2 calendar days in `UNDER_REVIEW`), raises `REVIEW_OVERDUE` alerts without duplicates, exports `exports/pending_reviews_*.csv` with `OverdueFlag`, and logs `UTILITY_RUN`.
12. **Run Core Banking Data Push** — Pushes `DISBURSED` customer & disbursement details to `NG_CORE_BANKING`, supports retries after failures, prevents duplicates, and moves pushed applications to `EXIT`.
13. **View SQL Reports** — Runs the 6 reports (Application Register, Product Pipeline, Daily/Monthly/Quarterly Disbursements, Overdue Reviews, Customers Without Disbursement, Repeat Applicants).
14. **Exit** — Stops the background scheduler and exits cleanly.
