package com.scaleurl.observability;

import java.util.Properties;

import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

import com.scaleurl.analytics.AnalyticsTopology;
import com.scaleurl.analytics.publish.ClickPublishMetrics;
import com.scaleurl.url.CacheMetrics;
import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.HikariPoolMXBean;

import javax.sql.DataSource;

import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;

@Service
public class InfrastructureService {

    static final String PUBLISHED_BASIS = "since_api_start";
    static final String STORED_EVENTS_BASIS = "click_events rows";

    private final CacheMetrics cacheMetrics;
    private final ClickPublishMetrics publishMetrics;
    private final RedisConnectionFactory redis;
    private final RabbitAdmin rabbitAdmin;
    private final DataSource dataSource;
    private final JdbcClient jdbc;

    public InfrastructureService(
            CacheMetrics cacheMetrics,
            ClickPublishMetrics publishMetrics,
            RedisConnectionFactory redis,
            RabbitAdmin rabbitAdmin,
            DataSource dataSource,
            JdbcClient jdbc
    ) {
        this.cacheMetrics = cacheMetrics;
        this.publishMetrics = publishMetrics;
        this.redis = redis;
        this.rabbitAdmin = rabbitAdmin;
        this.dataSource = dataSource;
        this.jdbc = jdbc;
    }

    public InfrastructureSnapshot snapshot() {
        long hits = cacheMetrics.hits();
        long misses = cacheMetrics.misses();
        QueueSnapshot clicks = QueueSnapshotUnavailable.both("RabbitMQ queue statistics could not be read");
        QueueSnapshot deadLetters = clicks;
        try {
            clicks = queue(AnalyticsTopology.QUEUE);
            deadLetters = queue(AnalyticsTopology.DEAD_LETTER_QUEUE);
        } catch (RuntimeException ex) {
            QueueSnapshot unavailable = QueueSnapshotUnavailable.both("RabbitMQ queue statistics could not be read");
            clicks = unavailable;
            deadLetters = unavailable;
        }
        DatabaseStatus database = database();
        return new InfrastructureSnapshot(
                hits,
                misses,
                cacheMetrics.errors(),
                MetricParsing.hitRatio(hits, misses),
                redisMemory(),
                GaugeReading.of(publishMetrics.published()),
                PUBLISHED_BASIS,
                GaugeReading.unavailable("The worker does not report a consumed counter. Stored click rows are the durable result."),
                clicks,
                deadLetters,
                poolActive(),
                poolIdle(),
                poolWaiting(),
                database.name(),
                database.version(),
                database.available(),
                database.detail(),
                storedEvents(),
                STORED_EVENTS_BASIS,
                GaugeReading.unavailable("Lifetime processing failures are not counted. Dead-letter queue depth is the current number of unread failed messages."),
                GaugeReading.unavailable("The worker does not record per-event processing latency.")
        );
    }

    private QueueSnapshot queue(String name) {
        Properties properties = rabbitAdmin.getQueueProperties(name);
        return new QueueSnapshot(
                MetricParsing.queueProperty(properties, "QUEUE_MESSAGE_COUNT"),
                MetricParsing.queueProperty(properties, "QUEUE_CONSUMER_COUNT")
        );
    }

    private GaugeReading redisMemory() {
        try (RedisConnection connection = redis.getConnection()) {
            return MetricParsing.redisUsedMemory(connection.serverCommands().info("memory"));
        } catch (RuntimeException ex) {
            return GaugeReading.unavailable("Redis memory could not be read");
        }
    }

    private HikariPoolMXBean pool() {
        DataSource candidate = dataSource;
        if (candidate instanceof HikariDataSource hikari) {
            return hikari.getHikariPoolMXBean();
        }
        try {
            return candidate.unwrap(HikariDataSource.class).getHikariPoolMXBean();
        } catch (RuntimeException | java.sql.SQLException ex) {
            return null;
        }
    }

    private GaugeReading poolActive() {
        HikariPoolMXBean pool = pool();
        if (pool == null) {
            return GaugeReading.unavailable("The connection pool is not available");
        }
        return GaugeReading.of(pool.getActiveConnections());
    }

    private GaugeReading poolIdle() {
        HikariPoolMXBean pool = pool();
        if (pool == null) {
            return GaugeReading.unavailable("The connection pool is not available");
        }
        return GaugeReading.of(pool.getIdleConnections());
    }

    private GaugeReading poolWaiting() {
        HikariPoolMXBean pool = pool();
        if (pool == null) {
            return GaugeReading.unavailable("The connection pool is not available");
        }
        return GaugeReading.of(pool.getThreadsAwaitingConnection());
    }

    private DatabaseStatus database() {
        try {
            return jdbc.sql("SELECT current_database() AS name, current_setting('server_version') AS version")
                    .query((rs, row) -> new DatabaseStatus(rs.getString("name"), rs.getString("version"), true, null))
                    .single();
        } catch (DataAccessException ex) {
            return new DatabaseStatus(null, null, false, "Database status could not be read");
        }
    }

    private GaugeReading storedEvents() {
        try {
            Long count = jdbc.sql("SELECT COUNT(*) AS clicks FROM click_events")
                    .query((rs, row) -> rs.getLong("clicks"))
                    .single();
            return GaugeReading.of(count == null ? 0d : count.doubleValue());
        } catch (DataAccessException ex) {
            return GaugeReading.unavailable("Stored click events could not be counted");
        }
    }

    private record DatabaseStatus(String name, String version, boolean available, String detail) {
    }
}
