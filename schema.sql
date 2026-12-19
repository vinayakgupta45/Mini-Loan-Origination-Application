-- ============================================================================
-- Mini Loan Origination Application - MySQL Database Schema (Part 1 + Part 2)
-- ============================================================================

CREATE DATABASE IF NOT EXISTS mini_loan_db;
USE mini_loan_db;

-- ----------------------------------------------------------------------------
-- 1. CUSTOMER
-- Stores applicant master details.
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS CUSTOMER (
    customer_id     BIGINT AUTO_INCREMENT PRIMARY KEY,
    customer_name   VARCHAR(100) NOT NULL,
    date_of_birth   DATE         NOT NULL,
    mobile_number   VARCHAR(15)  NOT NULL,
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uq_customer_mobile UNIQUE (mobile_number)
);

CREATE INDEX idx_customer_name ON CUSTOMER (customer_name);

-- ----------------------------------------------------------------------------
-- 2. LOAN_APPLICATION
-- Canonical statuses: DRAFT, UNDER_REVIEW, APPROVED, REJECTED, DISBURSED, EXIT
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS LOAN_APPLICATION (
    application_id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    application_number           VARCHAR(30)    NOT NULL,
    customer_id                  BIGINT         NOT NULL,
    product                      VARCHAR(20)    NOT NULL,
    branch_code                  VARCHAR(20)    NOT NULL,
    branch_name                  VARCHAR(100)   NOT NULL,
    requested_amount             DECIMAL(15, 2) NOT NULL,
    tenure_months                INT            NOT NULL,
    monthly_net_income           DECIMAL(15, 2) NOT NULL,
    existing_monthly_obligations DECIMAL(15, 2) NOT NULL DEFAULT 0.00,
    annual_interest_rate         DECIMAL(5, 2)  NOT NULL,
    proposed_emi                 DECIMAL(15, 2) NULL,
    foir_percentage              DECIMAL(6, 2)  NULL,
    eligibility_result           VARCHAR(20)    NULL,
    eligibility_reasons          TEXT           NULL,
    application_status           VARCHAR(20)    NOT NULL DEFAULT 'DRAFT',
    created_date                 TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    submission_date              TIMESTAMP      NULL,
    reviewer_code                VARCHAR(50)    NULL,
    reviewer_name                VARCHAR(100)   NULL,
    reviewed_date                TIMESTAMP      NULL,
    decision_reason              TEXT           NULL,

    CONSTRAINT uq_loan_application_number UNIQUE (application_number),
    CONSTRAINT fk_loan_app_customer FOREIGN KEY (customer_id)
        REFERENCES CUSTOMER (customer_id)
        ON DELETE RESTRICT
        ON UPDATE CASCADE
);

CREATE INDEX idx_loan_app_customer_product_status
    ON LOAN_APPLICATION (customer_id, product, application_status);
CREATE INDEX idx_loan_app_status
    ON LOAN_APPLICATION (application_status);

-- ----------------------------------------------------------------------------
-- 3. APPLICATION_HISTORY
-- Tracks every state change / significant action on a loan application.
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS APPLICATION_HISTORY (
    history_id      BIGINT AUTO_INCREMENT PRIMARY KEY,
    application_id  BIGINT       NOT NULL,
    action          VARCHAR(50)  NOT NULL,
    old_status      VARCHAR(20)  NULL,
    new_status      VARCHAR(20)  NOT NULL,
    remarks         TEXT         NULL,
    action_by       VARCHAR(100) NOT NULL,
    action_date     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_history_application FOREIGN KEY (application_id)
        REFERENCES LOAN_APPLICATION (application_id)
        ON DELETE CASCADE
        ON UPDATE CASCADE
);

CREATE INDEX idx_history_application_id ON APPLICATION_HISTORY (application_id);

-- ----------------------------------------------------------------------------
-- 4. DISBURSEMENT
-- Stores loan disbursement details once an application is APPROVED.
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS DISBURSEMENT (
    disbursement_id        BIGINT AUTO_INCREMENT PRIMARY KEY,
    application_id         BIGINT         NOT NULL,
    disbursement_reference VARCHAR(50)    NOT NULL,
    disbursed_amount       DECIMAL(15, 2) NOT NULL,
    account_number         VARCHAR(30)    NOT NULL,
    ifsc_code              VARCHAR(20)    NOT NULL,
    disbursement_status    VARCHAR(20)    NOT NULL DEFAULT 'DISBURSED',
    disbursed_by           VARCHAR(50)    NULL,
    disbursed_date         TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    remarks                TEXT           NULL,

    CONSTRAINT uq_disbursement_app UNIQUE (application_id),
    CONSTRAINT uq_disbursement_ref UNIQUE (disbursement_reference),
    CONSTRAINT fk_disbursement_application FOREIGN KEY (application_id)
        REFERENCES LOAN_APPLICATION (application_id)
        ON DELETE RESTRICT
        ON UPDATE CASCADE
);

