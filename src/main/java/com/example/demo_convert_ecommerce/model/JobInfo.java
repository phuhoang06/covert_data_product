package com.example.demo_convert_ecommerce.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class JobInfo {
    private String jobId;
    private String sourceUrl;
    private String status;
    private String targetStore;
    private Instant createdAt;
}
