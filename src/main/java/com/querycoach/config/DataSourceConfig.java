package com.querycoach.config;

import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.jdbc.DataSourceProperties;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;

/**
 * Configures two separate DataSources:
 * 1. Primary DataSource (admin user) for Spring Boot's schema.sql and data.sql initialization.
 * 2. Read-only DataSource (restricted DB user + readOnly pool) for running student/LLM queries.
 */
@Configuration
public class DataSourceConfig {

    @Bean
    @Primary
    @ConfigurationProperties("spring.datasource")
    public DataSourceProperties primaryDataSourceProperties() {
        return new DataSourceProperties();
    }

    @Bean
    @Primary
    public DataSource primaryDataSource(
            @Qualifier("primaryDataSourceProperties") DataSourceProperties properties) {
        return properties.initializeDataSourceBuilder()
                .type(HikariDataSource.class)
                .build();
    }

    @Bean
    @Primary
    public JdbcTemplate primaryJdbcTemplate(@Qualifier("primaryDataSource") DataSource dataSource) {
        return new JdbcTemplate(dataSource);
    }

    @Bean
    @ConfigurationProperties("app.readonly-datasource")
    public DataSourceProperties readOnlyDataSourceProperties() {
        return new DataSourceProperties();
    }

    @Bean("readOnlyDataSource")
    public DataSource readOnlyDataSource(
            @Qualifier("readOnlyDataSourceProperties") DataSourceProperties properties) {
        HikariDataSource dataSource = properties.initializeDataSourceBuilder()
                .type(HikariDataSource.class)
                .build();
        dataSource.setReadOnly(true);
        dataSource.setPoolName("ReadOnlyQueryPool");
        return dataSource;
    }

    @Bean("readOnlyJdbcTemplate")
    public JdbcTemplate readOnlyJdbcTemplate(
            @Qualifier("readOnlyDataSource") DataSource readOnlyDataSource,
            @Value("${app.query.timeout-seconds:5}") int timeoutSeconds,
            @Value("${app.query.max-rows:100}") int maxRows) {
        JdbcTemplate jdbcTemplate = new JdbcTemplate(readOnlyDataSource);
        jdbcTemplate.setQueryTimeout(timeoutSeconds);
        // Fetch one extra row beyond maxRows so we can tell the user when results were truncated
        jdbcTemplate.setMaxRows(maxRows + 1);
        return jdbcTemplate;
    }
}
