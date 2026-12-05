package com.bm.copilot.health;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Confirms pgvector is installed and the indexed chunk table exposes a vector column. */
@Component("vectorStoreHealthIndicator")
public class VectorStoreHealthIndicator implements HealthIndicator {

    private static final Logger log = LoggerFactory.getLogger(VectorStoreHealthIndicator.class);

    private static final String VECTOR_SCHEMA_CHECK = """
            SELECT EXISTS (SELECT 1 FROM pg_extension WHERE extname = 'vector')
               AND EXISTS (
                   SELECT 1 FROM information_schema.columns
                   WHERE table_schema = current_schema()
                     AND table_name = 'chunk'
                     AND column_name = 'embedding'
                     AND udt_name = 'vector'
               )
            """;

    private final JdbcClient jdbc;

    public VectorStoreHealthIndicator(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Health health() {
        try {
            boolean available = jdbc.sql(VECTOR_SCHEMA_CHECK).query(Boolean.class).single();
            return available ? Health.up().build() : Health.down().build();
        } catch (DataAccessException exception) {
            log.warn("Vector store health check failed: errorType={}", exception.getClass().getSimpleName());
            return Health.down().build();
        }
    }
}
