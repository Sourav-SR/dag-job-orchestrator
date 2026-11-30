package com.sourav.dag_job_orchestrator.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

@Configuration
@EnableAsync
public class AsyncConfig {

    @Bean(name = "dagTaskExecutor")
    public Executor dagTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(5);        // 5 active worker threads
        executor.setMaxPoolSize(20);        // Scale up to 20 under heavy load
        executor.setQueueCapacity(100);     // Queue up to 100 tasks
        executor.setThreadNamePrefix("dag-worker-");
        executor.initialize();
        return executor;
    }
}