package com.sourav.dag_job_orchestrator.repository;

import com.sourav.dag_job_orchestrator.model.DeadLetterQueueEntry;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeadLetterQueueRepository extends JpaRepository<DeadLetterQueueEntry, Long> {
}