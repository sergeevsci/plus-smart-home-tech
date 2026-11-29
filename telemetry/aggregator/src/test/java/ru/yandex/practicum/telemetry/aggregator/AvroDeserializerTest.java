package ru.yandex.practicum.telemetry.aggregator;

import org.junit.jupiter.api.Test;
import ru.yandex.practicum.kafka.deserializer.SensorEventDeserializer;
import ru.yandex.practicum.kafka.serializer.GeneralAvroSerializer;
import ru.yandex.practicum.kafka.telemetry.event.SensorEventAvro;
import ru.yandex.practicum.kafka.telemetry.event.SwitchSensorAvro;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class AvroDeserializerTest {

    @Test
    void restoresSensorEventFromBinaryAvro() {
        SensorEventAvro source = new SensorEventAvro(
                "sensor-1",
                "hub-1",
                Instant.parse("2024-08-06T15:11:24.157Z"),
                new SwitchSensorAvro(true)
        );
        byte[] bytes = new GeneralAvroSerializer()
                .serialize("telemetry.sensors.v1", source);

        SensorEventAvro restored = new SensorEventDeserializer()
                .deserialize("telemetry.sensors.v1", bytes);

        assertThat(restored).isEqualTo(source);
    }

    @Test
    void preservesKafkaNullValues() {
        assertThat(new SensorEventDeserializer()
                .deserialize("telemetry.sensors.v1", null))
                .isNull();
    }
}
