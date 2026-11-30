package com.sourav.dag_job_orchestrator.exception;

public class InvalidDagException extends RuntimeException {
    public InvalidDagException(String message) {
        super(message);
    }
}