-- ----------------------------------------------------------------------------
-- 5. SYSTEM_ALERTS
-- Stores operational / SLA alerts (e.g., REVIEW_OVERDUE).
-- Unique constraint (application_id, alert_type) prevents duplicate alerts.
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS SYSTEM_ALERTS (
    alert_id        BIGINT AUTO_INCREMENT PRIMARY KEY,
    application_id  BIGINT       NULL,
    alert_type      VARCHAR(50)  NOT NULL,
    severity        VARCHAR(20)  NOT NULL,
    message         TEXT         NOT NULL,
    is_resolved     BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    resolved_at     TIMESTAMP    NULL,

    CONSTRAINT uq_alert_app_type UNIQUE (application_id, alert_type),
    CONSTRAINT fk_alert_application FOREIGN KEY (application_id)
        REFERENCES LOAN_APPLICATION (application_id)
        ON DELETE SET NULL
        ON UPDATE CASCADE
);

CREATE INDEX idx_alerts_resolved_created ON SYSTEM_ALERTS (is_resolved, created_at);

-- ----------------------------------------------------------------------------
-- 6. UTILITY_RUN
-- Logs batch/scheduled utility executions (Overdue Review, Core Banking Push).
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS UTILITY_RUN (
    run_id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    utility_name      VARCHAR(100) NOT NULL,
    run_status        VARCHAR(20)  NOT NULL,
    records_processed INT          NOT NULL DEFAULT 0,
    records_succeeded INT          NOT NULL DEFAULT 0,
    records_failed    INT          NOT NULL DEFAULT 0,
    output_file_path  VARCHAR(255) NULL,
    started_at        TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at      TIMESTAMP    NULL,
    summary           TEXT         NULL,
    error_message     TEXT         NULL
);

CREATE INDEX idx_utility_run_name_status ON UTILITY_RUN (utility_name, run_status);

-- ----------------------------------------------------------------------------
-- 7. NG_CORE_BANKING
-- Stores core banking synchronization records with retry tracking.
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS NG_CORE_BANKING (
    core_record_id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    application_id         BIGINT         NOT NULL,
    application_number     VARCHAR(30)    NULL,
    customer_id            BIGINT         NOT NULL,
    customer_name          VARCHAR(100)   NULL,
    mobile_number          VARCHAR(15)    NULL,
    disbursement_id        BIGINT         NULL,
    disbursement_reference VARCHAR(50)    NULL,
    disbursed_amount       DECIMAL(15, 2) NULL,
    disbursed_date         TIMESTAMP      NULL,
    loan_account_number    VARCHAR(30)    NOT NULL,
    sanctioned_amount      DECIMAL(15, 2) NOT NULL,
    interest_rate          DECIMAL(5, 2)  NOT NULL,
    tenure_months          INT            NOT NULL,
    emi_amount             DECIMAL(15, 2) NOT NULL,
    account_status         VARCHAR(20)    NOT NULL DEFAULT 'ACTIVE',
    push_status            VARCHAR(20)    NOT NULL DEFAULT 'SUCCESS',
    retry_count            INT            NOT NULL DEFAULT 0,
    last_attempt_at        TIMESTAMP      NULL,
    synced_at              TIMESTAMP      NULL DEFAULT CURRENT_TIMESTAMP,
    error_message          TEXT           NULL,

    CONSTRAINT uq_core_application UNIQUE (application_id),
    CONSTRAINT uq_core_loan_account UNIQUE (loan_account_number),
    CONSTRAINT fk_core_application FOREIGN KEY (application_id)
        REFERENCES LOAN_APPLICATION (application_id)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    CONSTRAINT fk_core_customer FOREIGN KEY (customer_id)
        REFERENCES CUSTOMER (customer_id)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    CONSTRAINT fk_core_disbursement FOREIGN KEY (disbursement_id)
        REFERENCES DISBURSEMENT (disbursement_id)
        ON DELETE RESTRICT
        ON UPDATE CASCADE
);

CREATE INDEX idx_core_customer_id ON NG_CORE_BANKING (customer_id);
CREATE INDEX idx_core_push_status ON NG_CORE_BANKING (push_status);
