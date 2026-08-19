package com.example.demo.exception;

import org.springframework.http.HttpStatus;

/**
 * Overtime can only be settled for completed months. Settling the current
 * (or a future) month is rejected because more entries can still be added to it.
 */
public class CannotSettleCurrentMonthException extends ApiException {
    public CannotSettleCurrentMonthException(String yearMonth) {
        super(HttpStatus.BAD_REQUEST, "CURRENT_MONTH_NOT_SETTLEABLE",
                "Cannot settle " + yearMonth + ": only completed (past) months can be settled.");
    }
}
