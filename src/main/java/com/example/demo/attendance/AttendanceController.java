package com.example.demo.attendance;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/attendance")
@RequiredArgsConstructor
public class AttendanceController {

    private final AttendanceService attendanceService;

    @PostMapping("/clock-in")
    public ResponseEntity<AttendanceLog> clockIn(@Valid @RequestBody ClockInRequest request) {
        AttendanceLog log = attendanceService.clockIn(request.getWorkerId(), request.getSiteId());
        return ResponseEntity.status(HttpStatus.CREATED).body(log);
    }

    @PostMapping("/clock-out")
    public ResponseEntity<AttendanceLog> clockOut(@Valid @RequestBody ClockOutRequest request) {
        return ResponseEntity.ok(attendanceService.clockOut(request.getWorkerId()));
    }

    /** Currently clocked-in workers, served from Redis (empty list if Redis is down). */
    @GetMapping("/active")
    public List<ActiveWorkerDTO> getActiveWorkers() {
        return attendanceService.getActiveWorkers();
    }

    /**
     * Attendance history for a worker, optionally filtered by a from/to date range.
     * GET /api/attendance/log?workerId=1&from=2024-01-01&to=2024-01-31&page=0&size=20
     * With no params it returns the first page of all records.
     */
    @GetMapping("/log")
    public Page<AttendanceLog> getLog(
            @RequestParam(required = false) Long workerId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @PageableDefault(size = 20, sort = "clockIn", direction = Sort.Direction.DESC) Pageable pageable) {
        return attendanceService.getLog(workerId, from, to, pageable);
    }

    /** Convenience path-variable variant of the worker history. */
    @GetMapping("/history/{workerId}")
    public Page<AttendanceLog> getWorkerHistory(
            @PathVariable Long workerId,
            @PageableDefault(size = 20, sort = "clockIn", direction = Sort.Direction.DESC) Pageable pageable) {
        return attendanceService.getWorkerHistory(workerId, pageable);
    }
}
