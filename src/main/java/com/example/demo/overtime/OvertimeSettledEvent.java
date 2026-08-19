package com.example.demo.overtime;

import lombok.Getter;

import java.math.BigDecimal;

/**
 * LF-204: Domain event published after OT settlement DB write.
 * The listener fires AFTER_COMMIT, so SMS is only sent if the transaction
 * actually committed — no partial settlements, no premature notifications.
 */
@Getter
public class OvertimeSettledEvent {
    private final Long workerId;
    private final String workerName;
    private final String workerPhone;
    private final String yearMonth;
    private final BigDecimal totalOvertimePay;
    private final int entriesSettled;

    public OvertimeSettledEvent(Long workerId, String workerName, String workerPhone,
                                 String yearMonth, BigDecimal totalOvertimePay, int entriesSettled) {
        this.workerId = workerId;
        this.workerName = workerName;
        this.workerPhone = workerPhone;
        this.yearMonth = yearMonth;
        this.totalOvertimePay = totalOvertimePay;
        this.entriesSettled = entriesSettled;
    }
}
