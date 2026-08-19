package com.example.demo.exception;

import org.springframework.http.HttpStatus;

public class WorkerNotFoundException extends ApiException {
    public WorkerNotFoundException(Long workerId) {
        super(HttpStatus.NOT_FOUND, "WORKER_NOT_FOUND",
                "Worker not found with id: " + workerId);
    }
}
