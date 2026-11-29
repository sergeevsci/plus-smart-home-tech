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
import ru.yandex.practicum.telemetry.analyzer.service.SnapshotAnalyzer;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

@Component
public class SnapshotProcessor {
    private static final Logger log =
            LoggerFactory.getLogger(SnapshotProcessor.class);

    private final Consumer<String, SensorsSnapshotAvro> consumer;
    private final SnapshotAnalyzer snapshotAnalyzer;
    private final AnalyzerKafkaProperties properties;
    private final AtomicBoolean running = new AtomicBoolean(true);

    public SnapshotProcessor(
            Consumer<String, SensorsSnapshotAvro> consumer,
            SnapshotAnalyzer snapshotAnalyzer,
            AnalyzerKafkaProperties properties) {
        this.consumer = consumer;
        this.snapshotAnalyzer = snapshotAnalyzer;
        this.properties = properties;
    }

    public void start() {
        Map<TopicPartition, OffsetAndMetadata> offsets = new HashMap<>();
        try {
            consumer.subscribe(List.of(properties.topics().snapshots()));
            while (running.get()) {
                for (ConsumerRecord<String, SensorsSnapshotAvro> record
                        : consumer.poll(properties.pollTimeout())) {
                    snapshotAnalyzer.analyze(record.value());
                    offsets.put(
                            new TopicPartition(record.topic(), record.partition()),
                            new OffsetAndMetadata(record.offset() + 1)
                    );
                }
                commit(offsets);
            }
        } catch (WakeupException exception) {
            if (running.get()) {
                log.error("Unexpected interruption of snapshot consumer", exception);
            }
        } catch (RuntimeException exception) {
            log.error("Failed to process sensors snapshot", exception);
        } finally {
            running.set(false);
            close(offsets);
        }
    }

    @PreDestroy
    public void stop() {
        if (running.getAndSet(false)) {
            consumer.wakeup();
        }
    }

    private void commit(Map<TopicPartition, OffsetAndMetadata> offsets) {
        if (!offsets.isEmpty()) {
            consumer.commitSync(offsets);
            offsets.clear();
        }
    }

    private void close(Map<TopicPartition, OffsetAndMetadata> offsets) {
        try {
            commit(offsets);
        } catch (RuntimeException exception) {
            log.error("Failed to commit snapshot offsets during shutdown", exception);
        } finally {
            consumer.close();
        }
    }
}
