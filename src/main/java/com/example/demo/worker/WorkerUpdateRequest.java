package com.example.demo.worker;

import lombok.Data;
import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.math.BigDecimal;

/** Mutable profile fields for PUT /api/workers/{id}. */
@Data
public class WorkerUpdateRequest {

    @NotBlank(message = "name is required")
    private String name;

    @NotNull(message = "designation is required")
    private Designation designation;

    @NotNull(message = "dailyWageRate is required")
    @DecimalMin(value = "0.01", message = "dailyWageRate must be positive")
    private BigDecimal dailyWageRate;
}
