package com.example.demo.exception;

import org.springframework.http.HttpStatus;

public class WorkerAlreadyClockedInException extends ApiException {
    public WorkerAlreadyClockedInException(Long workerId, String siteName) {
        super(HttpStatus.CONFLICT, "DUPLICATE_CLOCK_IN",
                "Worker " + workerId + " is already clocked in at Site: " + siteName);
    }
}
