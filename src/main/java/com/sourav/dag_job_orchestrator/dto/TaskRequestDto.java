package com.sourav.dag_job_orchestrator.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TaskRequestDto {

    @NotBlank(message = "Task key is required")
    private String taskKey;

    @NotBlank(message = "Task type is required (e.g. PRINT, SLEEP, FAIL_MOCK)")
    private String taskType;

    @Builder.Default
    private int maxRetries = 3;

    @Builder.Default
    private long timeoutSeconds = 10;

    @Builder.Default
    private List<String> dependencies = new ArrayList<>();
}