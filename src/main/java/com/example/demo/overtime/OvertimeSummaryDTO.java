package com.example.demo.overtime;

import lombok.AllArgsConstructor;
import lombok.Data;
import java.math.BigDecimal;

@Data
@AllArgsConstructor
public class OvertimeSummaryDTO {
    private Long workerId;
    private String yearMonth;
    private BigDecimal totalOvertimeHours;
    private BigDecimal totalOvertimePay;
    private int totalEntries;
    private int pendingEntries;
    private double hoursRemainingUnderCap;
}
