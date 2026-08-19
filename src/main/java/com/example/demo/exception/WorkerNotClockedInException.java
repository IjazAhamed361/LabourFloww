package com.example.demo.exception;

import org.springframework.http.HttpStatus;

public class WorkerNotClockedInException extends ApiException {
    public WorkerNotClockedInException(Long workerId) {
        super(HttpStatus.NOT_FOUND, "NOT_CLOCKED_IN",
                "Worker " + workerId + " has no open clock-in session to close.");
    }
}
