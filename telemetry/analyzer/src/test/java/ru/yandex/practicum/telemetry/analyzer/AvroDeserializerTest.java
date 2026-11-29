package ru.yandex.practicum.telemetry.analyzer;

import org.junit.jupiter.api.Test;
import ru.yandex.practicum.kafka.deserializer.HubEventDeserializer;
import ru.yandex.practicum.kafka.deserializer.SensorsSnapshotDeserializer;
import ru.yandex.practicum.kafka.serializer.GeneralAvroSerializer;
import ru.yandex.practicum.kafka.telemetry.event.DeviceRemovedEventAvro;
import ru.yandex.practicum.kafka.telemetry.event.HubEventAvro;
import ru.yandex.practicum.kafka.telemetry.event.SensorsSnapshotAvro;

import java.time.Instant;
import java.util.HashMap;

import static org.assertj.core.api.Assertions.assertThat;

class AvroDeserializerTest {
    private final GeneralAvroSerializer serializer = new GeneralAvroSerializer();

    @Test
    void restoresHubEvent() {
        HubEventAvro event = new HubEventAvro(
                "hub-1",
                Instant.parse("2024-08-06T15:11:24Z"),
                new DeviceRemovedEventAvro("sensor-1")
        );

        HubEventAvro restored = new HubEventDeserializer().deserialize(
                "telemetry.hubs.v1",
                serializer.serialize("telemetry.hubs.v1", event)
        );

        assertThat(restored).isEqualTo(event);
    }

    @Test
    void restoresSnapshot() {
        SensorsSnapshotAvro snapshot = new SensorsSnapshotAvro(
                "hub-1",
                Instant.parse("2024-08-06T15:11:24Z"),
                new HashMap<>()
        );

        SensorsSnapshotAvro restored =
                new SensorsSnapshotDeserializer().deserialize(
                        "telemetry.snapshots.v1",
                        serializer.serialize("telemetry.snapshots.v1", snapshot)
                );

        assertThat(restored).isEqualTo(snapshot);
    }
}
