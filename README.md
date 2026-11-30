# ⚡ Lightweight Job Orchestrator with DAG Scheduling

[![Java](https://img.shields.io/badge/Java-17%2B-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)](https://www.oracle.com/java/)
[![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.x-6DB33F?style=for-the-badge&logo=spring-boot&logoColor=white)](https://spring.io/projects/spring-boot)
[![Spring Data JPA](https://img.shields.io/badge/Spring_Data_JPA-ORM-blue?style=for-the-badge)](https://spring.io/projects/spring-data-jpa)
[![H2 Database](https://img.shields.io/badge/Database-SQL%20%2F%20H2-4479A1?style=for-the-badge)](https://www.h2database.com/)

A resilient, multi-threaded batch workflow orchestration engine built with **Java** and **Spring Boot**. The engine models workflows as **Directed Acyclic Graphs (DAGs)**, detects circular dependencies at ingestion using **Kahn's Algorithm**, executes independent tasks in parallel across worker thread pools, and provides fault tolerance via **exponential backoff retries**, **task timeouts**, and a **Dead-Letter Queue (DLQ)**.

---

## 📌 Architecture Overview

```mermaid
flowchart TD
    Client["Client / HTTP API"] -->|POST /api/workflows| Validator["DAG Validator (Kahn's Algorithm)"]
    Validator -->|Cycle Detected?| Reject["400 Bad Request (Cycle Rejected)"]
    Validator -->|Valid DAG| DB[(SQL Persistence - JPA)]
    
    Client -->|POST /api/workflows/{id}/execute| Engine["Job Execution Engine"]
    
    subgraph Execution & Concurrency
        Engine -->|Stage In-Degree = 0| Pool["Custom ThreadPoolTaskExecutor"]
        Pool --> Worker1["Worker Thread 1 (Task A)"]
        Pool --> Worker2["Worker Thread 2 (Task B)"]
    end
    
    subgraph Fault Tolerance & Resilience
        Worker1 -->|Failure / Timeout| Retry["Exponential Backoff Retry Engine"]
        Retry -->|Retries <= Max| Pool
        Retry -->|Retries Exhausted| DLQ[(Dead-Letter Queue - SQL)]
    end
```

---

## ✨ Key Features

- **DAG Dependency Modeling & Cycle Detection**: Workflows are directed graphs. Incoming definitions are validated using **Kahn's Algorithm** (topological sort via in-degrees) to reject cyclic dependencies (`400 Bad Request`) before persistence.
- **Asynchronous Parallel Execution**: Identifies unblocked tasks (in-degree = 0) and dispatches them concurrently using Java's `CompletableFuture` backed by a custom `ThreadPoolTaskExecutor`.
- **Configurable Task Timeouts**: Enforces execution limits on individual tasks via `CompletableFuture.orTimeout()`, preventing hung jobs from monopolizing threads.
- **Exponential Backoff Retries**: Tasks that fail or time out automatically retry with progressive delay:  
  $$\text{delay} = 1000 \times 2^{\text{attempt} - 1}\text{ ms}$$
- **Dead-Letter Queue (DLQ)**: Tasks that exhaust their retry budget are routed to a dedicated SQL-backed DLQ table with error traces for forensic inspection.
- **Full State Machine Persistence**: Every execution and task state (`PENDING`, `RUNNING`, `COMPLETED`, `RETRYING`, `FAILED`) is committed to SQL via Spring Data JPA.

---

## 🛠️ Tech Stack

- **Language:** Java 17
- **Framework:** Spring Boot 3 (Spring Web, Spring Data JPA, Spring Validation)
- **Database:** H2 In-Memory (Easily configurable to PostgreSQL / MySQL)
- **Concurrency:** `CompletableFuture`, `ExecutorService`, `ThreadPoolTaskExecutor`
- **Testing:** JUnit 5, AssertJ
- **Build Tool:** Maven

---

## 🚀 Getting Started

### Prerequisites
- JDK 17 or higher
- Git

### Installation & Run

```bash
# Clone the repository
git clone https://github.com/Sourav-SR/dag-job-orchestrator.git
cd dag-job-orchestrator

# Run unit tests (including Kahn's algorithm tests)
./mvnw clean test

# Run the application
./mvnw spring-boot:run
```
The application will start on `http://localhost:8080`.

---

## 📖 API Documentation

### 1. Create a Workflow Definition (DAG)
`POST /api/workflows`

```json
{
  "name": "Customer_ETL_Pipeline",
  "description": "Daily customer analytics pipeline",
  "tasks": [
    { "taskKey": "extract_users", "taskType": "SLEEP", "dependencies": [], "maxRetries": 3, "timeoutSeconds": 5 },
    { "taskKey": "extract_orders", "taskType": "SLEEP", "dependencies": [], "maxRetries": 3, "timeoutSeconds": 5 },
    { "taskKey": "join_datasets", "taskType": "PRINT", "dependencies": ["extract_users", "extract_orders"], "maxRetries": 3 },
    { "taskKey": "generate_report", "taskType": "PRINT", "dependencies": ["join_datasets"] }
  ]
}
```

### 2. Trigger Workflow Execution
`POST /api/workflows/{id}/execute`
- Returns `202 Accepted` immediately and executes jobs asynchronously.

### 3. Check Execution Status & Task Timeline
`GET /api/executions/{executionId}`

### 4. Inspect Dead-Letter Queue (DLQ)
`GET /api/dlq`

---

## 🧪 Unit Testing

Comprehensive tests cover the graph validation engine:
- Linear DAG validation
- Branching parallel DAG resolution
- Circular dependency detection and rejection
- Missing/invalid dependency checks

Run all tests via:
```bash
./mvnw test
```