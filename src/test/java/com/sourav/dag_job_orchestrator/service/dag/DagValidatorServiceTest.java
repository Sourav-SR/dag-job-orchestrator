package com.sourav.dag_job_orchestrator.service.dag;

import com.sourav.dag_job_orchestrator.exception.InvalidDagException;
import com.sourav.dag_job_orchestrator.model.TaskDefinition;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DagValidatorServiceTest {

    private DagValidatorService validator;

    @BeforeEach
    void setUp() {
        validator = new DagValidatorService();
    }

    @Test
    void shouldAcceptValidLinearDag() {
        // A -> B -> C
        TaskDefinition taskA = TaskDefinition.builder().taskKey("taskA").build();
        TaskDefinition taskB = TaskDefinition.builder().taskKey("taskB").dependencies(List.of("taskA")).build();
        TaskDefinition taskC = TaskDefinition.builder().taskKey("taskC").dependencies(List.of("taskB")).build();

        List<String> order = validator.validateAndGetExecutionOrder(List.of(taskA, taskB, taskC));

        assertEquals(3, order.size());
        assertEquals("taskA", order.get(0));
        assertEquals("taskB", order.get(1));
        assertEquals("taskC", order.get(2));
    }

    @Test
    void shouldAcceptValidBranchingDag() {
        // A -> B, A -> C, (B & C) -> D
        TaskDefinition taskA = TaskDefinition.builder().taskKey("A").build();
        TaskDefinition taskB = TaskDefinition.builder().taskKey("B").dependencies(List.of("A")).build();
        TaskDefinition taskC = TaskDefinition.builder().taskKey("C").dependencies(List.of("A")).build();
        TaskDefinition taskD = TaskDefinition.builder().taskKey("D").dependencies(List.of("B", "C")).build();

        List<String> order = validator.validateAndGetExecutionOrder(List.of(taskA, taskB, taskC, taskD));

        assertEquals(4, order.size());
        assertEquals("A", order.get(0));
        assertEquals("D", order.get(3));
    }

    @Test
    void shouldThrowExceptionWhenCycleExists() {
        // Cycle: A -> B -> C -> A
        TaskDefinition taskA = TaskDefinition.builder().taskKey("A").dependencies(List.of("C")).build();
        TaskDefinition taskB = TaskDefinition.builder().taskKey("B").dependencies(List.of("A")).build();
        TaskDefinition taskC = TaskDefinition.builder().taskKey("C").dependencies(List.of("B")).build();

        InvalidDagException exception = assertThrows(
                InvalidDagException.class,
                () -> validator.validateAndGetExecutionOrder(List.of(taskA, taskB, taskC))
        );

        assertTrue(exception.getMessage().contains("Circular dependency"));
    }

    @Test
    void shouldThrowExceptionWhenDependencyIsUnknown() {
        // A depends on "ghost_task" which does not exist
        TaskDefinition taskA = TaskDefinition.builder().taskKey("A").dependencies(List.of("ghost_task")).build();

        InvalidDagException exception = assertThrows(
                InvalidDagException.class,
                () -> validator.validateAndGetExecutionOrder(List.of(taskA))
        );

        assertTrue(exception.getMessage().contains("unknown task 'ghost_task'"));
    }
}