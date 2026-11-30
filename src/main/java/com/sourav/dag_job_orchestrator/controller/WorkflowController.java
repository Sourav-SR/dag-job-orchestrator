package com.sourav.dag_job_orchestrator.controller;

import com.sourav.dag_job_orchestrator.dto.WorkflowRequestDto;
import com.sourav.dag_job_orchestrator.model.TaskDefinition;
import com.sourav.dag_job_orchestrator.model.WorkflowDefinition;
import com.sourav.dag_job_orchestrator.repository.WorkflowDefinitionRepository;
import com.sourav.dag_job_orchestrator.service.dag.DagValidatorService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/api/workflows")
public class WorkflowController {

    private final WorkflowDefinitionRepository workflowRepo;
    private final DagValidatorService dagValidator;

    public WorkflowController(WorkflowDefinitionRepository workflowRepo, DagValidatorService dagValidator) {
        this.workflowRepo = workflowRepo;
        this.dagValidator = dagValidator;
    }

    @PostMapping
    public ResponseEntity<WorkflowDefinition> createWorkflow(@Valid @RequestBody WorkflowRequestDto request) {
        // Convert DTO to Entities
        WorkflowDefinition workflow = WorkflowDefinition.builder()
                .name(request.getName())
                .description(request.getDescription())
                .build();

        List<TaskDefinition> tasks = request.getTasks().stream().map(dto ->
                TaskDefinition.builder()
                        .taskKey(dto.getTaskKey())
                        .taskType(dto.getTaskType())
                        .maxRetries(dto.getMaxRetries())
                        .timeoutSeconds(dto.getTimeoutSeconds())
                        .dependencies(dto.getDependencies())
                        .workflow(workflow)
                        .build()
        ).toList();

        // 1. Run Kahn's Algorithm to validate DAG and reject cycles
        dagValidator.validateAndGetExecutionOrder(tasks);

        // 2. Persist to SQL
        workflow.setTasks(tasks);
        WorkflowDefinition saved = workflowRepo.save(workflow);

        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    @GetMapping("/{id}")
    public ResponseEntity<WorkflowDefinition> getWorkflow(@PathVariable Long id) {
        WorkflowDefinition workflow = workflowRepo.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Workflow not found with ID: " + id));
        return ResponseEntity.ok(workflow);
    }

    @GetMapping
    public ResponseEntity<List<WorkflowDefinition>> getAllWorkflows() {
        return ResponseEntity.ok(workflowRepo.findAll());
    }
}