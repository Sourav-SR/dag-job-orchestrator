package com.sourav.dag_job_orchestrator.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "task_definitions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TaskDefinition {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String taskKey; // Unique task identifier within this DAG (e.g. "extract_data")

    @Column(nullable = false)
    private String taskType; // "PRINT", "SLEEP", "FAIL_MOCK", etc.

    @Builder.Default
    private int maxRetries = 3;

    @Builder.Default
    private long timeoutSeconds = 10;

    // Upstream dependencies (keys of tasks that must finish before this task starts)
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "task_dependencies", joinColumns = @JoinColumn(name = "task_id"))
    @Column(name = "dependency_key")
    @Builder.Default
    private List<String> dependencies = new ArrayList<>();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "workflow_id")
    @JsonIgnore
    private WorkflowDefinition workflow;
}
