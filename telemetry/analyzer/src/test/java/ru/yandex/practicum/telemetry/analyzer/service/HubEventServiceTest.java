package ru.yandex.practicum.telemetry.analyzer.service;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import ru.yandex.practicum.kafka.telemetry.event.ActionTypeAvro;
import ru.yandex.practicum.kafka.telemetry.event.ConditionOperationAvro;
import ru.yandex.practicum.kafka.telemetry.event.ConditionTypeAvro;
import ru.yandex.practicum.kafka.telemetry.event.DeviceActionAvro;
import ru.yandex.practicum.kafka.telemetry.event.DeviceAddedEventAvro;
import ru.yandex.practicum.kafka.telemetry.event.DeviceTypeAvro;
import ru.yandex.practicum.kafka.telemetry.event.HubEventAvro;
import ru.yandex.practicum.kafka.telemetry.event.ScenarioAddedEventAvro;
import ru.yandex.practicum.kafka.telemetry.event.ScenarioConditionAvro;
import ru.yandex.practicum.telemetry.analyzer.model.Scenario;
import ru.yandex.practicum.telemetry.analyzer.model.Sensor;
import ru.yandex.practicum.telemetry.analyzer.repository.ScenarioActionRepository;
import ru.yandex.practicum.telemetry.analyzer.repository.ScenarioConditionRepository;
import ru.yandex.practicum.telemetry.analyzer.repository.ScenarioRepository;
import ru.yandex.practicum.telemetry.analyzer.repository.SensorRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class HubEventServiceTest {
    private final SensorRepository sensorRepository =
            mock(SensorRepository.class);
    private final ScenarioRepository scenarioRepository =
            mock(ScenarioRepository.class);
    private final HubEventService service = new HubEventService(
            sensorRepository,
            scenarioRepository,
            mock(ScenarioConditionRepository.class),
            mock(ScenarioActionRepository.class)
    );

    @Test
    void storesNewSensor() {
        when(sensorRepository.findById("sensor-1"))
                .thenReturn(Optional.empty());
        HubEventAvro event = new HubEventAvro(
                "hub-1",
                Instant.now(),
                new DeviceAddedEventAvro(
                        "sensor-1",
                        DeviceTypeAvro.SWITCH_SENSOR
                )
        );

        service.process(event);

        ArgumentCaptor<Sensor> captor = ArgumentCaptor.forClass(Sensor.class);
        verify(sensorRepository).save(captor.capture());
        assertThat(captor.getValue().getId()).isEqualTo("sensor-1");
        assertThat(captor.getValue().getHubId()).isEqualTo("hub-1");
    }

    @Test
    void replacesScenarioWithConditionsAndActions() {
        Sensor conditionSensor = new Sensor("sensor-1", "hub-1");
        Sensor actionSensor = new Sensor("device-1", "hub-1");
        when(scenarioRepository.findByHubIdAndName("hub-1", "Warm floor"))
                .thenReturn(Optional.empty());
        when(sensorRepository.findByIdAndHubId("sensor-1", "hub-1"))
                .thenReturn(Optional.of(conditionSensor));
        when(sensorRepository.findByIdAndHubId("device-1", "hub-1"))
                .thenReturn(Optional.of(actionSensor));
        ScenarioAddedEventAvro payload = new ScenarioAddedEventAvro(
                "Warm floor",
                List.of(new ScenarioConditionAvro(
                        "sensor-1",
                        ConditionTypeAvro.TEMPERATURE,
                        ConditionOperationAvro.LOWER_THAN,
                        15
                )),
                List.of(new DeviceActionAvro(
                        "device-1",
                        ActionTypeAvro.ACTIVATE,
                        null
                ))
        );

        service.process(new HubEventAvro(
                "hub-1",
                Instant.now(),
                payload
        ));

        ArgumentCaptor<Scenario> captor =
                ArgumentCaptor.forClass(Scenario.class);
        verify(scenarioRepository).save(captor.capture());
        assertThat(captor.getValue().getConditions()).hasSize(1);
        assertThat(captor.getValue().getActions()).hasSize(1);
    }
}
