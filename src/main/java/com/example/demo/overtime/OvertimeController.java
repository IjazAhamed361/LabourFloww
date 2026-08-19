package com.example.demo.overtime;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/overtime")
@RequiredArgsConstructor
public class OvertimeController {

    private final OvertimeService overtimeService;

    /**
     * Monthly OT summary for a worker: total hours, payout, and settlement status.
     * GET /api/overtime/summary/{workerId}?month=2024-01
     */
    @GetMapping({"/summary/{workerId}", "/{workerId}/summary"})
    public OvertimeSummaryDTO getMonthlySummary(
            @PathVariable Long workerId,
            @RequestParam String month) {
        return overtimeService.getMonthlySummary(workerId, month);
    }

    /**
     * Settle all PENDING OT entries for a worker+month and return the total paid.
     * POST /api/overtime/settle/{workerId}?month=2024-01
     * Only past months are settleable; a second call returns 409; SMS fires after commit (LF-204).
     */
    @PostMapping({"/settle/{workerId}", "/{workerId}/settle"})
    public ResponseEntity<SettlementResponseDTO> settleOvertime(
            @PathVariable Long workerId,
            @RequestParam String month) {
        return ResponseEntity.ok(overtimeService.settleMonthlyOvertime(workerId, month));
    }
}
