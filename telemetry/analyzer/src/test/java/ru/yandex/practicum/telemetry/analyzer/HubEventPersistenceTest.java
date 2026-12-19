package ru.yandex.practicum.telemetry.analyzer;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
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
import ru.yandex.practicum.telemetry.analyzer.repository.ScenarioRepository;
import ru.yandex.practicum.telemetry.analyzer.service.HubEventService;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = {
        "spring.sql.init.mode=never",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:analyzer;MODE=PostgreSQL;NON_KEYWORDS=VALUE",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password="
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(HubEventService.class)
class HubEventPersistenceTest {
    @Autowired
    private HubEventService hubEventService;

    @Autowired
    private ScenarioRepository scenarioRepository;

    @Test
    void persistsAndLoadsCompleteScenario() {
        addSensor("temperature-1");
        addSensor("heater-1");
        hubEventService.process(new HubEventAvro(
                "hub-1",
                Instant.now(),
                new ScenarioAddedEventAvro(
                        "Warm floor",
                        List.of(new ScenarioConditionAvro(
                                "temperature-1",
                                ConditionTypeAvro.TEMPERATURE,
                                ConditionOperationAvro.LOWER_THAN,
                                15
                        )),
                        List.of(new DeviceActionAvro(
                                "heater-1",
                                ActionTypeAvro.ACTIVATE,
                                null
                        ))
                )
        ));

        Scenario scenario = scenarioRepository.findByHubId("hub-1")
                .getFirst();

        assertThat(scenario.getName()).isEqualTo("Warm floor");
        assertThat(scenario.getConditions()).hasSize(1);
        assertThat(scenario.getActions()).hasSize(1);
    }

    private void addSensor(String id) {
        hubEventService.process(new HubEventAvro(
                "hub-1",
                Instant.now(),
                new DeviceAddedEventAvro(id, DeviceTypeAvro.SWITCH_SENSOR)
        ));
    }
}
