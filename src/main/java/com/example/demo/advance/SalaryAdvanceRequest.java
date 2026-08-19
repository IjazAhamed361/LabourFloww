package com.example.demo.advance;

import com.example.demo.worker.Worker;
import lombok.*;
import javax.persistence.*;
import javax.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * A worker's request to borrow against future wages. Eligibility (active worker, a single
 * outstanding advance, and a 50%-of-monthly-wage cap) is enforced in AdvanceService;
 * amountRepaid tracks recovery from overtime settlements.
 */
@ToString(exclude = "worker")
@Getter
@Setter
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "salary_advance_request", indexes = {
        @Index(name = "idx_advance_worker_status", columnList = "worker_id, status")
})
public class SalaryAdvanceRequest {

    @Id
    @SequenceGenerator(name = "advance_seq", sequenceName = "advance_seq", allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "advance_seq")
    @EqualsAndHashCode.Include
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "worker_id", nullable = false)
    private Worker worker;

    @NotNull(message = "Advance amount is required")
    @DecimalMin(value = "100.00", message = "Minimum advance is ₹100")
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal amount;

    @NotBlank(message = "Reason is required")
    @Column(nullable = false)
    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AdvanceStatus status = AdvanceStatus.PENDING;

    /** Amount repaid so far via OT settlement deductions */
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal amountRepaid = BigDecimal.ZERO;

    @Column(nullable = false, updatable = false)
    private LocalDateTime requestedAt = LocalDateTime.now();

    @Column
    private LocalDateTime disbursedAt;

    public SalaryAdvanceRequest(Worker worker, BigDecimal amount, String reason) {
        this.worker = worker;
        this.amount = amount;
        this.reason = reason;
    }

    public BigDecimal getOutstandingBalance() {
        return amount.subtract(amountRepaid);
    }
}
