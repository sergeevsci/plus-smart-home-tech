package ru.yandex.practicum.telemetry.aggregator.kafka;

import jakarta.annotation.PreDestroy;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.OffsetAndMetadata;
import org.apache.kafka.clients.producer.Producer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.errors.WakeupException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import ru.yandex.practicum.kafka.telemetry.event.SensorEventAvro;
import ru.yandex.practicum.kafka.telemetry.event.SensorsSnapshotAvro;
import ru.yandex.practicum.telemetry.aggregator.config.AggregatorKafkaProperties;
import ru.yandex.practicum.telemetry.aggregator.service.SnapshotService;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

@Component
public class AggregationStarter {
    private static final Logger log = LoggerFactory.getLogger(AggregationStarter.class);

    private final Consumer<String, SensorEventAvro> consumer;
    private final Producer<String, SensorsSnapshotAvro> producer;
    private final SnapshotService snapshotService;
    private final AggregatorKafkaProperties properties;
    private final AtomicBoolean running = new AtomicBoolean(true);

    public AggregationStarter(
            Consumer<String, SensorEventAvro> consumer,
            Producer<String, SensorsSnapshotAvro> producer,
            SnapshotService snapshotService,
            AggregatorKafkaProperties properties) {
        this.consumer = consumer;
        this.producer = producer;
        this.snapshotService = snapshotService;
        this.properties = properties;
    }

    public void start() {
        Map<TopicPartition, OffsetAndMetadata> processedOffsets = new HashMap<>();

        try {
            consumer.subscribe(List.of(properties.topics().sensors()));

            while (running.get()) {
                for (ConsumerRecord<String, SensorEventAvro> record
                        : consumer.poll(properties.pollTimeout())) {
                    process(record);
                    processedOffsets.put(
                            new TopicPartition(record.topic(), record.partition()),
                            new OffsetAndMetadata(record.offset() + 1)
                    );
                }

                if (!processedOffsets.isEmpty()) {
                    producer.flush();
                }
                commitProcessedOffsets(processedOffsets);
            }
        } catch (WakeupException exception) {
            if (running.get()) {
                log.error("Unexpected interruption of the Kafka consumer", exception);
            }
        } catch (RuntimeException exception) {
            log.error("Failed to process sensor events", exception);
        } finally {
            running.set(false);
            close(processedOffsets);
        }
    }

    @PreDestroy
    public void stop() {
        if (running.getAndSet(false)) {
            consumer.wakeup();
        }
    }

    private void process(ConsumerRecord<String, SensorEventAvro> record) {
        Optional<SensorsSnapshotAvro> updatedSnapshot =
                snapshotService.updateState(record.value());

        if (updatedSnapshot.isEmpty()) {
            return;
        }

        SensorsSnapshotAvro snapshot = updatedSnapshot.get();
        ProducerRecord<String, SensorsSnapshotAvro> snapshotRecord = new ProducerRecord<>(
                properties.topics().snapshots(),
                null,
                snapshot.getTimestamp().toEpochMilli(),
                snapshot.getHubId(),
                snapshot
        );
        try {
            producer.send(snapshotRecord, (metadata, exception) -> {
                if (exception != null) {
                    log.error("Failed to publish sensors snapshot", exception);
                }
            });
        } catch (RuntimeException exception) {
            log.error("Failed to queue sensors snapshot", exception);
        }
    }

    private void commitProcessedOffsets(
            Map<TopicPartition, OffsetAndMetadata> processedOffsets) {
        if (processedOffsets.isEmpty()) {
            return;
        }

        consumer.commitSync(processedOffsets);
        processedOffsets.clear();
    }

    private void close(Map<TopicPartition, OffsetAndMetadata> processedOffsets) {
        try {
            producer.flush();
            commitProcessedOffsets(processedOffsets);
        } catch (RuntimeException exception) {
            log.error("Failed to flush Kafka state during shutdown", exception);
        } finally {
            try {
                log.info("Closing Kafka consumer");
                consumer.close();
            } finally {
                log.info("Closing Kafka producer");
                producer.close();
            }
        }
    }
}
