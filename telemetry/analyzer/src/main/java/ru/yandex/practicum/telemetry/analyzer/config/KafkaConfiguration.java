package ru.yandex.practicum.telemetry.analyzer.config;

import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import ru.yandex.practicum.kafka.deserializer.HubEventDeserializer;
import ru.yandex.practicum.kafka.deserializer.SensorsSnapshotDeserializer;
import ru.yandex.practicum.kafka.telemetry.event.HubEventAvro;
import ru.yandex.practicum.kafka.telemetry.event.SensorsSnapshotAvro;

import java.util.Properties;

@Configuration
public class KafkaConfiguration {

    @Bean(destroyMethod = "")
    public Consumer<String, HubEventAvro> hubEventConsumer(
            AnalyzerKafkaProperties properties) {
        return new KafkaConsumer<>(consumerProperties(
                properties,
                properties.consumers().hubsGroupId(),
                HubEventDeserializer.class
        ));
    }

    @Bean(destroyMethod = "")
    public Consumer<String, SensorsSnapshotAvro> snapshotConsumer(
            AnalyzerKafkaProperties properties) {
        return new KafkaConsumer<>(consumerProperties(
                properties,
                properties.consumers().snapshotsGroupId(),
                SensorsSnapshotDeserializer.class
        ));
    }

    private Properties consumerProperties(
            AnalyzerKafkaProperties properties,
            String groupId,
            Class<?> valueDeserializer) {
        Properties result = new Properties();
        result.put(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG,
                properties.bootstrapServers()
        );
        result.put(ConsumerConfig.GROUP_ID_CONFIG, groupId);
        result.put(
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG,
                StringDeserializer.class
        );
        result.put(
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG,
                valueDeserializer
        );
        result.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
        result.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        return result;
    }
}
