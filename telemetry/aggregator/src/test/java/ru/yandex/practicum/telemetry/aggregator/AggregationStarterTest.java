package ru.yandex.practicum.telemetry.aggregator;

import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.producer.Producer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.errors.WakeupException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import ru.yandex.practicum.kafka.telemetry.event.SensorEventAvro;
import ru.yandex.practicum.kafka.telemetry.event.SensorsSnapshotAvro;
import ru.yandex.practicum.kafka.telemetry.event.SwitchSensorAvro;
import ru.yandex.practicum.telemetry.aggregator.config.AggregatorKafkaProperties;
import ru.yandex.practicum.telemetry.aggregator.kafka.AggregationStarter;
import ru.yandex.practicum.telemetry.aggregator.service.SnapshotService;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SuppressWarnings("unchecked")
class AggregationStarterTest {

    @Test
    void consumesEventPublishesSnapshotAndClosesKafkaClients() {
        Consumer<String, SensorEventAvro> consumer = mock(Consumer.class);
        Producer<String, SensorsSnapshotAvro> producer = mock(Producer.class);
        AggregatorKafkaProperties properties = properties();
        SensorEventAvro event = new SensorEventAvro(
                "sensor-1",
                "hub-1",
                Instant.parse("2024-08-06T15:11:24Z"),
                new SwitchSensorAvro(true)
        );
        TopicPartition partition = new TopicPartition("sensors-topic", 0);
        ConsumerRecord<String, SensorEventAvro> eventRecord =
                new ConsumerRecord<>("sensors-topic", 0, 7, "hub-1", event);
        ConsumerRecords<String, SensorEventAvro> records =
                new ConsumerRecords<>(Map.of(partition, List.of(eventRecord)));
        AtomicReference<AggregationStarter> starterReference = new AtomicReference<>();

        when(consumer.poll(Duration.ofMillis(100)))
                .thenReturn(records)
                .thenAnswer(invocation -> {
                    starterReference.get().stop();
                    throw new WakeupException();
                });
        when(producer.send(any(ProducerRecord.class)))
                .thenReturn(CompletableFuture.completedFuture(null));
        AggregationStarter starter = new AggregationStarter(
                consumer,
                producer,
                new SnapshotService(),
                properties
        );
        starterReference.set(starter);

        starter.start();

        ArgumentCaptor<ProducerRecord<String, SensorsSnapshotAvro>> recordCaptor =
                ArgumentCaptor.forClass(ProducerRecord.class);
        verify(consumer).subscribe(List.of("sensors-topic"));
        verify(producer).send(recordCaptor.capture(), any());
        verify(consumer).commitSync(any(Map.class));
        verify(producer, times(2)).flush();
        verify(consumer).close();
        verify(producer).close();

        ProducerRecord<String, SensorsSnapshotAvro> snapshotRecord =
                recordCaptor.getValue();
        assertThat(snapshotRecord.topic()).isEqualTo("snapshots-topic");
        assertThat(snapshotRecord.key()).isEqualTo("hub-1");
        assertThat(snapshotRecord.timestamp())
                .isEqualTo(event.getTimestamp().toEpochMilli());
    }

    private AggregatorKafkaProperties properties() {
        return new AggregatorKafkaProperties(
                "localhost:9092",
                Duration.ofMillis(100),
                new AggregatorKafkaProperties.Consumer("aggregator-test"),
                new AggregatorKafkaProperties.Topics(
                        "sensors-topic",
                        "snapshots-topic"
                )
        );
    }
}
