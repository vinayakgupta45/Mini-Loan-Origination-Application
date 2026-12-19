# Test Cases — Mini Loan Origination Application (Part 1 & Part 2)

## Automated Test Suite

| Test Class | Scope | Test Cases Covered |
|---|---|---|
| `FinancialCalculatorTest` | `BigDecimal` EMI & FOIR | 1. Education loan EMI (`300,000 @ 10% for 60m = 6374.11`)<br>2. Personal loan EMI (`200,000 @ 12% for 36m = 6642.86`)<br>3. FOIR formula (`27.91%`)<br>4. Invalid EMI inputs (`0` principal, `0` tenure)<br>5. Zero income FOIR guard |
| `EligibilityServiceTest` | Eligibility Rules | 1. Valid `PERSONAL` application passes<br>2. Age boundary checks (`21` and `60` pass; `20` and `61` fail)<br>3. Collects all 5 failed rules simultaneously |
| `Part2IntegrationTest` | Live MySQL Part 2 End-to-End | 1. **Reviewer Approval & Rejection:** Missing rejection reason fails; `UNDER_REVIEW -> APPROVED` & `UNDER_REVIEW -> REJECTED` save `reviewer_code`, `reviewed_date`, `decision_reason`, and `APPLICATION_HISTORY`; invalid transitions from `APPROVED` fail.<br>2. **Disbursement & Rollback:** Disbursing `UNDER_REVIEW` fails; mid-transaction error rolls back `DISBURSEMENT` and preserves `APPROVED`; full amount disbursed (`APPROVED -> DISBURSED`) with unique `DISB-*` ref; duplicate disbursement prevented; TXT application form generated.<br>3. **Overdue Review Utility:** Backdated (>2 days) `UNDER_REVIEW` app raises `REVIEW_OVERDUE` alert; fresh app does not; CSV exported with `OverdueFlag` (`YES`/`NO`); repeated utility runs do not create duplicate alerts; `UTILITY_RUN` logged.<br>4. **Core Banking Data Push & Reports:** Failed attempt records `FAILED` in `NG_CORE_BANKING` (`retry_count=1`) and keeps status `DISBURSED`; retry updates existing row (`SUCCESS`, `retry_count=2`, no duplicate) and moves status to `EXIT`; subsequent runs skip already-`EXIT` records; all 6 SQL reports execute cleanly. |
| `WebLayerIntegrationTest` | Spring Boot MockMvc + Thymeleaf Web UI | 1. **Dashboard (`/`)**: Renders statistics and recent applications.<br>2. **Customers (`/customers`)**: Rejects invalid mobile (`12345`), registers customer in MySQL, searches by mobile.<br>3. **Applications (`/applications/new`, `/applications`, `/applications/{id}`)**: Creates `DRAFT`, filters by status, edits `DRAFT` financial details, submits `DRAFT` (verifies EMI `6642.86` and locks editing), downloads TXT form.<br>4. **Reviewer (`/reviewer`)**: Rejects empty rejection reason, approves to `APPROVED`.<br>5. **Disbursement (`/disbursements`)**: Disburses full amount (`APPROVED -> DISBURSED`).<br>6. **Utilities (`/utilities`)**: Runs Overdue Utility + downloads CSV (`OverdueFlag`), runs Core Banking Push (`DISBURSED -> EXIT`).<br>7. **SQL Reports (`/reports`)**: Loads all 6 report views (including Daily/Monthly/Quarterly disbursements). |

---

## Manual Console Verification Checklist

1. **Reviewer Approval/Rejection (Option 8):**
   - View `UNDER_REVIEW` list.
   - Try rejecting without a reason -> blocked.
   - Approve an `UNDER_REVIEW` application -> status becomes `APPROVED`, `reviewer_code` and `decision_reason` saved, history updated.
   - Try reviewing the same `APPROVED` application again -> blocked (`UNDER_REVIEW` only).
2. **Disburse Approved Loan (Option 9):**
   - Select an `APPROVED` application, enter beneficiary account and IFSC -> full approved amount disbursed, unique `DISB-...` reference generated, status becomes `DISBURSED`.
   - Try disbursing the same application again -> not eligible (`DISBURSED`, not `APPROVED`) and duplicate disbursement prevented.
3. **Generate Application Form (Option 10):**
   - Enter application ID -> writes `generated-forms/ApplicationForm_<APP_NO>.txt` containing customer details, loan terms, EMI, rate, approval details, and disbursement details.
4. **Run Overdue Utility (Option 11):**
   - Executes overdue check (>2 calendar days in `UNDER_REVIEW`), raises `REVIEW_OVERDUE` alerts once per overdue application, exports `exports/pending_reviews_<timestamp>.csv` with `OverdueFlag`, and logs `UTILITY_RUN`.
5. **Run Core Banking Data Push (Option 12):**
   - Pushes `DISBURSED` records (customer + disbursement info) into `NG_CORE_BANKING` and moves pushed applications to `EXIT`.
6. **View SQL Reports (Option 13):**
   - Run all 6 reports (Application Register, Product Pipeline, Daily/Monthly/Quarterly Disbursements, Overdue Reviews, Customers Without Disbursement, Repeat Applicants).
