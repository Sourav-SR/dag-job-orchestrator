package com.sourav.dag_job_orchestrator.repository;

import com.sourav.dag_job_orchestrator.model.WorkflowExecution;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkflowExecutionRepository extends JpaRepository<WorkflowExecution, Long> {
}
