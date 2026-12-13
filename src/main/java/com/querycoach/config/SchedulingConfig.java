package com.querycoach.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Enables Spring's scheduled background tasks (used by RateLimiterService cleanup).
 */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
