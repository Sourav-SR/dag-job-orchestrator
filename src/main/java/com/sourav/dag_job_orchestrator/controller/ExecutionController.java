package com.sourav.dag_job_orchestrator.controller;

import com.sourav.dag_job_orchestrator.model.*;
import com.sourav.dag_job_orchestrator.repository.*;
import com.sourav.dag_job_orchestrator.service.engine.JobExecutionEngine;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/api")
public class ExecutionController {

    private final WorkflowDefinitionRepository workflowDefRepo;
    private final WorkflowExecutionRepository workflowExecRepo;
    private final TaskExecutionRepository taskExecRepo;
    private final DeadLetterQueueRepository dlqRepo;
    private final JobExecutionEngine executionEngine;

    public ExecutionController(
            WorkflowDefinitionRepository workflowDefRepo,
            WorkflowExecutionRepository workflowExecRepo,
            TaskExecutionRepository taskExecRepo,
            DeadLetterQueueRepository dlqRepo,
            JobExecutionEngine executionEngine) {
        this.workflowDefRepo = workflowDefRepo;
        this.workflowExecRepo = workflowExecRepo;
        this.taskExecRepo = taskExecRepo;
        this.dlqRepo = dlqRepo;
        this.executionEngine = executionEngine;
    }

    /**
     * Trigger execution of a workflow. Returns 202 Accepted immediately.
     */
    @PostMapping("/workflows/{workflowId}/execute")
    public ResponseEntity<Map<String, Object>> triggerExecution(@PathVariable Long workflowId) {
        workflowDefRepo.findById(workflowId)
                .orElseThrow(() -> new NoSuchElementException("Workflow not found with ID: " + workflowId));

        // Create initial PENDING execution record
        WorkflowExecution exec = WorkflowExecution.builder()
                .workflowId(workflowId)
                .status(ExecutionStatus.PENDING)
                .build();
        WorkflowExecution savedExec = workflowExecRepo.save(exec);

        // Trigger asynchronous execution on background thread pool
        executionEngine.startWorkflowExecution(savedExec.getId());

        return ResponseEntity.status(HttpStatus.ACCEPTED).body(Map.of(
                "message", "Workflow execution started asynchronously",
                "executionId", savedExec.getId(),
                "status", ExecutionStatus.PENDING
        ));
    }

    /**
     * Poll the status of a workflow run and all its tasks.
     */
    @GetMapping("/executions/{executionId}")
    public ResponseEntity<Map<String, Object>> getExecutionStatus(@PathVariable Long executionId) {
        WorkflowExecution exec = workflowExecRepo.findById(executionId)
                .orElseThrow(() -> new NoSuchElementException("Execution not found with ID: " + executionId));

        List<TaskExecution> tasks = taskExecRepo.findByWorkflowExecutionId(executionId);

        return ResponseEntity.ok(Map.of(
                "execution", exec,
                "tasks", tasks
        ));
    }

    /**
     * Inspect all failed tasks in the Dead-Letter Queue (DLQ).
     */
    @GetMapping("/dlq")
    public ResponseEntity<List<DeadLetterQueueEntry>> getDeadLetterQueue() {
        return ResponseEntity.ok(dlqRepo.findAll());
    }
}