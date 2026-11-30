package com.sourav.dag_job_orchestrator.service.engine;

import com.sourav.dag_job_orchestrator.model.*;
import com.sourav.dag_job_orchestrator.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;

@Service
public class JobExecutionEngine {

    private static final Logger log = LoggerFactory.getLogger(JobExecutionEngine.class);

    private final WorkflowDefinitionRepository workflowDefRepo;
    private final WorkflowExecutionRepository workflowExecRepo;
    private final TaskExecutionRepository taskExecRepo;
    private final DeadLetterQueueRepository dlqRepo;
    private final TaskRunnerService taskRunner;
    private final Executor executor;

    public JobExecutionEngine(
            WorkflowDefinitionRepository workflowDefRepo,
            WorkflowExecutionRepository workflowExecRepo,
            TaskExecutionRepository taskExecRepo,
            DeadLetterQueueRepository dlqRepo,
            TaskRunnerService taskRunner,
            @Qualifier("dagTaskExecutor") Executor executor) {
        this.workflowDefRepo = workflowDefRepo;
        this.workflowExecRepo = workflowExecRepo;
        this.taskExecRepo = taskExecRepo;
        this.dlqRepo = dlqRepo;
        this.taskRunner = taskRunner;
        this.executor = executor;
    }

    /**
     * Entry point: Triggered asynchronously by the REST API.
     */
    @Async("dagTaskExecutor")
    public void startWorkflowExecution(Long workflowExecutionId) {
        WorkflowExecution exec = workflowExecRepo.findById(workflowExecutionId).orElseThrow();
        WorkflowDefinition workflow = workflowDefRepo.findById(exec.getWorkflowId()).orElseThrow();

        exec.setStatus(ExecutionStatus.RUNNING);
        exec.setStartTime(LocalDateTime.now());
        workflowExecRepo.save(exec);

        log.info("Starting Workflow '{}' (Execution ID: {})", workflow.getName(), exec.getId());

        // Initialize state maps
        Map<String, TaskDefinition> taskDefMap = new ConcurrentHashMap<>();
        Map<String, TaskExecution> taskExecMap = new ConcurrentHashMap<>();
        Set<String> completedTasks = Collections.synchronizedSet(new HashSet<>());

        for (TaskDefinition taskDef : workflow.getTasks()) {
            taskDefMap.put(taskDef.getTaskKey(), taskDef);

            TaskExecution taskExec = TaskExecution.builder()
                    .workflowExecutionId(exec.getId())
                    .taskKey(taskDef.getTaskKey())
                    .status(ExecutionStatus.PENDING)
                    .currentAttempt(0)
                    .build();
            taskExecRepo.save(taskExec);
            taskExecMap.put(taskDef.getTaskKey(), taskExec);
        }

        // Trigger the initial wave of tasks (tasks with 0 dependencies)
        scheduleUnblockedTasks(workflow, taskDefMap, taskExecMap, completedTasks, exec);
    }

    private void scheduleUnblockedTasks(
            WorkflowDefinition workflow,
            Map<String, TaskDefinition> taskDefMap,
            Map<String, TaskExecution> taskExecMap,
            Set<String> completedTasks,
            WorkflowExecution exec) {

        for (TaskDefinition taskDef : workflow.getTasks()) {
            String key = taskDef.getTaskKey();
            TaskExecution taskExec = taskExecMap.get(key);

            // If task is PENDING and all dependencies are completed
            if (taskExec.getStatus() == ExecutionStatus.PENDING) {
                boolean allDependenciesMet = taskDef.getDependencies() == null 
                        || completedTasks.containsAll(taskDef.getDependencies());

                if (allDependenciesMet) {
                    executeTaskWithRetry(taskDef, taskExec, taskDefMap, taskExecMap, completedTasks, exec);
                }
            }
        }
    }

