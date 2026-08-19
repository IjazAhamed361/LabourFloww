package com.example.demo.worker;

import lombok.*;
import javax.persistence.*;
import javax.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@ToString
@Getter
@Setter
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "worker", indexes = {
        @Index(name = "idx_worker_phone", columnList = "phone", unique = true)
})
public class Worker {

    @Id
    @SequenceGenerator(name = "worker_seq", sequenceName = "worker_seq", allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "worker_seq")
    @EqualsAndHashCode.Include
    private Long id;

    @NotBlank(message = "Worker name is required")
    @Column(nullable = false)
    private String name;

    @NotBlank(message = "Phone number is required")
    @Pattern(regexp = "^[6-9]\\d{9}$", message = "Invalid Indian mobile number")
    @Column(nullable = false, unique = true)
    private String phone;

    @NotNull(message = "Daily wage rate is required")
    @DecimalMin(value = "0.01", message = "Daily wage rate must be positive")
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal dailyWageRate;

    @NotNull(message = "Designation is required")
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Designation designation;

    @Column(nullable = false)
    private Boolean active = true;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Worker(String name, String phone, BigDecimal dailyWageRate, Designation designation) {
        this.name = name;
        this.phone = phone;
        this.dailyWageRate = dailyWageRate;
        this.designation = designation;
    }
}
