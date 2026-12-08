package com.scaleurl.analytics.worker;

import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.data.jpa.repository.JpaRepository;

@Profile("worker")
public interface ClickEventRepository extends JpaRepository<ClickEventRecord, Long> {

    boolean existsByEventId(UUID eventId);
}
