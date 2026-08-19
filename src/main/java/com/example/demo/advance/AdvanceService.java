package com.example.demo.advance;

import com.example.demo.exception.WorkerNotFoundException;
import com.example.demo.worker.Worker;
import com.example.demo.worker.WorkerRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdvanceService {

    // Worker cannot borrow more than 50% of estimated monthly wage (22 working days)
    private static final double ADVANCE_CAP_RATIO = 0.50;
    private static final int WORKING_DAYS_PER_MONTH = 22;

    private final AdvanceRepository advanceRepository;
    private final WorkerRepository workerRepository;

    /**
     * Request a salary advance.
     *
     * Eligibility rules (mirroring pre-disbursement validation in banking):
     * 1. Worker must be active
     * 2. No existing PENDING/APPROVED/DISBURSED advance (one at a time)
     * 3. Amount <= 50% of estimated monthly wage (dailyRate × 22 days × 0.5)
     */
    @Transactional
    public SalaryAdvanceRequest requestAdvance(Long workerId, BigDecimal amount, String reason) {
        Worker worker = workerRepository.findById(workerId)
                .orElseThrow(() -> new WorkerNotFoundException(workerId));

        if (!worker.getActive()) {
            throw new IllegalArgumentException("Inactive workers are not eligible for advances.");
        }

        // Eligibility gate: one outstanding advance at a time
        boolean hasOutstanding = advanceRepository.existsByWorkerIdAndStatusIn(
                workerId, List.of(AdvanceStatus.PENDING, AdvanceStatus.APPROVED, AdvanceStatus.DISBURSED));
        if (hasOutstanding) {
            throw new IllegalStateException(
                    "Worker " + workerId + " already has an outstanding advance. " +
                    "Repay existing advance before requesting a new one.");
        }

        // Amount cap: max 50% of estimated monthly wage
        BigDecimal monthlyWage = worker.getDailyWageRate()
                .multiply(BigDecimal.valueOf(WORKING_DAYS_PER_MONTH));
        BigDecimal maxAdvance = monthlyWage.multiply(BigDecimal.valueOf(ADVANCE_CAP_RATIO));

        if (amount.compareTo(maxAdvance) > 0) {
            throw new IllegalArgumentException(String.format(
                    "Advance amount ₹%.2f exceeds maximum allowed ₹%.2f (50%% of monthly wage ₹%.2f)",
                    amount, maxAdvance, monthlyWage));
        }

        SalaryAdvanceRequest advance = new SalaryAdvanceRequest(worker, amount, reason);
        SalaryAdvanceRequest saved = advanceRepository.save(advance);
        log.info("Advance request created: worker={}, amount={}, id={}", workerId, amount, saved.getId());
        return saved;
    }

    /**
     * Get all advance requests for a worker.
     */
    public List<SalaryAdvanceRequest> getWorkerAdvances(Long workerId) {
        if (!workerRepository.existsById(workerId)) {
            throw new WorkerNotFoundException(workerId);
        }
        return advanceRepository.findByWorkerIdOrderByRequestedAtDesc(workerId);
    }

    /**
     * Approve an advance (supervisor action).
     */
    @Transactional
    public SalaryAdvanceRequest approveAdvance(Long advanceId) {
        SalaryAdvanceRequest advance = advanceRepository.findById(advanceId)
                .orElseThrow(() -> new IllegalArgumentException("Advance not found: " + advanceId));

        if (advance.getStatus() != AdvanceStatus.PENDING) {
            throw new IllegalStateException("Only PENDING advances can be approved. Current: " + advance.getStatus());
        }

        advance.setStatus(AdvanceStatus.APPROVED);
        return advanceRepository.save(advance);
    }
}
