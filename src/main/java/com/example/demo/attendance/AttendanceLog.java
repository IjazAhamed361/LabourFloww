package com.example.demo.attendance;

import com.example.demo.site.Site;
import com.example.demo.worker.Worker;
import com.example.demo.overtime.OvertimeEntry;
import lombok.*;
import javax.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Core attendance record. Created on clock-in, updated on clock-out.
 *
 * Key design decisions:
 * - LAZY fetch on worker/site — always use JOIN FETCH in queries to avoid N+1 (LF-203)
 * - flagged = true when totalHours >= 16, set during clock-out
 * - overtimeHours stored here for quick OT calculations
 */
@ToString(exclude = {"worker", "site", "overtimeEntry"})
@Getter
@Setter
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "attendance_log", indexes = {
        // Composite index for history query: WHERE worker_id = ? ORDER BY clock_in DESC
        @Index(name = "idx_attendance_worker_clockin", columnList = "worker_id, clock_in"),
        // Partial index alternative — find open sessions (clock_out IS NULL)
        @Index(name = "idx_attendance_open_sessions", columnList = "worker_id, clock_out")
})
public class AttendanceLog {

    @Id
    @SequenceGenerator(name = "attendance_seq", sequenceName = "attendance_seq", allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "attendance_seq")
    @EqualsAndHashCode.Include
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "worker_id", nullable = false)
    private Worker worker;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "site_id", nullable = false)
    private Site site;

    @Column(name = "clock_in", nullable = false)
    private LocalDateTime clockIn;

    @Column(name = "clock_out")
    private LocalDateTime clockOut;

    /**
     * Total shift hours, computed on clock-out. Null until clocked out.
     */
    @Column(name = "total_hours", precision = 5, scale = 2)
    private BigDecimal totalHours;

    /**
     * OT hours in this shift (hours beyond 8h standard). Null if no OT.
     */
    @Column(name = "overtime_hours", precision = 5, scale = 2)
    private BigDecimal overtimeHours;

    /**
     * True when shift >= 16 hours — triggers supervisor alert.
     */
    @Column(nullable = false)
    private boolean flagged = false;

    @OneToOne(mappedBy = "attendanceLog", cascade = CascadeType.ALL, orphanRemoval = true)
    private OvertimeEntry overtimeEntry;

    public AttendanceLog(Worker worker, Site site, LocalDateTime clockIn) {
        this.worker = worker;
        this.site = site;
        this.clockIn = clockIn;
    }
}
