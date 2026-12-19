-- ============================================================================
-- Six SQL Reports for Mini Loan Origination Application (Part 2)
-- Database: mini_loan_db (MySQL 8.0+)
-- ============================================================================

USE mini_loan_db;

-- ----------------------------------------------------------------------------
-- 1. Application Register
-- Lists all applications with customer, product, EMI, FOIR, status, and dates.
-- ----------------------------------------------------------------------------
SELECT
    la.application_id                                          AS 'App ID',
    la.application_number                                      AS 'App Number',
    c.customer_name                                            AS 'Customer Name',
    c.mobile_number                                            AS 'Mobile',
    la.product                                                 AS 'Product',
    la.requested_amount                                        AS 'Amount(Rs.)',
    la.tenure_months                                           AS 'Tenure',
    COALESCE(CAST(la.proposed_emi AS CHAR), '-')               AS 'EMI(Rs.)',
    COALESCE(CAST(la.foir_percentage AS CHAR), '-')            AS 'FOIR(%)',
    la.application_status                                      AS 'Status',
    DATE_FORMAT(la.created_date, '%Y-%m-%d %H:%i')             AS 'Created On'
FROM LOAN_APPLICATION la
JOIN CUSTOMER c ON la.customer_id = c.customer_id
ORDER BY la.application_id DESC;

-- ----------------------------------------------------------------------------
-- 2. Product Pipeline
-- Summarizes application count and requested amount by product and status.
-- ----------------------------------------------------------------------------
SELECT
    product                                                    AS 'Product',
    application_status                                         AS 'Status',
    COUNT(*)                                                   AS 'Application Count',
    COALESCE(SUM(requested_amount), 0.00)                      AS 'Total Amount(Rs.)'
FROM LOAN_APPLICATION
GROUP BY product, application_status
ORDER BY product ASC, application_status ASC;

-- ----------------------------------------------------------------------------
-- 3A. Daily Disbursement Report
-- ----------------------------------------------------------------------------
SELECT
    DATE(disbursed_date)                                       AS 'Disbursement Date',
    COUNT(*)                                                   AS 'Loans Disbursed',
    COALESCE(SUM(disbursed_amount), 0.00)                      AS 'Total Disbursed(Rs.)'
FROM DISBURSEMENT
GROUP BY DATE(disbursed_date)
ORDER BY DATE(disbursed_date) DESC;

-- ----------------------------------------------------------------------------
-- 3B. Monthly Disbursement Report
-- ----------------------------------------------------------------------------
SELECT
    DATE_FORMAT(disbursed_date, '%Y-%m')                       AS 'Month (YYYY-MM)',
    COUNT(*)                                                   AS 'Loans Disbursed',
    COALESCE(SUM(disbursed_amount), 0.00)                      AS 'Total Disbursed(Rs.)'
FROM DISBURSEMENT
GROUP BY DATE_FORMAT(disbursed_date, '%Y-%m')
ORDER BY DATE_FORMAT(disbursed_date, '%Y-%m') DESC;

-- ----------------------------------------------------------------------------
-- 3C. Quarterly Disbursement Report
-- ----------------------------------------------------------------------------
SELECT
    CONCAT(YEAR(disbursed_date), '-Q', QUARTER(disbursed_date)) AS 'Quarter',
    COUNT(*)                                                    AS 'Loans Disbursed',
    COALESCE(SUM(disbursed_amount), 0.00)                       AS 'Total Disbursed(Rs.)'
FROM DISBURSEMENT
GROUP BY CONCAT(YEAR(disbursed_date), '-Q', QUARTER(disbursed_date))
ORDER BY CONCAT(YEAR(disbursed_date), '-Q', QUARTER(disbursed_date)) DESC;

-- ----------------------------------------------------------------------------
-- 4. Overdue Reviews (> 2 Calendar Days in UNDER_REVIEW)
-- ----------------------------------------------------------------------------
SELECT
    la.application_id                                                       AS 'App ID',
    la.application_number                                                   AS 'App Number',
    c.customer_name                                                         AS 'Customer Name',
    c.mobile_number                                                         AS 'Mobile',
    la.product                                                              AS 'Product',
    la.requested_amount                                                     AS 'Amount(Rs.)',
    DATE_FORMAT(COALESCE(la.submission_date, la.created_date), '%Y-%m-%d')  AS 'Submitted Date',
    DATEDIFF(CURDATE(), DATE(COALESCE(la.submission_date, la.created_date))) AS 'Days Pending',
    CASE WHEN sa.alert_id IS NOT NULL THEN 'YES' ELSE 'NO' END              AS 'Alert Raised'
FROM LOAN_APPLICATION la
JOIN CUSTOMER c ON la.customer_id = c.customer_id
LEFT JOIN SYSTEM_ALERTS sa
    ON la.application_id = sa.application_id
   AND sa.alert_type = 'REVIEW_OVERDUE'
WHERE la.application_status = 'UNDER_REVIEW'
  AND DATEDIFF(CURDATE(), DATE(COALESCE(la.submission_date, la.created_date))) > 2
ORDER BY DATEDIFF(CURDATE(), DATE(COALESCE(la.submission_date, la.created_date))) DESC, la.application_id ASC;

-- ----------------------------------------------------------------------------
-- 5. Customers Without Disbursement
-- ----------------------------------------------------------------------------
SELECT
    c.customer_id                                              AS 'Customer ID',
    c.customer_name                                            AS 'Customer Name',
    c.mobile_number                                            AS 'Mobile',
    COUNT(la.application_id)                                   AS 'Total Applications'
FROM CUSTOMER c
LEFT JOIN LOAN_APPLICATION la ON c.customer_id = la.customer_id
LEFT JOIN DISBURSEMENT d ON la.application_id = d.application_id
GROUP BY c.customer_id, c.customer_name, c.mobile_number
HAVING COUNT(d.disbursement_id) = 0
ORDER BY c.customer_id ASC;

-- ----------------------------------------------------------------------------
-- 6. Repeat Applicants (Customers with > 1 Loan Application)
-- ----------------------------------------------------------------------------
SELECT
    c.customer_id                                                                                   AS 'Customer ID',
    c.customer_name                                                                                 AS 'Customer Name',
    c.mobile_number                                                                                 AS 'Mobile',
    COUNT(la.application_id)                                                                        AS 'Total Apps',
    SUM(CASE WHEN la.application_status IN ('DRAFT', 'UNDER_REVIEW', 'APPROVED') THEN 1 ELSE 0 END) AS 'Active',
    SUM(CASE WHEN la.application_status IN ('DISBURSED', 'EXIT') THEN 1 ELSE 0 END)                 AS 'Disbursed/Exit',
    SUM(CASE WHEN la.application_status = 'REJECTED' THEN 1 ELSE 0 END)                             AS 'Rejected'
FROM CUSTOMER c
JOIN LOAN_APPLICATION la ON c.customer_id = la.customer_id
GROUP BY c.customer_id, c.customer_name, c.mobile_number
HAVING COUNT(la.application_id) > 1
ORDER BY COUNT(la.application_id) DESC, c.customer_id ASC;
