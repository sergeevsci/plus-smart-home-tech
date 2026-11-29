package ru.yandex.practicum.telemetry.analyzer.service;

import com.google.protobuf.Timestamp;
import net.devh.boot.grpc.client.inject.GrpcClient;
import org.springframework.stereotype.Service;
import ru.yandex.practicum.grpc.telemetry.event.ActionTypeProto;
import ru.yandex.practicum.grpc.telemetry.event.DeviceActionProto;
import ru.yandex.practicum.grpc.telemetry.event.DeviceActionRequest;
import ru.yandex.practicum.grpc.telemetry.hubrouter.HubRouterControllerGrpc.HubRouterControllerBlockingStub;
import ru.yandex.practicum.telemetry.analyzer.model.Scenario;
import ru.yandex.practicum.telemetry.analyzer.model.ScenarioAction;

import java.time.Instant;

@Service
public class HubRouterClient {
    private final HubRouterControllerBlockingStub client;

    public HubRouterClient(
            @GrpcClient("hub-router")
            HubRouterControllerBlockingStub client) {
        this.client = client;
    }

    public void send(
            Scenario scenario,
            ScenarioAction scenarioAction,
            Instant timestamp) {
        DeviceActionProto.Builder action = DeviceActionProto.newBuilder()
                .setSensorId(scenarioAction.getSensor().getId())
                .setType(ActionTypeProto.valueOf(
                        scenarioAction.getAction().getType().name()
                ));
        if (scenarioAction.getAction().getValue() != null) {
            action.setValue(scenarioAction.getAction().getValue());
        }

        client.handleDeviceAction(DeviceActionRequest.newBuilder()
                .setHubId(scenario.getHubId())
                .setScenarioName(scenario.getName())
                .setAction(action)
                .setTimestamp(Timestamp.newBuilder()
                        .setSeconds(timestamp.getEpochSecond())
                        .setNanos(timestamp.getNano())
                        .build())
                .build());
    }
}
