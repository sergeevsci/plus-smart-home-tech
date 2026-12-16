package ru.yandex.practicum.telemetry.analyzer.config;

import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import ru.yandex.practicum.kafka.deserializer.HubEventDeserializer;
import ru.yandex.practicum.kafka.deserializer.SensorsSnapshotDeserializer;
import ru.yandex.practicum.kafka.telemetry.event.HubEventAvro;
import ru.yandex.practicum.kafka.telemetry.event.SensorsSnapshotAvro;

import java.util.Properties;

public class KafkaConsumerFactory {
    private final AnalyzerKafkaProperties properties;

    public KafkaConsumerFactory(AnalyzerKafkaProperties properties) {
        this.properties = properties;
    }

    public Consumer<String, HubEventAvro> createHubEventConsumer() {
        return new KafkaConsumer<>(consumerProperties(
                properties.consumers().hubsGroupId(),
                HubEventDeserializer.class
        ));
    }

    public Consumer<String, SensorsSnapshotAvro> createSnapshotConsumer() {
        return new KafkaConsumer<>(consumerProperties(
                properties.consumers().snapshotsGroupId(),
                SensorsSnapshotDeserializer.class
        ));
    }

    private Properties consumerProperties(
            String groupId,
            Class<?> valueDeserializer) {
        Properties result = new Properties();
        result.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG,
                properties.bootstrapServers());
        result.put(ConsumerConfig.GROUP_ID_CONFIG, groupId);
        result.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG,
                StringDeserializer.class);
        result.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG,
                valueDeserializer);
        result.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
        result.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        return result;
    }
}
