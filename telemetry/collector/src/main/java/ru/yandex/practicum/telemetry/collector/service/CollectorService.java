package ru.yandex.practicum.telemetry.collector.service;

import org.springframework.stereotype.Service;
import ru.yandex.practicum.grpc.telemetry.event.HubEventProto;
import ru.yandex.practicum.grpc.telemetry.event.SensorEventProto;
import ru.yandex.practicum.kafka.telemetry.event.HubEventAvro;
import ru.yandex.practicum.kafka.telemetry.event.SensorEventAvro;
import ru.yandex.practicum.telemetry.collector.kafka.EventPublisher;
import ru.yandex.practicum.telemetry.collector.kafka.EventTopic;
import ru.yandex.practicum.telemetry.collector.mapper.HubEventMapper;
import ru.yandex.practicum.telemetry.collector.mapper.SensorEventMapper;

import java.util.concurrent.CompletableFuture;

@Service
public class CollectorService {
    private final SensorEventMapper sensorMapper;
    private final HubEventMapper hubMapper;
    private final EventPublisher publisher;

    public CollectorService(SensorEventMapper sensorMapper, HubEventMapper hubMapper, EventPublisher publisher) {
        this.sensorMapper = sensorMapper;
        this.hubMapper = hubMapper;
        this.publisher = publisher;
    }

    public CompletableFuture<Void> collectSensor(SensorEventProto event) {
        SensorEventAvro avroEvent = sensorMapper.map(event);

        return publisher.publish(
                EventTopic.SENSOR_EVENTS,
                avroEvent.getHubId(),
                avroEvent.getTimestamp(),
                avroEvent
        );
    }

    public CompletableFuture<Void> collectHub(HubEventProto event) {
        HubEventAvro avroEvent = hubMapper.map(event);

        return publisher.publish(
                EventTopic.HUB_EVENTS,
                avroEvent.getHubId(),
                avroEvent.getTimestamp(),
                avroEvent
        );
    }
}
