package com.sourav.dag_job_orchestrator.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "dead_letter_queue")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DeadLetterQueueEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long workflowExecutionId;
    private String taskKey;

    @Column(length = 2000)
    private String failureReason;

    private int totalAttempts;
    private LocalDateTime failedAt;
}
