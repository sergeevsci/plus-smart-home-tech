package ru.yandex.practicum.telemetry.aggregator.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties("aggregator.kafka")
public record AggregatorKafkaProperties(
        String bootstrapServers,
        Duration pollTimeout,
        Consumer consumer,
        Topics topics) {

    public record Consumer(String groupId) {
    }

    public record Topics(String sensors, String snapshots) {
    }
}
