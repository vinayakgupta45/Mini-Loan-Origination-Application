# Mini Loan Origination Application — Part 1

A beginner-friendly, layered Java 17 + JDBC + MySQL console application modeled on the Newgen Java & SQL campus assignment.

## 1. Prerequisites
- **Java JDK 17+** (`java -version`)
- **Apache Maven 3.8+** (`mvn -version`)
- **MySQL Server 8.0+** running on `localhost:3306`

## 2. Database Setup (`mini_loan_db`)
1. Open **MySQL Workbench** or **MySQL Command Line Client**.
2. Execute `schema.sql` to create the `mini_loan_db` database and all 7 tables (`CUSTOMER`, `LOAN_APPLICATION`, `APPLICATION_HISTORY`, `DISBURSEMENT`, `SYSTEM_ALERTS`, `UTILITY_RUN`, `NG_CORE_BANKING`):
   ```sql
   SOURCE schema.sql;
   ```
3. *(Optional)* Load initial sample data without duplicates using `sample_data.sql`:
   ```sql
   SOURCE sample_data.sql;
   ```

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

## 4. Compile & Run Unit Tests
```powershell
mvn clean compile test
```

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
The entry point is `com.loanorigination.Main`. On startup it verifies the MySQL connection (`mini_loan_db`) and launches the 8-option console menu.

## 7. Testing Part 1 Features
1. **Add & Search Customer (Options 1–2):** Add a customer with a 10-digit unique mobile number and non-future DOB, then search by ID, name, or mobile.
2. **Create `PERSONAL` / `EDUCATION` Application (Option 3):** Creates a `DRAFT` application and logs `CREATED` in `APPLICATION_HISTORY`. Only one active (`DRAFT`, `UNDER_REVIEW`, `APPROVED`) application per customer per product is allowed.
3. **Edit `DRAFT` Application (Option 5):** Update requested amount, tenure, monthly net income, or obligations while status is `DRAFT`.
4. **Submit Application (Option 6):** Calculates `BigDecimal` EMI and FOIR, checks all customer and product rules, moves eligible apps to `UNDER_REVIEW` and ineligible apps to `REJECTED` (displaying all failed rules), and logs `SUBMITTED` in `APPLICATION_HISTORY`.
5. **View Applications & History (Options 4 & 7):** View/search applications and inspect the audit trail.
