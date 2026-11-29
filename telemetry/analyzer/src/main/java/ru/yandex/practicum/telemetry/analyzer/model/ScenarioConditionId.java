package ru.yandex.practicum.telemetry.analyzer.model;

import java.io.Serializable;
import java.util.Objects;

public class ScenarioConditionId implements Serializable {
    private Long scenario;
    private String sensor;
    private Long condition;

    public ScenarioConditionId() {
    }

    @Override
    public boolean equals(Object object) {
        if (this == object) {
            return true;
        }
        if (!(object instanceof ScenarioConditionId that)) {
            return false;
        }
        return Objects.equals(scenario, that.scenario)
                && Objects.equals(sensor, that.sensor)
                && Objects.equals(condition, that.condition);
    }

    @Override
    public int hashCode() {
        return Objects.hash(scenario, sensor, condition);
    }
}
