package ru.yandex.practicum.telemetry.analyzer.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class KafkaConfiguration {
    @Bean
    public KafkaConsumerFactory kafkaConsumerFactory(
            AnalyzerKafkaProperties properties) {
        return new KafkaConsumerFactory(properties);
    }
}
