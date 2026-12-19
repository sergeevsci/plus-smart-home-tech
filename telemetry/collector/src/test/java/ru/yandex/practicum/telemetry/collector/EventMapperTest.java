package ru.yandex.practicum.telemetry.collector;

import com.google.protobuf.Timestamp;
import org.junit.jupiter.api.Test;
import ru.yandex.practicum.grpc.telemetry.event.ActionTypeProto;
import ru.yandex.practicum.grpc.telemetry.event.ClimateSensorProto;
import ru.yandex.practicum.grpc.telemetry.event.ConditionOperationProto;
import ru.yandex.practicum.grpc.telemetry.event.ConditionTypeProto;
import ru.yandex.practicum.grpc.telemetry.event.DeviceActionProto;
import ru.yandex.practicum.grpc.telemetry.event.DeviceAddedEventProto;
import ru.yandex.practicum.grpc.telemetry.event.DeviceRemovedEventProto;
import ru.yandex.practicum.grpc.telemetry.event.DeviceTypeProto;
import ru.yandex.practicum.grpc.telemetry.event.HubEventProto;
import ru.yandex.practicum.grpc.telemetry.event.LightSensorProto;
import ru.yandex.practicum.grpc.telemetry.event.MotionSensorProto;
import ru.yandex.practicum.grpc.telemetry.event.ScenarioAddedEventProto;
import ru.yandex.practicum.grpc.telemetry.event.ScenarioConditionProto;
import ru.yandex.practicum.grpc.telemetry.event.ScenarioRemovedEventProto;
import ru.yandex.practicum.grpc.telemetry.event.SensorEventProto;
import ru.yandex.practicum.grpc.telemetry.event.SwitchSensorProto;
import ru.yandex.practicum.grpc.telemetry.event.TemperatureSensorProto;
import ru.yandex.practicum.kafka.telemetry.event.ClimateSensorAvro;
import ru.yandex.practicum.kafka.telemetry.event.DeviceActionAvro;
import ru.yandex.practicum.kafka.telemetry.event.DeviceAddedEventAvro;
import ru.yandex.practicum.kafka.telemetry.event.DeviceRemovedEventAvro;
import ru.yandex.practicum.kafka.telemetry.event.HubEventAvro;
import ru.yandex.practicum.kafka.telemetry.event.LightSensorAvro;
import ru.yandex.practicum.kafka.telemetry.event.MotionSensorAvro;
import ru.yandex.practicum.kafka.telemetry.event.ScenarioAddedEventAvro;
import ru.yandex.practicum.kafka.telemetry.event.ScenarioConditionAvro;
import ru.yandex.practicum.kafka.telemetry.event.ScenarioRemovedEventAvro;
import ru.yandex.practicum.kafka.telemetry.event.SensorEventAvro;
import ru.yandex.practicum.kafka.telemetry.event.SwitchSensorAvro;
import ru.yandex.practicum.kafka.telemetry.event.TemperatureSensorAvro;
import ru.yandex.practicum.telemetry.collector.mapper.HubEventMapper;
import ru.yandex.practicum.telemetry.collector.mapper.SensorEventMapper;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class EventMapperTest {
    private static final Timestamp TIMESTAMP = Timestamp.newBuilder()
            .setSeconds(1722957084)
            .setNanos(157_000_000)
            .build();

    private final SensorEventMapper sensorMapper = new SensorEventMapper();
    private final HubEventMapper hubMapper = new HubEventMapper();

    @Test
    void mapsSensorIdentityTimestampAndPayload() {
        SensorEventProto input = sensorEventBuilder()
                .setLightSensor(LightSensorProto.newBuilder()
                        .setLinkQuality(75)
                        .setLuminosity(59))
                .build();

        SensorEventAvro result = sensorMapper.map(input);

        assertThat(result.getId()).isEqualTo("sensor-1");
        assertThat(result.getHubId()).isEqualTo("hub-1");
        assertThat(result.getTimestamp()).isEqualTo(Instant.parse("2024-08-06T15:11:24.157Z"));
        assertThat(result.getPayload()).isInstanceOf(LightSensorAvro.class);
        assertThat(((LightSensorAvro) result.getPayload()).getLuminosity()).isEqualTo(59);
    }

    @Test
    void mapsEverySensorPayloadType() {
        assertThat(sensorMapper.map(sensorEventBuilder()
                .setMotionSensor(MotionSensorProto.newBuilder()
                        .setLinkQuality(80)
                        .setMotion(true)
                        .setVoltage(220))
                .build()).getPayload()).isInstanceOf(MotionSensorAvro.class);

        assertThat(sensorMapper.map(sensorEventBuilder()
                .setTemperatureSensor(TemperatureSensorProto.newBuilder()
                        .setTemperatureC(21)
                        .setTemperatureF(70))
                .build()).getPayload()).isInstanceOf(TemperatureSensorAvro.class);

        assertThat(sensorMapper.map(sensorEventBuilder()
                .setLightSensor(LightSensorProto.newBuilder()
                        .setLinkQuality(75)
                        .setLuminosity(59))
                .build()).getPayload()).isInstanceOf(LightSensorAvro.class);

        assertThat(sensorMapper.map(sensorEventBuilder()
                .setClimateSensor(ClimateSensorProto.newBuilder()
                        .setTemperatureC(21)
                        .setHumidity(45)
                        .setCo2Level(500))
                .build()).getPayload()).isInstanceOf(ClimateSensorAvro.class);

        assertThat(sensorMapper.map(sensorEventBuilder()
                .setSwitchSensor(SwitchSensorProto.newBuilder().setState(true))
                .build()).getPayload()).isInstanceOf(SwitchSensorAvro.class);
    }

    @Test
    void mapsScenarioCollectionsAndOptionalValues() {
        ScenarioConditionProto numericCondition = ScenarioConditionProto.newBuilder()
                .setSensorId("motion-1")
                .setType(ConditionTypeProto.MOTION)
                .setOperation(ConditionOperationProto.EQUALS)
                .setIntValue(1)
                .build();
        ScenarioConditionProto emptyCondition = ScenarioConditionProto.newBuilder()
                .setSensorId("light-1")
                .setType(ConditionTypeProto.LUMINOSITY)
                .setOperation(ConditionOperationProto.LOWER_THAN)
                .build();
        DeviceActionProto action = DeviceActionProto.newBuilder()
                .setSensorId("switch-1")
                .setType(ActionTypeProto.ACTIVATE)
                .build();
        HubEventProto input = hubEventBuilder()
                .setScenarioAdded(ScenarioAddedEventProto.newBuilder()
                        .setName("night")
                        .addCondition(numericCondition)
                        .addCondition(emptyCondition)
                        .addAction(action))
                .build();

        HubEventAvro result = hubMapper.map(input);
        ScenarioAddedEventAvro payload = (ScenarioAddedEventAvro) result.getPayload();
        ScenarioConditionAvro mappedCondition = payload.getConditions().getFirst();
        DeviceActionAvro mappedAction = payload.getActions().getFirst();

        assertThat(result.getHubId()).isEqualTo("hub-1");
        assertThat(result.getTimestamp()).isEqualTo(Instant.parse("2024-08-06T15:11:24.157Z"));
        assertThat(mappedCondition.getValue()).isEqualTo(1);
        assertThat(payload.getConditions().get(1).getValue()).isNull();
        assertThat(mappedAction.getValue()).isNull();
    }

    @Test
    void mapsEveryHubPayloadType() {
        assertThat(hubMapper.map(hubEventBuilder()
                .setDeviceAdded(DeviceAddedEventProto.newBuilder()
                        .setId("sensor-1")
                        .setType(DeviceTypeProto.LIGHT_SENSOR))
                .build()).getPayload()).isInstanceOf(DeviceAddedEventAvro.class);

        assertThat(hubMapper.map(hubEventBuilder()
                .setDeviceRemoved(DeviceRemovedEventProto.newBuilder().setId("sensor-1"))
                .build()).getPayload()).isInstanceOf(DeviceRemovedEventAvro.class);

        assertThat(hubMapper.map(hubEventBuilder()
                .setScenarioAdded(ScenarioAddedEventProto.newBuilder().setName("night"))
                .build()).getPayload()).isInstanceOf(ScenarioAddedEventAvro.class);

        assertThat(hubMapper.map(hubEventBuilder()
                .setScenarioRemoved(ScenarioRemovedEventProto.newBuilder().setName("night"))
                .build()).getPayload()).isInstanceOf(ScenarioRemovedEventAvro.class);
    }

    private SensorEventProto.Builder sensorEventBuilder() {
        return SensorEventProto.newBuilder()
                .setId("sensor-1")
                .setHubId("hub-1")
                .setTimestamp(TIMESTAMP);
    }

    private HubEventProto.Builder hubEventBuilder() {
        return HubEventProto.newBuilder()
                .setHubId("hub-1")
                .setTimestamp(TIMESTAMP);
    }
}
