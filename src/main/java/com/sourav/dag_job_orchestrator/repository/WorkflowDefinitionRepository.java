package com.sourav.dag_job_orchestrator.repository;

import com.sourav.dag_job_orchestrator.model.WorkflowDefinition;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface WorkflowDefinitionRepository extends JpaRepository<WorkflowDefinition, Long> {
    Optional<WorkflowDefinition> findByName(String name);
}