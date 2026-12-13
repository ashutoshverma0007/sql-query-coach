package com.querycoach.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;

/**
 * Configures the RestClient used for external LLM HTTP calls with explicit connect and read timeouts.
 */
@Configuration
public class LlmConfig {

    @Bean("llmRestClient")
    public RestClient llmRestClient(RestClient.Builder builder, LlmProperties llmProperties) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(llmProperties.getConnectTimeoutSeconds()));
        requestFactory.setReadTimeout(Duration.ofSeconds(llmProperties.getReadTimeoutSeconds()));

        return builder
                .requestFactory(requestFactory)
                .build();
    }
}
