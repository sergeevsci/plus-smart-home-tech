package ru.yandex.practicum.telemetry.analyzer.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.yandex.practicum.kafka.telemetry.event.DeviceActionAvro;
import ru.yandex.practicum.kafka.telemetry.event.DeviceAddedEventAvro;
import ru.yandex.practicum.kafka.telemetry.event.DeviceRemovedEventAvro;
import ru.yandex.practicum.kafka.telemetry.event.HubEventAvro;
import ru.yandex.practicum.kafka.telemetry.event.ScenarioAddedEventAvro;
import ru.yandex.practicum.kafka.telemetry.event.ScenarioConditionAvro;
import ru.yandex.practicum.kafka.telemetry.event.ScenarioRemovedEventAvro;
import ru.yandex.practicum.telemetry.analyzer.model.Action;
import ru.yandex.practicum.telemetry.analyzer.model.Condition;
import ru.yandex.practicum.telemetry.analyzer.model.Scenario;
import ru.yandex.practicum.telemetry.analyzer.model.Sensor;
import ru.yandex.practicum.telemetry.analyzer.repository.ScenarioActionRepository;
import ru.yandex.practicum.telemetry.analyzer.repository.ScenarioConditionRepository;
import ru.yandex.practicum.telemetry.analyzer.repository.ScenarioRepository;
import ru.yandex.practicum.telemetry.analyzer.repository.SensorRepository;

@Service
public class HubEventService {
    private final SensorRepository sensorRepository;
    private final ScenarioRepository scenarioRepository;
    private final ScenarioConditionRepository scenarioConditionRepository;
    private final ScenarioActionRepository scenarioActionRepository;

    public HubEventService(
            SensorRepository sensorRepository,
            ScenarioRepository scenarioRepository,
            ScenarioConditionRepository scenarioConditionRepository,
            ScenarioActionRepository scenarioActionRepository) {
        this.sensorRepository = sensorRepository;
        this.scenarioRepository = scenarioRepository;
        this.scenarioConditionRepository = scenarioConditionRepository;
        this.scenarioActionRepository = scenarioActionRepository;
    }

    @Transactional
    public void process(HubEventAvro event) {
        Object payload = event.getPayload();

        if (payload instanceof DeviceAddedEventAvro addedEvent) {
            addSensor(event.getHubId(), addedEvent);
        } else if (payload instanceof DeviceRemovedEventAvro removedEvent) {
            removeSensor(event.getHubId(), removedEvent);
        } else if (payload instanceof ScenarioAddedEventAvro addedEvent) {
            saveScenario(event.getHubId(), addedEvent);
        } else if (payload instanceof ScenarioRemovedEventAvro removedEvent) {
            removeScenario(event.getHubId(), removedEvent);
        } else {
            throw new IllegalArgumentException(
                    "Unsupported hub event payload: " + payload.getClass()
            );
        }
    }

    private void addSensor(String hubId, DeviceAddedEventAvro event) {
        sensorRepository.findById(event.getId())
                .ifPresentOrElse(
                        sensor -> {
                            if (!sensor.getHubId().equals(hubId)) {
                                throw new IllegalArgumentException(
                                        "Sensor belongs to another hub: "
                                                + event.getId()
                                );
                            }
                        },
                        () -> sensorRepository.save(
                                new Sensor(event.getId(), hubId)
                        )
                );
    }

    private void removeSensor(String hubId, DeviceRemovedEventAvro event) {
        sensorRepository.findByIdAndHubId(event.getId(), hubId)
                .ifPresent(sensor -> {
                    scenarioConditionRepository.deleteBySensorId(sensor.getId());
                    scenarioActionRepository.deleteBySensorId(sensor.getId());
                    sensorRepository.delete(sensor);
                });
    }

    private void saveScenario(String hubId, ScenarioAddedEventAvro event) {
        scenarioRepository.findByHubIdAndName(hubId, event.getName())
                .ifPresent(scenarioRepository::delete);
        scenarioRepository.flush();

        Scenario scenario = new Scenario(hubId, event.getName());
        for (ScenarioConditionAvro source : event.getConditions()) {
            Sensor sensor = sensor(hubId, source.getSensorId());
            scenario.addCondition(
                    sensor,
                    new Condition(
                            source.getType(),
                            source.getOperation(),
                            integerValue(source.getValue())
                    )
            );
        }
        for (DeviceActionAvro source : event.getActions()) {
            Sensor sensor = sensor(hubId, source.getSensorId());
            scenario.addAction(
                    sensor,
                    new Action(source.getType(), source.getValue())
            );
        }
        scenarioRepository.save(scenario);
    }

    private void removeScenario(
            String hubId,
            ScenarioRemovedEventAvro event) {
        scenarioRepository.findByHubIdAndName(hubId, event.getName())
                .ifPresent(scenarioRepository::delete);
    }

    private Sensor sensor(String hubId, String sensorId) {
        return sensorRepository.findByIdAndHubId(sensorId, hubId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Unknown sensor " + sensorId + " for hub " + hubId
                ));
    }

    private int integerValue(Object value) {
        if (value instanceof Boolean bool) {
            return bool ? 1 : 0;
        }
        if (value instanceof Number number) {
            return number.intValue();
        }
        throw new IllegalArgumentException("Condition has no value");
    }
}
