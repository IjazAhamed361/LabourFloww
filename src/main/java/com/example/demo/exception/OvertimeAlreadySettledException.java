package com.example.demo.exception;

import org.springframework.http.HttpStatus;

public class OvertimeAlreadySettledException extends ApiException {
    public OvertimeAlreadySettledException(Long workerId, String yearMonth) {
        super(HttpStatus.CONFLICT, "ALREADY_SETTLED",
                "Overtime for worker " + workerId + " in " + yearMonth + " is already settled.");
    }
}
