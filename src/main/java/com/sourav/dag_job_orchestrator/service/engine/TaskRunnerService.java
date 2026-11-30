package com.sourav.dag_job_orchestrator.service.engine;

import com.sourav.dag_job_orchestrator.model.TaskDefinition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class TaskRunnerService {

    private static final Logger log = LoggerFactory.getLogger(TaskRunnerService.class);

    /**
     * Executes the task logic according to its taskType.
     */
    public void executeTask(TaskDefinition task) throws Exception {
        String type = task.getTaskType().toUpperCase();
        log.info("[{}] Executing task '{}' of type '{}' on thread: {}", 
                task.getWorkflow().getName(), task.getTaskKey(), type, Thread.currentThread().getName());

        switch (type) {
            case "PRINT" -> {
                // Quick demonstration task
                log.info(">> Task '{}' completed successfully.", task.getTaskKey());
            }
            case "SLEEP" -> {
                // Simulates a compute/ETL batch task
                Thread.sleep(2000);
                log.info(">> Task '{}' finished 2s batch processing.", task.getTaskKey());
            }
            case "FAIL_MOCK" -> {
                // Used to test retries with backoff and DLQ
                throw new RuntimeException("Simulated task failure for testing retries & DLQ");
            }
            case "TIMEOUT_MOCK" -> {
                // Used to test timeout mechanism
                Thread.sleep(20000);
            }
            default -> log.info(">> Executed generic task '{}'.", task.getTaskKey());
        }
    }
}