package ru.yandex.practicum.telemetry.collector;

import com.google.protobuf.Empty;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.stub.StreamObserver;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import ru.yandex.practicum.grpc.telemetry.event.HubEventProto;
import ru.yandex.practicum.grpc.telemetry.event.SensorEventProto;
import ru.yandex.practicum.telemetry.collector.controller.CollectorGrpcController;
import ru.yandex.practicum.telemetry.collector.kafka.KafkaPublishException;
import ru.yandex.practicum.telemetry.collector.service.CollectorService;

import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CollectorGrpcControllerTest {

    @Test
    void acknowledgesSensorEventAfterKafkaPublish() {
        CollectorService service = mock(CollectorService.class);
        StreamObserver<Empty> observer = mockObserver();
        SensorEventProto request = SensorEventProto.getDefaultInstance();
        when(service.collectSensor(request)).thenReturn(CompletableFuture.completedFuture(null));
        CollectorGrpcController controller = new CollectorGrpcController(service);

        controller.collectSensorEvent(request, observer);

        verify(observer).onNext(Empty.getDefaultInstance());
        verify(observer).onCompleted();
        verify(observer, never()).onError(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void forwardsHubEventToCollectorService() {
        CollectorService service = mock(CollectorService.class);
        StreamObserver<Empty> observer = mockObserver();
        HubEventProto request = HubEventProto.getDefaultInstance();
        when(service.collectHub(request)).thenReturn(CompletableFuture.completedFuture(null));
        CollectorGrpcController controller = new CollectorGrpcController(service);

        controller.collectHubEvent(request, observer);

        verify(service).collectHub(request);
        verify(observer).onCompleted();
    }

    @Test
    void reportsKafkaFailureAsUnavailable() {
        CollectorService service = mock(CollectorService.class);
        StreamObserver<Empty> observer = mockObserver();
        SensorEventProto request = SensorEventProto.getDefaultInstance();
        CompletableFuture<Void> failedPublish = CompletableFuture.failedFuture(
                new KafkaPublishException("Kafka unavailable", new RuntimeException())
        );
        when(service.collectSensor(request)).thenReturn(failedPublish);
        CollectorGrpcController controller = new CollectorGrpcController(service);

        controller.collectSensorEvent(request, observer);

        ArgumentCaptor<Throwable> errorCaptor = ArgumentCaptor.forClass(Throwable.class);
        verify(observer).onError(errorCaptor.capture());
        assertThat(errorCaptor.getValue()).isInstanceOf(StatusRuntimeException.class);
        assertThat(Status.fromThrowable(errorCaptor.getValue()).getCode())
                .isEqualTo(Status.Code.UNAVAILABLE);
        verify(observer, never()).onCompleted();
    }

    @SuppressWarnings("unchecked")
    private StreamObserver<Empty> mockObserver() {
        return mock(StreamObserver.class);
    }
}
