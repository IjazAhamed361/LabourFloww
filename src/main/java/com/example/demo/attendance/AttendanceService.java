package com.example.demo.attendance;

import com.example.demo.exception.SiteNotFoundException;
import com.example.demo.exception.WorkerAlreadyClockedInException;
import com.example.demo.exception.WorkerNotClockedInException;
import com.example.demo.exception.WorkerNotFoundException;
import com.example.demo.overtime.OvertimeEntry;
import com.example.demo.overtime.OvertimeRepository;
import com.example.demo.site.Site;
import com.example.demo.site.SiteRepository;
import com.example.demo.worker.Worker;
import com.example.demo.worker.WorkerRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class AttendanceService {

    private static final double STANDARD_SHIFT_HOURS = 8.0;   // OT starts beyond this
    private static final double FLAG_THRESHOLD_HOURS = 16.0;  // shifts this long need review
    private static final double MONTHLY_OT_CAP = 60.0;        // OT hours capped per worker/month
    private static final double OT_TIER_BOUNDARY = 2.0;       // first 2 OT hours at 1.5x, rest at 2x

    private final WorkerRepository workerRepository;
    private final SiteRepository siteRepository;
    private final AttendanceRepository attendanceRepository;
    private final OvertimeRepository overtimeRepository;
    private final ActiveWorkerCache activeWorkerCache;

    @Transactional
    public AttendanceLog clockIn(Long workerId, Long siteId) {
        Worker worker = workerRepository.findById(workerId)
                .orElseThrow(() -> new WorkerNotFoundException(workerId));
        if (!Boolean.TRUE.equals(worker.getActive())) {
            throw new IllegalArgumentException("Worker " + workerId + " is inactive and cannot clock in.");
        }

        Site site = siteRepository.findById(siteId)
                .orElseThrow(() -> new SiteNotFoundException(siteId));
        if (!Boolean.TRUE.equals(site.getActive())) {
            throw new IllegalArgumentException("Site " + siteId + " is inactive.");
        }

        // Redis is the fast path; the DB open-session check is the source of truth.
        if (activeWorkerCache.isActive(workerId)
                || attendanceRepository.existsByWorkerIdAndClockOutIsNull(workerId)) {
            String openSite = attendanceRepository.findOpenSessionByWorkerId(workerId)
                    .map(a -> a.getSite().getName()).orElse(site.getName());
            throw new WorkerAlreadyClockedInException(workerId, openSite);
        }

        LocalDateTime now = LocalDateTime.now();
        AttendanceLog saved = attendanceRepository.save(new AttendanceLog(worker, site, now));

        activeWorkerCache.add(new ActiveWorkerDTO(
                workerId, worker.getName(), siteId, site.getName(), now));
        return saved;
    }

    @Transactional
    public AttendanceLog clockOut(Long workerId) {
        AttendanceLog attendance = attendanceRepository.findOpenSessionByWorkerId(workerId)
                .orElseThrow(() -> new WorkerNotClockedInException(workerId));

        LocalDateTime now = LocalDateTime.now();
        attendance.setClockOut(now);

        double totalHours = ChronoUnit.MINUTES.between(attendance.getClockIn(), now) / 60.0;
        attendance.setTotalHours(BigDecimal.valueOf(totalHours).setScale(2, RoundingMode.HALF_UP));

        if (totalHours >= FLAG_THRESHOLD_HOURS) {
            attendance.setFlagged(true);
            log.warn("Flagged worker {} for a {}-hour shift at site {} — supervisor review required.",
                    workerId, String.format("%.1f", totalHours), attendance.getSite().getName());
        }

        if (totalHours > STANDARD_SHIFT_HOURS) {
            recordOvertime(attendance, workerId, totalHours);
        }

        AttendanceLog saved = attendanceRepository.save(attendance);
        activeWorkerCache.remove(workerId);
        return saved;
    }

    /** Creates the OT entry for a shift, applying the 60h monthly cap before tiered pay. */
    private void recordOvertime(AttendanceLog attendance, Long workerId, double totalHours) {
        double rawOtHours = totalHours - STANDARD_SHIFT_HOURS;
        String yearMonth = YearMonth.from(attendance.getClockIn())
                .format(DateTimeFormatter.ofPattern("yyyy-MM"));

        double usedThisMonth = overtimeRepository
                .sumOvertimeHoursByWorkerAndMonth(workerId, yearMonth).doubleValue();
        double remaining = MONTHLY_OT_CAP - usedThisMonth;

        if (remaining <= 0) {
            log.info("Worker {} already at the {}h OT cap for {}. No OT entry created.",
                    workerId, MONTHLY_OT_CAP, yearMonth);
            return;
        }

        // Clamp to whatever is left under the cap (records attendance, caps the OT entry).
        double effectiveOtHours = Math.min(rawOtHours, remaining);
        BigDecimal otHours = BigDecimal.valueOf(effectiveOtHours).setScale(2, RoundingMode.HALF_UP);
        attendance.setOvertimeHours(otHours);

        BigDecimal otPay = calculateOvertimePay(otHours, attendance.getWorker().getDailyWageRate());
        attendance.setOvertimeEntry(new OvertimeEntry(
                attendance, attendance.getWorker(), otHours, otPay, yearMonth));

        log.info("OT for worker {}: {}h = {} (month {})", workerId, otHours, otPay, yearMonth);
    }

    /** Active workers come straight from Redis — never the DB. Empty if Redis is down. */
    public List<ActiveWorkerDTO> getActiveWorkers() {
        return activeWorkerCache.findAll();
    }

    public Page<AttendanceLog> getWorkerHistory(Long workerId, Pageable pageable) {
        if (!workerRepository.existsById(workerId)) {
            throw new WorkerNotFoundException(workerId);
        }
        return attendanceRepository.findByWorkerId(workerId, pageable);
    }

    /**
     * Attendance log with optional workerId and from/to date filtering (LF-203).
     * With no parameters it returns the first page of everything; all variants use
     * JOIN FETCH so worker/site load in one query (no N+1).
     */
    public Page<AttendanceLog> getLog(Long workerId, LocalDate from, LocalDate to, Pageable pageable) {
        if (workerId == null) {
            return attendanceRepository.findAllWithDetails(pageable);
        }
        if (!workerRepository.existsById(workerId)) {
            throw new WorkerNotFoundException(workerId);
        }
        if (from == null && to == null) {
            return attendanceRepository.findByWorkerId(workerId, pageable);
        }
        LocalDateTime fromTs = (from != null) ? from.atStartOfDay() : LocalDate.of(1970, 1, 1).atStartOfDay();
        LocalDateTime toTs = (to != null) ? to.plusDays(1).atStartOfDay() : LocalDate.now().plusYears(100).atStartOfDay();
        return attendanceRepository.findByWorkerIdAndClockInBetween(workerId, fromTs, toTs, pageable);
    }

    /**
     * Hourly rate = dailyWageRate / 8. First 2 OT hours pay 1.5x, anything beyond pays 2x.
     */
    private BigDecimal calculateOvertimePay(BigDecimal overtimeHours, BigDecimal dailyWageRate) {
        BigDecimal hourlyRate = dailyWageRate.divide(BigDecimal.valueOf(8), 4, RoundingMode.HALF_UP);
        double hours = overtimeHours.doubleValue();

        double tier1Hours = Math.min(hours, OT_TIER_BOUNDARY);
        BigDecimal pay = hourlyRate.multiply(BigDecimal.valueOf(tier1Hours)).multiply(new BigDecimal("1.5"));

        if (hours > OT_TIER_BOUNDARY) {
            double tier2Hours = hours - OT_TIER_BOUNDARY;
            pay = pay.add(hourlyRate.multiply(BigDecimal.valueOf(tier2Hours)).multiply(new BigDecimal("2.0")));
        }
        return pay.setScale(2, RoundingMode.HALF_UP);
    }
}
