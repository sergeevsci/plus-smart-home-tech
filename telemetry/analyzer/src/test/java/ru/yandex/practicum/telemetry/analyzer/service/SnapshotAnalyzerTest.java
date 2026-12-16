package ru.yandex.practicum.telemetry.analyzer.service;

import org.junit.jupiter.api.Test;
import ru.yandex.practicum.kafka.telemetry.event.ActionTypeAvro;
import ru.yandex.practicum.kafka.telemetry.event.ConditionOperationAvro;
import ru.yandex.practicum.kafka.telemetry.event.ConditionTypeAvro;
import ru.yandex.practicum.kafka.telemetry.event.SensorStateAvro;
import ru.yandex.practicum.kafka.telemetry.event.SensorsSnapshotAvro;
import ru.yandex.practicum.kafka.telemetry.event.SwitchSensorAvro;
import ru.yandex.practicum.telemetry.analyzer.model.Action;
import ru.yandex.practicum.telemetry.analyzer.model.Condition;
import ru.yandex.practicum.telemetry.analyzer.model.Scenario;
import ru.yandex.practicum.telemetry.analyzer.model.Sensor;
import ru.yandex.practicum.telemetry.analyzer.repository.ScenarioRepository;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SnapshotAnalyzerTest {
    private final ScenarioRepository scenarioRepository =
            mock(ScenarioRepository.class);
    private final HubRouterClient hubRouterClient = mock(HubRouterClient.class);
    private final SnapshotAnalyzer analyzer =
            new SnapshotAnalyzer(scenarioRepository, hubRouterClient);

    @Test
    void sendsAllActionsWhenEveryConditionMatches() {
        Scenario scenario = scenario(true);
        SensorsSnapshotAvro snapshot = snapshot(true);
        when(scenarioRepository.findByHubId("hub-1"))
                .thenReturn(List.of(scenario));

        analyzer.analyze(snapshot);

        verify(hubRouterClient).send(
                any(Scenario.class),
                any(),
                any(Instant.class)
        );
    }

    @Test
    void doesNotSendActionsWhenConditionDoesNotMatch() {
        Scenario scenario = scenario(true);
        when(scenarioRepository.findByHubId("hub-1"))
                .thenReturn(List.of(scenario));

        analyzer.analyze(snapshot(false));

        verify(hubRouterClient, never()).send(any(), any(), any());
    }

    @Test
    void doesNotSendActionsWhenSensorStateIsMissing() {
        Scenario scenario = scenario(true);
        when(scenarioRepository.findByHubId("hub-1"))
                .thenReturn(List.of(scenario));
        SensorsSnapshotAvro snapshot = new SensorsSnapshotAvro(
                "hub-1",
                Instant.parse("2024-08-06T15:11:24Z"),
                new HashMap<>()
        );

        analyzer.analyze(snapshot);

        verify(hubRouterClient, never()).send(any(), any(), any());
    }

    private Scenario scenario(boolean expectedState) {
        Sensor conditionSensor = new Sensor("switch-1", "hub-1");
        Scenario scenario = new Scenario("hub-1", "Turn on light");
        scenario.addCondition(
                conditionSensor,
                new Condition(
                        ConditionTypeAvro.SWITCH,
                        ConditionOperationAvro.EQUALS,
                        expectedState ? 1 : 0
                )
        );
        scenario.addAction(
                new Sensor("light-1", "hub-1"),
                new Action(ActionTypeAvro.ACTIVATE, null)
        );
        return scenario;
    }

    private SensorsSnapshotAvro snapshot(boolean state) {
        HashMap<String, SensorStateAvro> states = new HashMap<>();
        states.put(
                "switch-1",
                new SensorStateAvro(
                        Instant.parse("2024-08-06T15:11:24Z"),
                        new SwitchSensorAvro(state)
                )
        );
        return new SensorsSnapshotAvro(
                "hub-1",
                Instant.parse("2024-08-06T15:11:24Z"),
                states
        );
    }
}
