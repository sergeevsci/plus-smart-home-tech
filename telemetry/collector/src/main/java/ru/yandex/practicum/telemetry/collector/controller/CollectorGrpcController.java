package ru.yandex.practicum.telemetry.collector.controller;

import com.google.protobuf.Empty;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import net.devh.boot.grpc.server.service.GrpcService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.yandex.practicum.grpc.telemetry.collector.CollectorControllerGrpc;
import ru.yandex.practicum.grpc.telemetry.event.HubEventProto;
import ru.yandex.practicum.grpc.telemetry.event.SensorEventProto;
import ru.yandex.practicum.telemetry.collector.kafka.KafkaPublishException;
import ru.yandex.practicum.telemetry.collector.service.CollectorService;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Supplier;

@GrpcService
public class CollectorGrpcController extends CollectorControllerGrpc.CollectorControllerImplBase {
    private static final Logger log = LoggerFactory.getLogger(CollectorGrpcController.class);

    private final CollectorService collectorService;

    public CollectorGrpcController(CollectorService collectorService) {
        this.collectorService = collectorService;
    }

    @Override
    public void collectSensorEvent(
            SensorEventProto request,
            StreamObserver<Empty> responseObserver) {
        process(() -> collectorService.collectSensor(request), responseObserver);
    }

    @Override
    public void collectHubEvent(
            HubEventProto request,
            StreamObserver<Empty> responseObserver) {
        process(() -> collectorService.collectHub(request), responseObserver);
    }

    private void process(
            Supplier<CompletableFuture<Void>> operation,
            StreamObserver<Empty> responseObserver) {
        try {
            operation.get().whenComplete((ignored, exception) -> {
                if (exception == null) {
                    responseObserver.onNext(Empty.getDefaultInstance());
                    responseObserver.onCompleted();
                    return;
                }

                respondWithError(exception, responseObserver);
            });
        } catch (RuntimeException exception) {
            respondWithError(exception, responseObserver);
        }
    }

    private void respondWithError(Throwable exception, StreamObserver<Empty> responseObserver) {
        Throwable cause = unwrap(exception);
        Status status;

        if (cause instanceof IllegalArgumentException) {
            status = Status.INVALID_ARGUMENT;
        } else if (cause instanceof KafkaPublishException) {
            status = Status.UNAVAILABLE;
        } else {
            status = Status.INTERNAL;
        }

        log.error("Failed to collect telemetry event", cause);
        responseObserver.onError(status
                .withDescription(cause.getMessage())
                .withCause(cause)
                .asRuntimeException());
    }

    private Throwable unwrap(Throwable exception) {
        if (exception instanceof CompletionException && exception.getCause() != null) {
            return exception.getCause();
        }
        return exception;
    }
}
