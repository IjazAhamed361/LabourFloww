package com.example.demo.attendance;

import com.example.demo.exception.WorkerAlreadyClockedInException;
import com.example.demo.exception.WorkerNotClockedInException;
import com.example.demo.overtime.OvertimeRepository;
import com.example.demo.site.Site;
import com.example.demo.site.SiteRepository;
import com.example.demo.worker.Designation;
import com.example.demo.worker.Worker;
import com.example.demo.worker.WorkerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.BDDMockito.*;

@ExtendWith(MockitoExtension.class)
class AttendanceServiceTest {

    @Mock private WorkerRepository workerRepository;
    @Mock private SiteRepository siteRepository;
    @Mock private AttendanceRepository attendanceRepository;
    @Mock private OvertimeRepository overtimeRepository;
    @Mock private ActiveWorkerCache activeWorkerCache;

    @InjectMocks
    private AttendanceService attendanceService;

    private Worker worker;
    private Site site;

    @BeforeEach
    void setUp() {
        worker = new Worker("Raju Kumar", "9876543210", new BigDecimal("800.00"), Designation.MASON);
        worker.setId(1L);

        site = new Site("Site A", "Mumbai", "Supervisor A");
        site.setId(1L);
    }

    // ── Clock In ────────────────────────────────────────────────────────────────

    @Test
    void clockIn_success_savesAttendanceAndCachesWorker() {
        given(workerRepository.findById(1L)).willReturn(Optional.of(worker));
        given(siteRepository.findById(1L)).willReturn(Optional.of(site));
        given(activeWorkerCache.isActive(1L)).willReturn(false);
        given(attendanceRepository.existsByWorkerIdAndClockOutIsNull(1L)).willReturn(false);
        given(attendanceRepository.save(any())).willAnswer(inv -> inv.getArgument(0));

        AttendanceLog result = attendanceService.clockIn(1L, 1L);

        assertThat(result.getWorker()).isEqualTo(worker);
        assertThat(result.getClockIn()).isNotNull();
        then(attendanceRepository).should().save(any(AttendanceLog.class));
        then(activeWorkerCache).should().add(any(ActiveWorkerDTO.class));
    }

    @Test
    void clockIn_alreadyActiveInCache_throwsConflict() {
        given(workerRepository.findById(1L)).willReturn(Optional.of(worker));
        given(siteRepository.findById(1L)).willReturn(Optional.of(site));
        given(activeWorkerCache.isActive(1L)).willReturn(true);
        given(attendanceRepository.findOpenSessionByWorkerId(1L))
                .willReturn(Optional.of(new AttendanceLog(worker, site, LocalDateTime.now())));

        assertThatThrownBy(() -> attendanceService.clockIn(1L, 1L))
                .isInstanceOf(WorkerAlreadyClockedInException.class)
                .hasMessageContaining("Site A");

        then(attendanceRepository).should(never()).save(any());
        then(activeWorkerCache).should(never()).add(any());
    }

