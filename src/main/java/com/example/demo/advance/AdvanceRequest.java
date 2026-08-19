package com.example.demo.advance;

import lombok.Data;
import javax.validation.constraints.*;
import java.math.BigDecimal;

@Data
public class AdvanceRequest {
    @NotNull(message = "workerId is required")
    private Long workerId;

    @NotNull(message = "amount is required")
    @DecimalMin(value = "100.00", message = "Minimum advance is ₹100")
    private BigDecimal amount;

    @NotBlank(message = "reason is required")
    private String reason;
}
