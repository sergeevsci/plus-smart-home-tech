package ru.yandex.practicum.telemetry.analyzer.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.yandex.practicum.kafka.telemetry.event.ClimateSensorAvro;
import ru.yandex.practicum.kafka.telemetry.event.ConditionOperationAvro;
import ru.yandex.practicum.kafka.telemetry.event.ConditionTypeAvro;
import ru.yandex.practicum.kafka.telemetry.event.LightSensorAvro;
import ru.yandex.practicum.kafka.telemetry.event.MotionSensorAvro;
import ru.yandex.practicum.kafka.telemetry.event.SensorStateAvro;
import ru.yandex.practicum.kafka.telemetry.event.SensorsSnapshotAvro;
import ru.yandex.practicum.kafka.telemetry.event.SwitchSensorAvro;
import ru.yandex.practicum.kafka.telemetry.event.TemperatureSensorAvro;
import ru.yandex.practicum.telemetry.analyzer.model.Condition;
import ru.yandex.practicum.telemetry.analyzer.model.Scenario;
import ru.yandex.practicum.telemetry.analyzer.model.ScenarioCondition;
import ru.yandex.practicum.telemetry.analyzer.repository.ScenarioRepository;

import java.util.OptionalInt;

@Service
public class SnapshotAnalyzer {
    private final ScenarioRepository scenarioRepository;
    private final HubRouterClient hubRouterClient;

    public SnapshotAnalyzer(
            ScenarioRepository scenarioRepository,
            HubRouterClient hubRouterClient) {
        this.scenarioRepository = scenarioRepository;
        this.hubRouterClient = hubRouterClient;
    }

    @Transactional(readOnly = true)
    public void analyze(SensorsSnapshotAvro snapshot) {
        scenarioRepository.findByHubId(snapshot.getHubId()).stream()
                .filter(scenario -> matches(scenario, snapshot))
                .flatMap(scenario -> scenario.getActions().stream()
                        .map(action -> new ScenarioActionCommand(
                                scenario,
                                action
                        )))
                .forEach(command -> hubRouterClient.send(
                        command.scenario(),
                        command.action(),
                        snapshot.getTimestamp()
                ));
    }

    boolean matches(Scenario scenario, SensorsSnapshotAvro snapshot) {
        return scenario.getConditions().stream()
                .allMatch(condition -> matches(condition, snapshot));
    }

    private boolean matches(
            ScenarioCondition scenarioCondition,
            SensorsSnapshotAvro snapshot) {
        SensorStateAvro state = snapshot.getSensorsState()
                .get(scenarioCondition.getSensor().getId());
        if (state == null) {
            return false;
        }

        Condition condition = scenarioCondition.getCondition();
        OptionalInt actual = value(condition.getType(), state.getData());
        if (actual.isEmpty()) {
            return false;
        }

        return compare(
                actual.getAsInt(),
                condition.getValue(),
                condition.getOperation()
        );
    }

    private OptionalInt value(ConditionTypeAvro type, Object data) {
        return switch (type) {
            case MOTION -> data instanceof MotionSensorAvro sensor
                    ? OptionalInt.of(sensor.getMotion() ? 1 : 0)
                    : OptionalInt.empty();
            case LUMINOSITY -> data instanceof LightSensorAvro sensor
                    ? OptionalInt.of(sensor.getLuminosity())
                    : OptionalInt.empty();
            case SWITCH -> data instanceof SwitchSensorAvro sensor
                    ? OptionalInt.of(sensor.getState() ? 1 : 0)
                    : OptionalInt.empty();
            case TEMPERATURE -> temperature(data);
            case CO2LEVEL -> data instanceof ClimateSensorAvro sensor
                    ? OptionalInt.of(sensor.getCo2Level())
                    : OptionalInt.empty();
            case HUMIDITY -> data instanceof ClimateSensorAvro sensor
                    ? OptionalInt.of(sensor.getHumidity())
                    : OptionalInt.empty();
        };
    }

    private OptionalInt temperature(Object data) {
        if (data instanceof TemperatureSensorAvro sensor) {
            return OptionalInt.of(sensor.getTemperatureC());
        }
        if (data instanceof ClimateSensorAvro sensor) {
            return OptionalInt.of(sensor.getTemperatureC());
        }
        return OptionalInt.empty();
    }

    private boolean compare(
            int actual,
            int expected,
            ConditionOperationAvro operation) {
        return switch (operation) {
            case EQUALS -> actual == expected;
            case GREATER_THAN -> actual > expected;
            case LOWER_THAN -> actual < expected;
        };
    }

    private record ScenarioActionCommand(
            Scenario scenario,
            ru.yandex.practicum.telemetry.analyzer.model.ScenarioAction action) {
    }
}
