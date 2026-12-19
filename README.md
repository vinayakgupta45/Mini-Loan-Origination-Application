# Mini Loan Origination Application (Console + Spring Boot Web UI)

A beginner-friendly, layered Java 17 + JDBC + MySQL + Spring Boot + Thymeleaf application modeled on the Newgen Java & SQL campus assignment.

Both interfaces share the **exact same backend services, DAOs, models, validations, and MySQL database (`mini_loan_db`)**.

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
Runs unit tests (`FinancialCalculatorTest`, `EligibilityServiceTest`), Part 2 database integration tests (`Part2IntegrationTest`), and Spring Boot MockMvc web tests (`WebLayerIntegrationTest`). See [TEST_CASES.md](TEST_CASES.md).

## 5. Verify JDBC Connectivity
```powershell
mvn -q exec:java "-Dexec.mainClass=com.loanorigination.config.DatabaseConfig"
```
Expected output:
```text
Database connected successfully! (Schema: mini_loan_db)
```

## 6. Run the Web Application (Spring Boot + Thymeleaf)
Start the web server:
```powershell
mvn spring-boot:run
```
Open in your browser:
- **Web Application URL:** `http://localhost:8080`
- Entry point: `com.loanorigination.web.LoanWebApplication`

### Web Pages Available
- **Dashboard (`/dashboard`):** Live counts by status (`DRAFT`, `UNDER_REVIEW`, `APPROVED`, `DISBURSED`, `EXIT`, `REJECTED`), total customers, overdue review count, total disbursed amount, and recent applications.
- **Customers (`/customers`):** Register new customers and search by ID, name, or mobile number.
- **New Loan Application (`/applications/new`):** Create a `DRAFT` `PERSONAL` or `EDUCATION` application with product limit & rate hints.
- **Loan Applications (`/applications`):** List all applications with status filters, product filter, and application number search.
- **Application Details (`/applications/{id}`):** View customer & loan details, EMI & FOIR results, eligibility reasons, edit financial details (only while `DRAFT`), submit `DRAFT` application, download TXT application form, and view `APPLICATION_HISTORY`.
- **Reviewer Queue (`/reviewer`):** View `UNDER_REVIEW` applications and approve or reject (mandatory rejection reason).
- **Disbursements (`/disbursements`):** Disburse full approved amount for `APPROVED` loans and view completed disbursements.
- **SQL Reports (`/reports`):** View all 6 reports (Application Register, Product Pipeline, Daily/Monthly/Quarterly Disbursements, Overdue Reviews, Customers Without Disbursement, Repeat Applicants).
- **Utilities & Core Push (`/utilities`):** Run Overdue Review Utility (and download exported CSV), inspect `SYSTEM_ALERTS` & `UTILITY_RUN`, and run Core Banking Data Push (`DISBURSED` → `EXIT`).

## 7. Run the Console Application (Still Supported)
```powershell
mvn -q exec:java
```
Entry point: `com.loanorigination.Main` (14-option console menu).
