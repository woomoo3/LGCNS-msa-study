package com.example.userservice.config;

import io.github.resilience4j.bulkhead.Bulkhead;
import io.github.resilience4j.bulkhead.BulkheadConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.timelimiter.TimeLimiterConfig;
import org.springframework.cloud.circuitbreaker.resilience4j.Resilience4JCircuitBreakerFactory;
import org.springframework.cloud.circuitbreaker.resilience4j.Resilience4JConfigBuilder;
import org.springframework.cloud.client.circuitbreaker.Customizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

@Configuration
public class Resilience4JConfig {

    // CircuitBreaker, TimeLimiter customizing
    @Bean
    public Customizer<Resilience4JCircuitBreakerFactory> globalCustomConfiguration() {

        CircuitBreakerConfig circuitBreakerConfig = CircuitBreakerConfig.custom()
                .failureRateThreshold(4)
                .waitDurationInOpenState(Duration.ofMillis(1000))
                .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
                .slidingWindowSize(2)
                .build();

        TimeLimiterConfig timeLimiterConfig = TimeLimiterConfig.custom()
                .timeoutDuration(Duration.ofSeconds(4))
                .build();

        return factory -> factory.configureDefault(id ->
                new Resilience4JConfigBuilder(id)
                        .timeLimiterConfig(timeLimiterConfig)
                        .circuitBreakerConfig(circuitBreakerConfig)
                        .build()
        );
    }

    // RateLimiter, BulkHead, Retry customizing
    @Bean
    public RateLimiter customRateLimiter() {
        RateLimiterConfig limitConfig = RateLimiterConfig.custom()
                .limitForPeriod(3) // 5초 동안 최대 3번의 요청만 허용
                .limitRefreshPeriod(Duration.ofSeconds(5))
                .timeoutDuration(Duration.ZERO) // 넘어가면 즉시 에러 발생
                .build();
        return RateLimiter.of("orderRateLimiter", limitConfig);
    }

    @Bean
    public Bulkhead customBulkhead() {
        BulkheadConfig bulkheadConfig = BulkheadConfig.custom()
                .maxConcurrentCalls(2) // 동시에 2개의 쓰레드만 허용
                .maxWaitDuration(Duration.ZERO) // 넘어가면 즉시 에러 발생
                .build();
        return Bulkhead.of("orderBulkhead", bulkheadConfig);
    }

    @Bean
    public Retry customRetry() {
        RetryConfig retryConfig = RetryConfig.custom()
                .maxAttempts(3) // 실패 시 최대 3번 재시도
                .waitDuration(Duration.ofMillis(1000)) // 1초 간격으로
                .build();
        return Retry.of("orderRetry", retryConfig);
    }

}
