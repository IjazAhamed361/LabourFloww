package com.example.demo.attendance;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Redis DTO for active worker entries stored in the active_workers hash.
 * Serialized as JSON: value = { workerId, workerName, siteId, siteName, clockIn }
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ActiveWorkerDTO {
    private Long workerId;
    private String workerName;
    private Long siteId;
    private String siteName;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime clockIn;
}
