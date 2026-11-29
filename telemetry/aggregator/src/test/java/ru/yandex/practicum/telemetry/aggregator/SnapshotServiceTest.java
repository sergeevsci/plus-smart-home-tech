package ru.yandex.practicum.telemetry.aggregator;

import org.junit.jupiter.api.Test;
import ru.yandex.practicum.kafka.telemetry.event.SensorEventAvro;
import ru.yandex.practicum.kafka.telemetry.event.SensorsSnapshotAvro;
import ru.yandex.practicum.kafka.telemetry.event.SwitchSensorAvro;
import ru.yandex.practicum.telemetry.aggregator.service.SnapshotService;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class SnapshotServiceTest {
    private final SnapshotService snapshotService = new SnapshotService();

    @Test
    void createsIndependentSnapshotForEachHub() {
        SensorEventAvro firstHubEvent = event(
                "sensor-1",
                "hub-1",
                Instant.parse("2024-08-06T15:11:24Z"),
                true
        );
        SensorEventAvro secondHubEvent = event(
                "sensor-2",
                "hub-2",
                Instant.parse("2024-08-06T15:12:24Z"),
                false
        );

        SensorsSnapshotAvro firstSnapshot =
                snapshotService.updateState(firstHubEvent).orElseThrow();
        SensorsSnapshotAvro secondSnapshot =
                snapshotService.updateState(secondHubEvent).orElseThrow();

        assertThat(firstSnapshot.getHubId()).isEqualTo("hub-1");
        assertThat(firstSnapshot.getSensorsState()).containsOnlyKeys("sensor-1");
        assertThat(secondSnapshot.getHubId()).isEqualTo("hub-2");
        assertThat(secondSnapshot.getSensorsState()).containsOnlyKeys("sensor-2");
    }

    @Test
    void ignoresOlderSensorState() {
        snapshotService.updateState(event(
                "sensor-1",
                "hub-1",
                Instant.parse("2024-08-06T15:12:24Z"),
                true
        ));

        Optional<SensorsSnapshotAvro> result = snapshotService.updateState(event(
                "sensor-1",
                "hub-1",
                Instant.parse("2024-08-06T15:11:24Z"),
                false
        ));

        assertThat(result).isEmpty();
    }

    @Test
    void ignoresNewerEventWhenReadingsDidNotChange() {
        snapshotService.updateState(event(
                "sensor-1",
                "hub-1",
                Instant.parse("2024-08-06T15:11:24Z"),
                true
        ));

        Optional<SensorsSnapshotAvro> result = snapshotService.updateState(event(
                "sensor-1",
                "hub-1",
                Instant.parse("2024-08-06T15:12:24Z"),
                true
        ));

        assertThat(result).isEmpty();
    }

    @Test
    void updatesSnapshotWhenReadingsChange() {
        snapshotService.updateState(event(
                "sensor-1",
                "hub-1",
                Instant.parse("2024-08-06T15:11:24Z"),
                false
        ));
        Instant updateTime = Instant.parse("2024-08-06T15:12:24Z");

        SensorsSnapshotAvro result = snapshotService.updateState(event(
                "sensor-1",
                "hub-1",
                updateTime,
                true
        )).orElseThrow();

        assertThat(result.getTimestamp()).isEqualTo(updateTime);
        assertThat(result.getSensorsState().get("sensor-1").getTimestamp())
                .isEqualTo(updateTime);
        assertThat((SwitchSensorAvro) result.getSensorsState().get("sensor-1").getData())
                .extracting(SwitchSensorAvro::getState)
                .isEqualTo(true);
    }

    private SensorEventAvro event(
            String sensorId,
            String hubId,
            Instant timestamp,
            boolean state) {
        return new SensorEventAvro(
                sensorId,
                hubId,
                timestamp,
                new SwitchSensorAvro(state)
        );
    }
}
