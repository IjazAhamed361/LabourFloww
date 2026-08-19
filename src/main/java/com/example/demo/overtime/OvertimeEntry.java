package com.example.demo.overtime;

import com.example.demo.attendance.AttendanceLog;
import com.example.demo.worker.Worker;
import lombok.*;
import javax.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Overtime record linked 1:1 to an AttendanceLog.
 *
 * settlementStatus lifecycle: PENDING → SETTLED
 * Once SETTLED, calling settle again must return 409 (idempotency).
 */
@ToString(exclude = {"attendanceLog", "worker"})
@Getter
@Setter
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "overtime_entry", indexes = {
        // For monthly summary and settlement queries
        @Index(name = "idx_ot_worker_month", columnList = "worker_id, year_month"),
        @Index(name = "idx_ot_status", columnList = "settlement_status")
})
public class OvertimeEntry {

    @Id
    @SequenceGenerator(name = "ot_seq", sequenceName = "ot_seq", allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "ot_seq")
    @EqualsAndHashCode.Include
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "attendance_log_id", nullable = false, unique = true)
    private AttendanceLog attendanceLog;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "worker_id", nullable = false)
    private Worker worker;

    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal overtimeHours;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal overtimePay;

    /**
     * "YYYY-MM" string for easy monthly grouping and settlement queries.
     * e.g., "2024-01"
     */
    @Column(name = "year_month", nullable = false, length = 7)
    private String yearMonth;

    @Enumerated(EnumType.STRING)
    @Column(name = "settlement_status", nullable = false)
    private SettlementStatus settlementStatus = SettlementStatus.PENDING;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column
    private LocalDateTime settledAt;

    public OvertimeEntry(AttendanceLog log, Worker worker,
                         BigDecimal overtimeHours, BigDecimal overtimePay, String yearMonth) {
        this.attendanceLog = log;
        this.worker = worker;
        this.overtimeHours = overtimeHours;
        this.overtimePay = overtimePay;
        this.yearMonth = yearMonth;
    }
}
