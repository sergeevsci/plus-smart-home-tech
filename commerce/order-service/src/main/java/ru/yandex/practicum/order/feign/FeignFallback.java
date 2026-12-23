package ru.yandex.practicum.order.feign;

import feign.FeignException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;

import java.util.concurrent.TimeoutException;

final class FeignFallback {

    private FeignFallback() {
    }

    static void propagateUnlessUnavailable(Throwable cause) {
        if (cause instanceof TimeoutException || cause instanceof CallNotPermittedException
                || cause instanceof FeignException feign && (feign.status() < 0 || feign.status() >= 500)) {
            return;
        }
        if (cause instanceof RuntimeException runtime) {
            throw runtime;
        }
        if (cause instanceof Error error) {
            throw error;
        }
        throw new IllegalStateException("Неожиданная ошибка вызова Feign", cause);
    }
}
