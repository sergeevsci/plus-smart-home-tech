package ru.yandex.practicum.telemetry.analyzer.model;

import java.io.Serializable;
import java.util.Objects;

public class ScenarioActionId implements Serializable {
    private Long scenario;
    private String sensor;
    private Long action;

    public ScenarioActionId() {
    }

    @Override
    public boolean equals(Object object) {
        if (this == object) {
            return true;
        }
        if (!(object instanceof ScenarioActionId that)) {
            return false;
        }
        return Objects.equals(scenario, that.scenario)
                && Objects.equals(sensor, that.sensor)
                && Objects.equals(action, that.action);
    }

    @Override
    public int hashCode() {
        return Objects.hash(scenario, sensor, action);
    }
}
