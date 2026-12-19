-- ============================================================================
-- Sample Data for Mini Loan Origination Application (Part 1)
-- Safe to re-run: checks for existing records to avoid duplicates.
-- ============================================================================

USE mini_loan_db;

-- Sample Customers (unique mobile_number prevents duplicates)
INSERT IGNORE INTO CUSTOMER (customer_name, date_of_birth, mobile_number) VALUES
    ('Aarav Sharma',   '1995-04-12', '9876543210'), -- Age ~31, eligible age
    ('Priya Nair',     '1999-08-25', '9876543211'), -- Age ~27, eligible age
    ('Rohan Verma',    '1963-02-10', '9876543212'), -- Age ~63, fails max age (60) at submission
    ('Ananya Gupta',   '2007-06-15', '9876543213'); -- Age ~19, fails min age (21) at submission

-- Sample Loan Applications (unique application_number prevents duplicates)
-- 1) DRAFT Personal Loan for Aarav Sharma (ready to edit or submit)
INSERT IGNORE INTO LOAN_APPLICATION (
    application_number, customer_id, product, branch_code, branch_name,
    requested_amount, tenure_months, monthly_net_income, existing_monthly_obligations,
    annual_interest_rate, application_status
) VALUES (
    'APP-20261218-100001',
    (SELECT customer_id FROM CUSTOMER WHERE mobile_number = '9876543210'),
    'PERSONAL', 'BR001', 'New Delhi Main Branch',
    200000.00, 36, 50000.00, 5000.00,
    12.00, 'DRAFT'
);

-- 2) UNDER_REVIEW Education Loan for Priya Nair (already submitted & eligible)
INSERT IGNORE INTO LOAN_APPLICATION (
    application_number, customer_id, product, branch_code, branch_name,
    requested_amount, tenure_months, monthly_net_income, existing_monthly_obligations,
    annual_interest_rate, proposed_emi, foir_percentage,
    eligibility_result, eligibility_reasons, application_status, submission_date
) VALUES (
    'APP-20261218-100002',
    (SELECT customer_id FROM CUSTOMER WHERE mobile_number = '9876543211'),
    'EDUCATION', 'BR002', 'Bengaluru Tech Park Branch',
    300000.00, 60, 30000.00, 2000.00,
    10.00, 6374.11, 27.91,
    'ELIGIBLE', 'All eligibility criteria passed.', 'UNDER_REVIEW', CURRENT_TIMESTAMP
);

-- 3) REJECTED Personal Loan for Priya Nair
INSERT IGNORE INTO LOAN_APPLICATION (
    application_number, customer_id, product, branch_code, branch_name,
    requested_amount, tenure_months, monthly_net_income, existing_monthly_obligations,
    annual_interest_rate, proposed_emi, foir_percentage,
    eligibility_result, eligibility_reasons, application_status, submission_date,
    reviewer_name, reviewed_date, decision_reason
) VALUES (
    'APP-20261218-100003',
    (SELECT customer_id FROM CUSTOMER WHERE mobile_number = '9876543211'),
    'PERSONAL', 'BR002', 'Bengaluru Tech Park Branch',
    450000.00, 24, 30000.00, 10000.00,
    12.00, 21183.06, 103.94,
    'INELIGIBLE', 'FOIR (103.94%) exceeds maximum allowed limit of 50.00%.', 'REJECTED', CURRENT_TIMESTAMP,
    'SYSTEM', CURRENT_TIMESTAMP, 'Rejected during submission: FOIR (103.94%) exceeds maximum allowed limit of 50.00%.'
);

-- Sample Application History (insert only if application has no history yet)
INSERT INTO APPLICATION_HISTORY (application_id, action, old_status, new_status, remarks, action_by)
SELECT la.application_id, 'CREATED', NULL, 'DRAFT', 'Draft PERSONAL loan application created.', 'CONSOLE_USER'
FROM LOAN_APPLICATION la
WHERE la.application_number = 'APP-20261218-100001'
  AND NOT EXISTS (SELECT 1 FROM APPLICATION_HISTORY ah WHERE ah.application_id = la.application_id);

INSERT INTO APPLICATION_HISTORY (application_id, action, old_status, new_status, remarks, action_by)
SELECT la.application_id, 'CREATED', NULL, 'DRAFT', 'Draft EDUCATION loan application created.', 'CONSOLE_USER'
FROM LOAN_APPLICATION la
WHERE la.application_number = 'APP-20261218-100002'
  AND NOT EXISTS (SELECT 1 FROM APPLICATION_HISTORY ah WHERE ah.application_id = la.application_id AND ah.action = 'CREATED');

INSERT INTO APPLICATION_HISTORY (application_id, action, old_status, new_status, remarks, action_by)
SELECT la.application_id, 'SUBMITTED', 'DRAFT', 'UNDER_REVIEW', 'Eligible: EMI=Rs. 6374.11, FOIR=27.91%.', 'CONSOLE_USER'
FROM LOAN_APPLICATION la
WHERE la.application_number = 'APP-20261218-100002'
  AND NOT EXISTS (SELECT 1 FROM APPLICATION_HISTORY ah WHERE ah.application_id = la.application_id AND ah.action = 'SUBMITTED');

INSERT INTO APPLICATION_HISTORY (application_id, action, old_status, new_status, remarks, action_by)
SELECT la.application_id, 'CREATED', NULL, 'DRAFT', 'Draft PERSONAL loan application created.', 'CONSOLE_USER'
FROM LOAN_APPLICATION la
WHERE la.application_number = 'APP-20261218-100003'
  AND NOT EXISTS (SELECT 1 FROM APPLICATION_HISTORY ah WHERE ah.application_id = la.application_id AND ah.action = 'CREATED');

INSERT INTO APPLICATION_HISTORY (application_id, action, old_status, new_status, remarks, action_by)
SELECT la.application_id, 'SUBMITTED', 'DRAFT', 'REJECTED', 'Ineligible: FOIR (103.94%) exceeds maximum allowed limit of 50.00%.', 'CONSOLE_USER'
FROM LOAN_APPLICATION la
WHERE la.application_number = 'APP-20261218-100003'
  AND NOT EXISTS (SELECT 1 FROM APPLICATION_HISTORY ah WHERE ah.application_id = la.application_id AND ah.action = 'SUBMITTED');
