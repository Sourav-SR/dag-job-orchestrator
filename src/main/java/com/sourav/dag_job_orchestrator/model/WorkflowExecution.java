package com.sourav.dag_job_orchestrator.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "workflow_executions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WorkflowExecution {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long workflowId;

    @Enumerated(EnumType.STRING)
    private ExecutionStatus status;

    private LocalDateTime startTime;
    private LocalDateTime endTime;
}