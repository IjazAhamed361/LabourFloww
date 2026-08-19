package com.example.demo.overtime;

import com.example.demo.config.MinWageApiClient;
import com.example.demo.exception.CannotSettleCurrentMonthException;
import com.example.demo.exception.OvertimeAlreadySettledException;
import com.example.demo.exception.WorkerNotFoundException;
import com.example.demo.worker.WorkerRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class OvertimeService {

    private final OvertimeRepository overtimeRepository;
    private final WorkerRepository workerRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final MinWageApiClient minWageApiClient;

    /**
     * Monthly OT summary. The external min-wage call (LF-205) happens here, before any DB access,
     * so a slow upstream never pins a pooled connection. The read itself is a single JOIN FETCH
     * query with no lazy access, so it doesn't need its own transaction.
     */
    public OvertimeSummaryDTO getMonthlySummary(Long workerId, String yearMonth) {
        if (!workerRepository.existsById(workerId)) {
            throw new WorkerNotFoundException(workerId);
        }

        BigDecimal currentMinWageRate = minWageApiClient.fetchCurrentDailyMinWage();
        return buildSummary(workerId, yearMonth, currentMinWageRate);
    }

    private OvertimeSummaryDTO buildSummary(Long workerId, String yearMonth, BigDecimal minWageRate) {
        List<OvertimeEntry> entries = overtimeRepository
                .findByWorkerAndMonth(workerId, yearMonth);

        BigDecimal totalHours = entries.stream()
                .map(OvertimeEntry::getOvertimeHours)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalPay = entries.stream()
                .map(OvertimeEntry::getOvertimePay)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        long pendingCount = entries.stream()
                .filter(e -> e.getSettlementStatus() == SettlementStatus.PENDING)
                .count();

        // minWageRate used here for compliance check — OT pay must be >= min wage equivalent
        boolean compliant = totalPay.compareTo(minWageRate) >= 0 || totalHours.compareTo(BigDecimal.ZERO) == 0;
        if (!compliant) {
            log.warn("Worker {} OT pay {} for {} may be below minimum wage threshold {}",
                    workerId, totalPay, yearMonth, minWageRate);
        }

        return new OvertimeSummaryDTO(
                workerId, yearMonth, totalHours, totalPay,
                entries.size(), (int) pendingCount,
                60.0 - totalHours.doubleValue()
        );
    }

    /**
     * Settle every PENDING overtime entry for a worker in one month, atomically (LF-204).
     *
     * @Transactional sits on this public method (the one the controller calls directly) so
     * the AOP proxy actually applies — a private/self-invoked method would silently skip it.
     * The settled event is published inside the transaction but its listener fires AFTER_COMMIT,
     * so the SMS only goes out once the rows are committed. All-or-nothing: if any row fails,
     * the whole batch rolls back and no notification is sent.
     */
    @Transactional
    public SettlementResponseDTO settleMonthlyOvertime(Long workerId, String yearMonth) {
        var worker = workerRepository.findById(workerId)
                .orElseThrow(() -> new WorkerNotFoundException(workerId));

        // Only completed months can be settled — the current/future month can still grow.
        if (!YearMonth.parse(yearMonth).isBefore(YearMonth.now())) {
            throw new CannotSettleCurrentMonthException(yearMonth);
        }

        // Already settled → 409, so a retry can't double-pay.
        boolean alreadySettled = overtimeRepository
                .existsByWorkerIdAndYearMonthAndSettlementStatus(
                        workerId, yearMonth, SettlementStatus.SETTLED);
        if (alreadySettled) {
            throw new OvertimeAlreadySettledException(workerId, yearMonth);
        }

        List<OvertimeEntry> pendingEntries = overtimeRepository
                .findPendingByWorkerAndMonth(workerId, yearMonth);

        if (pendingEntries.isEmpty()) {
            throw new IllegalArgumentException(
                    "No pending overtime entries found for worker " + workerId +
                    " in month " + yearMonth);
        }

        BigDecimal totalPay = BigDecimal.ZERO;
        for (OvertimeEntry entry : pendingEntries) {
            entry.setSettlementStatus(SettlementStatus.SETTLED);
            entry.setSettledAt(java.time.LocalDateTime.now());
            totalPay = totalPay.add(entry.getOvertimePay());
        }

        // Batch save — one SQL update per entry, not per loop iteration
        overtimeRepository.saveAll(pendingEntries);

        log.info("Settled {} OT entries for worker {} in {}. Total: {}",
                pendingEntries.size(), workerId, yearMonth, totalPay);

        // Publish event — listener fires AFTER_COMMIT (LF-204 key fix)
        eventPublisher.publishEvent(new OvertimeSettledEvent(
                workerId, worker.getName(), worker.getPhone(),
                yearMonth, totalPay, pendingEntries.size()));

        return new SettlementResponseDTO(workerId, yearMonth, totalPay, pendingEntries.size());
    }
}