    @Test
    void clockIn_inactiveWorker_rejected() {
        worker.setActive(false);
        given(workerRepository.findById(1L)).willReturn(Optional.of(worker));

        assertThatThrownBy(() -> attendanceService.clockIn(1L, 1L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("inactive");
    }

    // ── Clock Out ───────────────────────────────────────────────────────────────

    @Test
    void clockOut_under8Hours_noOvertime() {
        AttendanceLog open = new AttendanceLog(worker, site, LocalDateTime.now().minusHours(6));
        open.setId(1L);
        given(attendanceRepository.findOpenSessionByWorkerId(1L)).willReturn(Optional.of(open));
        given(attendanceRepository.save(any())).willAnswer(inv -> inv.getArgument(0));

        AttendanceLog result = attendanceService.clockOut(1L);

        assertThat(result.getClockOut()).isNotNull();
        assertThat(result.getOvertimeHours()).isNull();
        assertThat(result.isFlagged()).isFalse();
        assertThat(result.getOvertimeEntry()).isNull();
        then(activeWorkerCache).should().remove(1L);
    }

    @Test
    void clockOut_3HoursOvertime_appliesTieredRates() {
        // 11h shift = 3h OT. Daily ₹800 -> hourly ₹100. (2 × 100 × 1.5) + (1 × 100 × 2.0) = 500.
        AttendanceLog open = new AttendanceLog(worker, site, LocalDateTime.now().minusHours(11));
        open.setId(1L);
        given(attendanceRepository.findOpenSessionByWorkerId(1L)).willReturn(Optional.of(open));
        given(overtimeRepository.sumOvertimeHoursByWorkerAndMonth(eq(1L), any())).willReturn(BigDecimal.ZERO);
        given(attendanceRepository.save(any())).willAnswer(inv -> inv.getArgument(0));

        AttendanceLog result = attendanceService.clockOut(1L);

        assertThat(result.getOvertimeHours()).isEqualByComparingTo("3.00");
        assertThat(result.getOvertimeEntry()).isNotNull();
        assertThat(result.getOvertimeEntry().getOvertimePay()).isEqualByComparingTo("500.00");
    }

    @Test
    void clockOut_over16Hours_setsFlagged() {
        AttendanceLog open = new AttendanceLog(worker, site, LocalDateTime.now().minusHours(17));
        open.setId(1L);
        given(attendanceRepository.findOpenSessionByWorkerId(1L)).willReturn(Optional.of(open));
        given(overtimeRepository.sumOvertimeHoursByWorkerAndMonth(eq(1L), any())).willReturn(BigDecimal.ZERO);
        given(attendanceRepository.save(any())).willAnswer(inv -> inv.getArgument(0));

        AttendanceLog result = attendanceService.clockOut(1L);

        assertThat(result.isFlagged()).isTrue();
    }

    @Test
    void clockOut_monthlyCapAlreadyReached_noOvertimeEntry() {
        AttendanceLog open = new AttendanceLog(worker, site, LocalDateTime.now().minusHours(10)); // 2h OT
        open.setId(1L);
        given(attendanceRepository.findOpenSessionByWorkerId(1L)).willReturn(Optional.of(open));
        given(overtimeRepository.sumOvertimeHoursByWorkerAndMonth(eq(1L), any()))
                .willReturn(new BigDecimal("60.00"));
        given(attendanceRepository.save(any())).willAnswer(inv -> inv.getArgument(0));

        AttendanceLog result = attendanceService.clockOut(1L);

        assertThat(result.getOvertimeEntry()).isNull();
        assertThat(result.getOvertimeHours()).isNull();
    }

    @Test
    void clockOut_partialCapRemaining_clampsOvertime() {
        // 3h OT available but only 1h left under the 60h cap.
        AttendanceLog open = new AttendanceLog(worker, site, LocalDateTime.now().minusHours(11));
        open.setId(1L);
        given(attendanceRepository.findOpenSessionByWorkerId(1L)).willReturn(Optional.of(open));
        given(overtimeRepository.sumOvertimeHoursByWorkerAndMonth(eq(1L), any()))
                .willReturn(new BigDecimal("59.00"));
        given(attendanceRepository.save(any())).willAnswer(inv -> inv.getArgument(0));

        AttendanceLog result = attendanceService.clockOut(1L);

        assertThat(result.getOvertimeEntry().getOvertimeHours()).isEqualByComparingTo("1.00");
        assertThat(result.getOvertimeEntry().getOvertimePay()).isEqualByComparingTo("150.00"); // 1 × 100 × 1.5
    }

    @Test
    void clockOut_noOpenSession_throwsNotClockedIn() {
        given(attendanceRepository.findOpenSessionByWorkerId(1L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> attendanceService.clockOut(1L))
                .isInstanceOf(WorkerNotClockedInException.class);
    }
}
