package com.scaleurl.analytics;

import org.springframework.data.repository.Repository;

import com.scaleurl.analytics.worker.ClickEventRecord;

/**
 * Read-only count of stored clicks. The worker keeps its own repository for inserts.
 */
public interface ClickCountRepository extends Repository<ClickEventRecord, Long> {

    long countByShortCode(String shortCode);
}