    private void executeTaskWithRetry(
            TaskDefinition taskDef,
            TaskExecution taskExec,
            Map<String, TaskDefinition> taskDefMap,
            Map<String, TaskExecution> taskExecMap,
            Set<String> completedTasks,
            WorkflowExecution exec) {

        int attempt = taskExec.getCurrentAttempt() + 1;
        taskExec.setCurrentAttempt(attempt);
        taskExec.setStatus(ExecutionStatus.RUNNING);
        if (taskExec.getStartTime() == null) {
            taskExec.setStartTime(LocalDateTime.now());
        }
        taskExecRepo.save(taskExec);

        log.info("Dispatching task '{}' (Attempt {}/{})", taskDef.getTaskKey(), attempt, taskDef.getMaxRetries());

        // Run task asynchronously on worker pool with timeout enforcement
        CompletableFuture.runAsync(() -> {
            try {
                taskRunner.executeTask(taskDef);
            } catch (Exception e) {
                throw new CompletionException(e);
            }
        }, executor)
        .orTimeout(taskDef.getTimeoutSeconds(), TimeUnit.SECONDS) // Task Timeout Enforcement
        .whenComplete((result, throwable) -> {
            if (throwable == null) {
                // Task SUCCESS
                taskExec.setStatus(ExecutionStatus.COMPLETED);
                taskExec.setEndTime(LocalDateTime.now());
                taskExecRepo.save(taskExec);
                completedTasks.add(taskDef.getTaskKey());

                log.info("Task '{}' COMPLETED successfully.", taskDef.getTaskKey());

                // Check if all tasks finished
                if (completedTasks.size() == taskDefMap.size()) {
                    exec.setStatus(ExecutionStatus.COMPLETED);
                    exec.setEndTime(LocalDateTime.now());
                    workflowExecRepo.save(exec);
                    log.info("WorkflowExecution {} COMPLETED successfully!", exec.getId());
                } else {
                    // Trigger next wave of downstream tasks
                    scheduleUnblockedTasks(workflowDefRepo.findById(exec.getWorkflowId()).get(), 
                            taskDefMap, taskExecMap, completedTasks, exec);
                }
            } else {
                // Task FAILED or TIMED OUT
                String errorMsg = throwable.getCause() != null ? throwable.getCause().getMessage() : throwable.getMessage();
                log.warn("Task '{}' failed on attempt {}: {}", taskDef.getTaskKey(), attempt, errorMsg);

                if (attempt < taskDef.getMaxRetries()) {
                    // Exponential Backoff: delay = 1000 * 2^(attempt - 1) (1s, 2s, 4s...)
                    long backoffMs = (long) (1000 * Math.pow(2, attempt - 1));
                    log.info("Retrying task '{}' in {} ms...", taskDef.getTaskKey(), backoffMs);

                    taskExec.setStatus(ExecutionStatus.RETRYING);
                    taskExec.setErrorMessage(errorMsg);
                    taskExecRepo.save(taskExec);

                    // Schedule retry after backoff
                    CompletableFuture.delayedExecutor(backoffMs, TimeUnit.MILLISECONDS, executor).execute(() -> {
                        executeTaskWithRetry(taskDef, taskExec, taskDefMap, taskExecMap, completedTasks, exec);
                    });
                } else {
                    // Retries EXHAUSTED -> Send to Dead-Letter Queue (DLQ)
                    log.error("Task '{}' exhausted all {} retries. Moving to Dead-Letter Queue (DLQ).", 
                            taskDef.getTaskKey(), taskDef.getMaxRetries());

                    taskExec.setStatus(ExecutionStatus.FAILED);
                    taskExec.setErrorMessage("Max retries exceeded: " + errorMsg);
                    taskExec.setEndTime(LocalDateTime.now());
                    taskExecRepo.save(taskExec);

                    // Record in DLQ table
                    DeadLetterQueueEntry dlqEntry = DeadLetterQueueEntry.builder()
                            .workflowExecutionId(exec.getId())
                            .taskKey(taskDef.getTaskKey())
                            .failureReason(errorMsg)
                            .totalAttempts(attempt)
                            .failedAt(LocalDateTime.now())
                            .build();
                    dlqRepo.save(dlqEntry);

                    // Fail entire workflow execution
                    exec.setStatus(ExecutionStatus.FAILED);
                    exec.setEndTime(LocalDateTime.now());
                    workflowExecRepo.save(exec);
                }
            }
        });
    }
}