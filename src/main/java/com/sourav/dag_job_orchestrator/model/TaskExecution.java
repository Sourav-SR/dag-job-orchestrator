package com.sourav.dag_job_orchestrator.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "task_executions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TaskExecution {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long workflowExecutionId;
    private String taskKey;

    @Enumerated(EnumType.STRING)
    private ExecutionStatus status;

    private int currentAttempt;

    @Column(length = 2000)
    private String errorMessage;

    private LocalDateTime startTime;
    private LocalDateTime endTime;
}