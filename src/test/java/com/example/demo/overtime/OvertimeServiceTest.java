package com.example.demo.overtime;

import com.example.demo.exception.CannotSettleCurrentMonthException;
import com.example.demo.exception.OvertimeAlreadySettledException;
import com.example.demo.exception.WorkerNotFoundException;
import com.example.demo.worker.Designation;
import com.example.demo.worker.Worker;
import com.example.demo.worker.WorkerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.BDDMockito.*;

@ExtendWith(MockitoExtension.class)
class OvertimeServiceTest {

    @Mock private OvertimeRepository overtimeRepository;
    @Mock private WorkerRepository workerRepository;
    @Mock private ApplicationEventPublisher eventPublisher;

    @InjectMocks private OvertimeService overtimeService;

    private Worker worker;

    @BeforeEach
    void setUp() {
        worker = new Worker("Raju Kumar", "9876543210",
                new BigDecimal("800.00"), Designation.MASON);
        worker.setId(1L);
    }

    @Test
    void settle_success_settlesAllPendingEntries() {
        given(workerRepository.findById(1L)).willReturn(Optional.of(worker));
        given(overtimeRepository.existsByWorkerIdAndYearMonthAndSettlementStatus(
                1L, "2024-01", SettlementStatus.SETTLED)).willReturn(false);

        OvertimeEntry entry1 = new OvertimeEntry();
        entry1.setOvertimeHours(new BigDecimal("2.00"));
        entry1.setOvertimePay(new BigDecimal("300.00"));
        entry1.setSettlementStatus(SettlementStatus.PENDING);

        OvertimeEntry entry2 = new OvertimeEntry();
        entry2.setOvertimeHours(new BigDecimal("3.00"));
        entry2.setOvertimePay(new BigDecimal("500.00"));
        entry2.setSettlementStatus(SettlementStatus.PENDING);

        given(overtimeRepository.findPendingByWorkerAndMonth(1L, "2024-01"))
                .willReturn(List.of(entry1, entry2));
        given(overtimeRepository.saveAll(any())).willAnswer(inv -> inv.getArgument(0));

        SettlementResponseDTO result = overtimeService.settleMonthlyOvertime(1L, "2024-01");

        assertThat(result.getEntriesSettled()).isEqualTo(2);
        assertThat(result.getTotalAmountSettled()).isEqualByComparingTo("800.00");
        assertThat(entry1.getSettlementStatus()).isEqualTo(SettlementStatus.SETTLED);
        assertThat(entry2.getSettlementStatus()).isEqualTo(SettlementStatus.SETTLED);

        // Verify event was published (SMS will fire after commit)
        ArgumentCaptor<OvertimeSettledEvent> eventCaptor =
                ArgumentCaptor.forClass(OvertimeSettledEvent.class);
        then(eventPublisher).should().publishEvent(eventCaptor.capture());
        assertThat(eventCaptor.getValue().getTotalOvertimePay())
                .isEqualByComparingTo("800.00");
        assertThat(eventCaptor.getValue().getEntriesSettled()).isEqualTo(2);
    }

    @Test
    void settle_alreadySettled_throws409() {
        given(workerRepository.findById(1L)).willReturn(Optional.of(worker));
        given(overtimeRepository.existsByWorkerIdAndYearMonthAndSettlementStatus(
                1L, "2024-01", SettlementStatus.SETTLED)).willReturn(true);

        assertThatThrownBy(() -> overtimeService.settleMonthlyOvertime(1L, "2024-01"))
                .isInstanceOf(OvertimeAlreadySettledException.class);

        then(overtimeRepository).should(never()).saveAll(any());
        then(eventPublisher).should(never()).publishEvent(any());
    }

    @Test
    void settle_noPendingEntries_throwsBadRequest() {
        given(workerRepository.findById(1L)).willReturn(Optional.of(worker));
        given(overtimeRepository.existsByWorkerIdAndYearMonthAndSettlementStatus(
                1L, "2024-01", SettlementStatus.SETTLED)).willReturn(false);
        given(overtimeRepository.findPendingByWorkerAndMonth(1L, "2024-01"))
                .willReturn(List.of());

        assertThatThrownBy(() -> overtimeService.settleMonthlyOvertime(1L, "2024-01"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("No pending overtime entries");
    }

    @Test
    void settle_workerNotFound_throws404() {
        given(workerRepository.findById(99L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> overtimeService.settleMonthlyOvertime(99L, "2024-01"))
                .isInstanceOf(WorkerNotFoundException.class);
    }

    @Test
    void settle_currentMonth_rejected() {
        String currentMonth = YearMonth.now().format(DateTimeFormatter.ofPattern("yyyy-MM"));
        given(workerRepository.findById(1L)).willReturn(Optional.of(worker));

        assertThatThrownBy(() -> overtimeService.settleMonthlyOvertime(1L, currentMonth))
                .isInstanceOf(CannotSettleCurrentMonthException.class);

        then(overtimeRepository).should(never()).saveAll(any());
        then(eventPublisher).should(never()).publishEvent(any());
    }
}
