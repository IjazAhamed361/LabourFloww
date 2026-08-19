package com.example.demo.advance;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.util.List;

@RestController
@RequestMapping("/api/advances")
@RequiredArgsConstructor
public class AdvanceController {

    private final AdvanceService advanceService;

    /**
     * Request a salary advance.
     * POST /api/advances/request
     * Body: { "workerId": 1, "amount": 2000.00, "reason": "Medical emergency" }
     *
     * Validates: worker active, no outstanding advance, amount <= 50% monthly wage.
     * Returns 400 if any eligibility check fails.
     */
    @PostMapping("/request")
    public ResponseEntity<SalaryAdvanceRequest> requestAdvance(
            @Valid @RequestBody AdvanceRequest request) {
        SalaryAdvanceRequest advance = advanceService.requestAdvance(
                request.getWorkerId(), request.getAmount(), request.getReason());
        return ResponseEntity.status(HttpStatus.CREATED).body(advance);
    }

    /**
     * Get all advances for a worker.
     * GET /api/advances/worker/{workerId}
     */
    @GetMapping("/worker/{workerId}")
    public List<SalaryAdvanceRequest> getWorkerAdvances(@PathVariable Long workerId) {
        return advanceService.getWorkerAdvances(workerId);
    }

    /**
     * Approve an advance (supervisor action).
     * POST /api/advances/{advanceId}/approve
     */
    @PostMapping("/{advanceId}/approve")
    public SalaryAdvanceRequest approveAdvance(@PathVariable Long advanceId) {
        return advanceService.approveAdvance(advanceId);
    }
}
