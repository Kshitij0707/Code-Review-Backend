package com.kshitij.aicodereview.config;

import java.time.Duration;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.web.client.RestClientBuilderConfigurer;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.ClientHttpRequestFactorySettings;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Scope;
import org.springframework.web.client.RestClient;

@Configuration
public class AiHttpClientConfiguration {

    private static final Logger logger = LoggerFactory.getLogger(AiHttpClientConfiguration.class);

    @Bean
    @Primary
    @Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
    public RestClient.Builder aiRestClientBuilder(
            RestClientBuilderConfigurer builderConfigurer,
            ClientHttpRequestFactorySettings settings) {
        var builder = builderConfigurer.configure(RestClient.builder());
        var requestFactory = ClientHttpRequestFactoryBuilder.detect().build(
                settings.withReadTimeout(Duration.ofMinutes(3)));
        logger.info("AI HTTP factory: {}", requestFactory.getClass().getName());
        return builder.requestFactory(requestFactory)
                .requestInterceptor((request, body, execution) -> {
                    long requestStartedAt = System.nanoTime();
                    String method = request.getMethod().toString();
                    String host = request.getURI().getHost();
                    logger.info("AI HTTP request started method={} host={}", method, host);
                    try {
                        var response = execution.execute(request, body);
                        logger.info("AI HTTP response received method={} host={} status={} durationMs={}",
                                method, host, response.getStatusCode().value(),
                                TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - requestStartedAt));
                        return response;
                    } catch (java.io.IOException | RuntimeException exception) {
                        logger.warn("AI HTTP request failed method={} host={} durationMs={} cause={}",
                                method, host,
                                TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - requestStartedAt),
                                rootCauseType(exception));
                        throw exception;
                    }
                });
    }

    private String rootCauseType(Throwable exception) {
        Throwable rootCause = exception;
        while (rootCause.getCause() != null && rootCause.getCause() != rootCause) {
            rootCause = rootCause.getCause();
        }
        return rootCause.getClass().getSimpleName();
    }
}

