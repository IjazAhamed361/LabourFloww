package com.example.demo.attendance;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Every query that returns AttendanceLog to the API uses JOIN FETCH on worker and site so
 * they load in one query instead of N+1 (LF-203). Sorting is left to the Pageable, and each
 * paged query has a separate countQuery because Hibernate can't COUNT a JOIN FETCH.
 */
@Repository
public interface AttendanceRepository extends JpaRepository<AttendanceLog, Long> {

    /** The worker's currently open session (no clock-out yet), if any. */
    @Query("SELECT a FROM AttendanceLog a JOIN FETCH a.worker JOIN FETCH a.site " +
           "WHERE a.worker.id = :workerId AND a.clockOut IS NULL")
    Optional<AttendanceLog> findOpenSessionByWorkerId(@Param("workerId") Long workerId);

    boolean existsByWorkerIdAndClockOutIsNull(Long workerId);

    @Query(
        value = "SELECT a FROM AttendanceLog a JOIN FETCH a.worker JOIN FETCH a.site " +
                "WHERE a.worker.id = :workerId",
        countQuery = "SELECT COUNT(a) FROM AttendanceLog a WHERE a.worker.id = :workerId"
    )
    Page<AttendanceLog> findByWorkerId(@Param("workerId") Long workerId, Pageable pageable);

    @Query(
        value = "SELECT a FROM AttendanceLog a JOIN FETCH a.worker JOIN FETCH a.site " +
                "WHERE a.worker.id = :workerId AND a.clockIn >= :from AND a.clockIn < :to",
        countQuery = "SELECT COUNT(a) FROM AttendanceLog a " +
                "WHERE a.worker.id = :workerId AND a.clockIn >= :from AND a.clockIn < :to"
    )
    Page<AttendanceLog> findByWorkerIdAndClockInBetween(
            @Param("workerId") Long workerId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to,
            Pageable pageable);

    @Query(
        value = "SELECT a FROM AttendanceLog a JOIN FETCH a.worker JOIN FETCH a.site",
        countQuery = "SELECT COUNT(a) FROM AttendanceLog a"
    )
    Page<AttendanceLog> findAllWithDetails(Pageable pageable);
}
