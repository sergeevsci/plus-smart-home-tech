package ru.yandex.practicum.telemetry.analyzer.repository;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.yandex.practicum.telemetry.analyzer.model.Sensor;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SensorRepository extends JpaRepository<Sensor, String> {
    boolean existsByIdInAndHubId(Collection<String> ids, String hubId);

    @Query("select s from Sensor s where s.id in :ids and s.hubId = :hubId")
    List<Sensor> findAllByIdsAndHubId(
            @Param("ids") Collection<String> ids,
            @Param("hubId") String hubId);

    Optional<Sensor> findByIdAndHubId(String id, String hubId);
}
