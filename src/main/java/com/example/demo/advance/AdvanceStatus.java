package com.example.demo.advance;

public enum AdvanceStatus {
    PENDING,      // submitted, awaiting approval
    APPROVED,     // approved but not yet disbursed
    DISBURSED,    // money sent to worker
    FULLY_REPAID, // advance fully recovered via OT deductions
    REJECTED      // denied
}
