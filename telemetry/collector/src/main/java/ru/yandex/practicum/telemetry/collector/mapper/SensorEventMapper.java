package ru.yandex.practicum.telemetry.collector.mapper;

import com.google.protobuf.Timestamp;
import org.springframework.stereotype.Component;
import ru.yandex.practicum.grpc.telemetry.event.ClimateSensorProto;
import ru.yandex.practicum.grpc.telemetry.event.LightSensorProto;
import ru.yandex.practicum.grpc.telemetry.event.MotionSensorProto;
import ru.yandex.practicum.grpc.telemetry.event.SensorEventProto;
import ru.yandex.practicum.grpc.telemetry.event.SwitchSensorProto;
import ru.yandex.practicum.grpc.telemetry.event.TemperatureSensorProto;
import ru.yandex.practicum.kafka.telemetry.event.ClimateSensorAvro;
import ru.yandex.practicum.kafka.telemetry.event.LightSensorAvro;
import ru.yandex.practicum.kafka.telemetry.event.MotionSensorAvro;
import ru.yandex.practicum.kafka.telemetry.event.SensorEventAvro;
import ru.yandex.practicum.kafka.telemetry.event.SwitchSensorAvro;
import ru.yandex.practicum.kafka.telemetry.event.TemperatureSensorAvro;

import java.time.Instant;

@Component
public class SensorEventMapper {
    public SensorEventAvro map(SensorEventProto event) {
        Object payload = switch (event.getPayloadCase()) {
            case LIGHT_SENSOR -> mapLight(event.getLightSensor());
            case TEMPERATURE_SENSOR -> mapTemperature(event.getTemperatureSensor());
            case SWITCH_SENSOR -> mapSwitch(event.getSwitchSensor());
            case CLIMATE_SENSOR -> mapClimate(event.getClimateSensor());
            case MOTION_SENSOR -> mapMotion(event.getMotionSensor());
            case PAYLOAD_NOT_SET -> throw new IllegalArgumentException("Sensor event payload is required");
        };

        return new SensorEventAvro(
                event.getId(),
                event.getHubId(),
                toInstant(event.getTimestamp()),
                payload
        );
    }

    private LightSensorAvro mapLight(LightSensorProto event) {
        return new LightSensorAvro(event.getLinkQuality(), event.getLuminosity());
    }

    private TemperatureSensorAvro mapTemperature(TemperatureSensorProto event) {
        return new TemperatureSensorAvro(event.getTemperatureC(), event.getTemperatureF());
    }

    private SwitchSensorAvro mapSwitch(SwitchSensorProto event) {
        return new SwitchSensorAvro(event.getState());
    }

    private ClimateSensorAvro mapClimate(ClimateSensorProto event) {
        return new ClimateSensorAvro(event.getTemperatureC(), event.getHumidity(), event.getCo2Level());
    }

    private MotionSensorAvro mapMotion(MotionSensorProto event) {
        return new MotionSensorAvro(event.getLinkQuality(), event.getMotion(), event.getVoltage());
    }

    private Instant toInstant(Timestamp timestamp) {
        return Instant.ofEpochSecond(timestamp.getSeconds(), timestamp.getNanos());
    }
}
