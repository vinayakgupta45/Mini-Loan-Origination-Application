# Entity-Relationship Diagram & Status Lifecycle

## 1. Entity-Relationship Diagram (`mini_loan_db`)

```mermaid
erDiagram
    CUSTOMER ||--o{ LOAN_APPLICATION : "applies for"
    CUSTOMER ||--o{ NG_CORE_BANKING : "owns loan account"
    LOAN_APPLICATION ||--o{ APPLICATION_HISTORY : "logs transitions"
    LOAN_APPLICATION ||--o| DISBURSEMENT : "disbursed via"
    LOAN_APPLICATION ||--o{ SYSTEM_ALERTS : "triggers"
    LOAN_APPLICATION ||--o| NG_CORE_BANKING : "synced to"
    DISBURSEMENT ||--o| NG_CORE_BANKING : "referenced by"

    CUSTOMER {
        BIGINT customer_id PK
        VARCHAR customer_name
        DATE date_of_birth
        VARCHAR mobile_number UK
        TIMESTAMP created_at
    }

    LOAN_APPLICATION {
        BIGINT application_id PK
        VARCHAR application_number UK
        BIGINT customer_id FK
        VARCHAR product
        VARCHAR branch_code
        VARCHAR branch_name
        DECIMAL requested_amount
        INT tenure_months
        DECIMAL monthly_net_income
        DECIMAL existing_monthly_obligations
        DECIMAL annual_interest_rate
        DECIMAL proposed_emi
        DECIMAL foir_percentage
        VARCHAR eligibility_result
        TEXT eligibility_reasons
        VARCHAR application_status
        TIMESTAMP created_date
        TIMESTAMP submission_date
        VARCHAR reviewer_code
        VARCHAR reviewer_name
        TIMESTAMP reviewed_date
        TEXT decision_reason
    }

    APPLICATION_HISTORY {
        BIGINT history_id PK
        BIGINT application_id FK
        VARCHAR action
        VARCHAR old_status
        VARCHAR new_status
        TEXT remarks
        VARCHAR action_by
        TIMESTAMP action_date
    }

    DISBURSEMENT {
        BIGINT disbursement_id PK
        BIGINT application_id FK, UK
        VARCHAR disbursement_reference UK
        DECIMAL disbursed_amount
        VARCHAR account_number
        VARCHAR ifsc_code
        VARCHAR disbursement_status
        VARCHAR disbursed_by
        TIMESTAMP disbursed_date
        TEXT remarks
    }

    SYSTEM_ALERTS {
        BIGINT alert_id PK
        BIGINT application_id FK
        VARCHAR alert_type
        VARCHAR severity
        TEXT message
        BOOLEAN is_resolved
        TIMESTAMP created_at
        TIMESTAMP resolved_at
    }

    UTILITY_RUN {
        BIGINT run_id PK
        VARCHAR utility_name
        VARCHAR run_status
        INT records_processed
        INT records_succeeded
        INT records_failed
        VARCHAR output_file_path
        TIMESTAMP started_at
        TIMESTAMP completed_at
        TEXT summary
        TEXT error_message
    }

    NG_CORE_BANKING {
        BIGINT core_record_id PK
        BIGINT application_id FK, UK
        VARCHAR application_number
        BIGINT customer_id FK
        VARCHAR customer_name
        VARCHAR mobile_number
        BIGINT disbursement_id FK
        VARCHAR disbursement_reference
        DECIMAL disbursed_amount
        TIMESTAMP disbursed_date
        VARCHAR loan_account_number UK
        DECIMAL sanctioned_amount
        DECIMAL interest_rate
        INT tenure_months
        DECIMAL emi_amount
        VARCHAR account_status
        VARCHAR push_status
        INT retry_count
        TIMESTAMP last_attempt_at
        TIMESTAMP synced_at
        TEXT error_message
    }
```

## 2. Canonical Loan Application Status Lifecycle

```mermaid
flowchart LR
    DRAFT -->|"Submit (Eligible)"| UNDER_REVIEW
    DRAFT -->|"Submit (Ineligible)"| REJECTED
    UNDER_REVIEW -->|"Credit Approval"| APPROVED
    UNDER_REVIEW -->|"Credit Rejection (Reason Mandatory)"| REJECTED
    APPROVED -->|"Disburse Full Amount"| DISBURSED
    DISBURSED -->|"Core Banking Data Push Success"| EXIT
```
