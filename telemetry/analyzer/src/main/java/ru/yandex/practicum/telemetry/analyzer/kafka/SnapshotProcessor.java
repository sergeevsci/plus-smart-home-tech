package ru.yandex.practicum.telemetry.analyzer.kafka;

import jakarta.annotation.PreDestroy;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.OffsetAndMetadata;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.errors.WakeupException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import ru.yandex.practicum.kafka.telemetry.event.SensorsSnapshotAvro;
import ru.yandex.practicum.telemetry.analyzer.config.AnalyzerKafkaProperties;
import ru.yandex.practicum.telemetry.analyzer.config.KafkaConsumerFactory;
import ru.yandex.practicum.telemetry.analyzer.service.SnapshotAnalyzer;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

@Component
public class SnapshotProcessor {
    private static final Logger log =
            LoggerFactory.getLogger(SnapshotProcessor.class);

    private final KafkaConsumerFactory consumerFactory;
    private final SnapshotAnalyzer snapshotAnalyzer;
    private final AnalyzerKafkaProperties properties;
    private final AtomicBoolean running = new AtomicBoolean(true);
    private final AtomicReference<Consumer<String, SensorsSnapshotAvro>> consumer =
            new AtomicReference<>();

    public SnapshotProcessor(
            KafkaConsumerFactory consumerFactory,
            SnapshotAnalyzer snapshotAnalyzer,
            AnalyzerKafkaProperties properties) {
        this.consumerFactory = consumerFactory;
        this.snapshotAnalyzer = snapshotAnalyzer;
        this.properties = properties;
    }

    public void start() {
        Map<TopicPartition, OffsetAndMetadata> offsets = new HashMap<>();
        Consumer<String, SensorsSnapshotAvro> kafkaConsumer =
                consumerFactory.createSnapshotConsumer();
        consumer.set(kafkaConsumer);
        try {
            kafkaConsumer.subscribe(List.of(properties.topics().snapshots()));
            while (running.get()) {
                for (ConsumerRecord<String, SensorsSnapshotAvro> record
                        : kafkaConsumer.poll(properties.pollTimeout())) {
                    snapshotAnalyzer.analyze(record.value());
                    offsets.put(
                            new TopicPartition(record.topic(), record.partition()),
                            new OffsetAndMetadata(record.offset() + 1)
                    );
                }
                commit(kafkaConsumer, offsets);
            }
        } catch (WakeupException exception) {
            if (running.get()) {
                log.error("Unexpected interruption of snapshot consumer", exception);
            }
        } catch (RuntimeException exception) {
            log.error("Failed to process sensors snapshot", exception);
        } finally {
            running.set(false);
            close(kafkaConsumer, offsets);
        }
    }

    @PreDestroy
    public void stop() {
        if (running.getAndSet(false)) {
            Consumer<String, SensorsSnapshotAvro> kafkaConsumer = consumer.get();
            if (kafkaConsumer != null) {
                kafkaConsumer.wakeup();
            }
        }
    }

    private void commit(
            Consumer<String, SensorsSnapshotAvro> kafkaConsumer,
            Map<TopicPartition, OffsetAndMetadata> offsets) {
        if (!offsets.isEmpty()) {
            kafkaConsumer.commitSync(offsets);
            offsets.clear();
        }
    }

    private void close(
            Consumer<String, SensorsSnapshotAvro> kafkaConsumer,
            Map<TopicPartition, OffsetAndMetadata> offsets) {
        try {
            commit(kafkaConsumer, offsets);
        } catch (RuntimeException exception) {
            log.error("Failed to commit snapshot offsets during shutdown", exception);
        } finally {
            kafkaConsumer.close();
            consumer.set(null);
        }
    }
}
