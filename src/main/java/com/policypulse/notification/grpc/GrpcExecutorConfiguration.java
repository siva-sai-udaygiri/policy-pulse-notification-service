package com.policypulse.notification.grpc;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.*;

@Configuration(proxyBeanMethods = false)
public class GrpcExecutorConfiguration {
    @Bean(name = "notificationGrpcExecutor", destroyMethod = "shutdownNow")
    public ExecutorService notificationGrpcExecutor(
            @Value("${notification.grpc.workers:8}") int workers,
            @Value("${notification.grpc.queue-capacity:100}") int queueCapacity) {
        if (workers < 1 || queueCapacity < 1) throw new IllegalArgumentException("Invalid gRPC worker limits");
        return new ThreadPoolExecutor(workers, workers, 0L, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(queueCapacity), Thread.ofPlatform().name("notification-grpc-", 0).factory(),
                new ThreadPoolExecutor.AbortPolicy());
    }
}
