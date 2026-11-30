package com.sourav.dag_job_orchestrator.repository;

import com.sourav.dag_job_orchestrator.model.TaskExecution;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface TaskExecutionRepository extends JpaRepository<TaskExecution, Long> {
    List<TaskExecution> findByWorkflowExecutionId(Long workflowExecutionId);
}