package com.example.demo.overtime;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

@Repository
public interface OvertimeRepository extends JpaRepository<OvertimeEntry, Long> {

    /**
     * Sum total overtime hours for a worker in a given month.
     * Used to enforce the 60-hour monthly cap before creating a new OT entry.
     */
    @Query("SELECT COALESCE(SUM(o.overtimeHours), 0) FROM OvertimeEntry o " +
           "WHERE o.worker.id = :workerId AND o.yearMonth = :yearMonth")
    BigDecimal sumOvertimeHoursByWorkerAndMonth(
            @Param("workerId") Long workerId,
            @Param("yearMonth") String yearMonth);

    /**
     * All PENDING entries for a worker in a given month — for settlement.
     */
    @Query("SELECT o FROM OvertimeEntry o JOIN FETCH o.worker JOIN FETCH o.attendanceLog " +
           "WHERE o.worker.id = :workerId AND o.yearMonth = :yearMonth " +
           "AND o.settlementStatus = 'PENDING'")
    List<OvertimeEntry> findPendingByWorkerAndMonth(
            @Param("workerId") Long workerId,
            @Param("yearMonth") String yearMonth);

    /**
     * All entries for monthly summary (both PENDING and SETTLED).
     */
    @Query("SELECT o FROM OvertimeEntry o JOIN FETCH o.attendanceLog " +
           "WHERE o.worker.id = :workerId AND o.yearMonth = :yearMonth")
    List<OvertimeEntry> findByWorkerAndMonth(
            @Param("workerId") Long workerId,
            @Param("yearMonth") String yearMonth);

    /**
     * Idempotency check — has this month already been settled?
     * LF-204: calling settle twice must return 409 on second attempt.
     */
    boolean existsByWorkerIdAndYearMonthAndSettlementStatus(
            Long workerId, String yearMonth, SettlementStatus status);
}
