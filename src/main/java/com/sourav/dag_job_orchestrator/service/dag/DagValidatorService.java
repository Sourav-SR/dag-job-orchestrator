package com.sourav.dag_job_orchestrator.service.dag;

import com.sourav.dag_job_orchestrator.exception.InvalidDagException;
import com.sourav.dag_job_orchestrator.model.TaskDefinition;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class DagValidatorService {

    /**
     * Validates that the tasks form a valid Directed Acyclic Graph (DAG)
     * using Kahn's Algorithm (Topological Sort).
     *
     * @param tasks List of task definitions in the workflow
     * @return List of task keys in a valid topological execution order
     * @throws InvalidDagException if dependencies are missing, duplicate keys exist, or a cycle is detected
     */
    public List<String> validateAndGetExecutionOrder(List<TaskDefinition> tasks) {
        if (tasks == null || tasks.isEmpty()) {
            throw new InvalidDagException("A workflow must contain at least one task.");
        }

        Set<String> allTaskKeys = new HashSet<>();
        Map<String, Integer> inDegree = new HashMap<>();
        Map<String, List<String>> adjacencyList = new HashMap<>();

        // 1. Check for duplicates and initialize graph structures
        for (TaskDefinition task : tasks) {
            String key = task.getTaskKey();
            if (key == null || key.isBlank()) {
                throw new InvalidDagException("Task key cannot be null or empty.");
            }
            if (!allTaskKeys.add(key)) {
                throw new InvalidDagException("Duplicate task key detected: " + key);
            }
            inDegree.put(key, 0);
            adjacencyList.put(key, new ArrayList<>());
        }

        // 2. Validate dependencies and build directed edges (dependency -> dependent)
        for (TaskDefinition task : tasks) {
            String dependent = task.getTaskKey();
            if (task.getDependencies() != null) {
                for (String upstreamDependency : task.getDependencies()) {
                    if (!allTaskKeys.contains(upstreamDependency)) {
                        throw new InvalidDagException(
                            "Task '" + dependent + "' depends on unknown task '" + upstreamDependency + "'"
                        );
                    }
                    if (upstreamDependency.equals(dependent)) {
                        throw new InvalidDagException("Self-dependency detected on task: " + dependent);
                    }

                    // Directed edge: upstreamDependency -> dependent
                    adjacencyList.get(upstreamDependency).add(dependent);
                    inDegree.put(dependent, inDegree.get(dependent) + 1);
                }
            }
        }

        // 3. Kahn's Algorithm: Start with all nodes having in-degree 0 (no dependencies)
        Queue<String> queue = new LinkedList<>();
        for (Map.Entry<String, Integer> entry : inDegree.entrySet()) {
            if (entry.getValue() == 0) {
                queue.offer(entry.getKey());
            }
        }

        List<String> executionOrder = new ArrayList<>();

        while (!queue.isEmpty()) {
            String current = queue.poll();
            executionOrder.add(current);

            // Reduce in-degree of all dependent tasks
            for (String neighbor : adjacencyList.get(current)) {
                inDegree.put(neighbor, inDegree.get(neighbor) - 1);
                if (inDegree.get(neighbor) == 0) {
                    queue.offer(neighbor);
                }
            }
        }

        // 4. Cycle Detection Check:
        // If executionOrder size != total tasks, a cycle prevented in-degrees from reaching 0
        if (executionOrder.size() != tasks.size()) {
            List<String> cyclicTasks = new ArrayList<>();
            for (Map.Entry<String, Integer> entry : inDegree.entrySet()) {
                if (entry.getValue() > 0) {
                    cyclicTasks.add(entry.getKey());
                }
            }
            throw new InvalidDagException(
                "Circular dependency (cycle) detected in DAG! Tasks involved in cycle: " + cyclicTasks
            );
        }

        return executionOrder;
    }
}