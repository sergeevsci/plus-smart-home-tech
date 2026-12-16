package ru.yandex.practicum.telemetry.analyzer.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties("analyzer.kafka")
public record AnalyzerKafkaProperties(
        String bootstrapServers,
        Duration pollTimeout,
        Consumers consumers,
        Topics topics) {

    public record Consumers(String hubsGroupId, String snapshotsGroupId) {
    }

    public record Topics(String hubs, String snapshots) {
    }
}
