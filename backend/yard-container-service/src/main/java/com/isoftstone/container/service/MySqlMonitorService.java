package com.isoftstone.container.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.DatabaseMetaData;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads genuine MySQL telemetry for the Governance Lab. Every number comes from
 * the live server: version, uptime, connections, query counters and the
 * information_schema view of the yard schemas. Nothing is synthesised.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MySqlMonitorService {

    private final JdbcTemplate jdbcTemplate;

    public Map<String, Object> snapshot() {
        Map<String, Object> data = new LinkedHashMap<>();
        try {
            String product = jdbcTemplate.execute((Connection connection) -> {
                DatabaseMetaData meta = connection.getMetaData();
                return meta.getDatabaseProductName() + " " + meta.getDatabaseProductVersion();
            });
            data.put("available", true);
            data.put("engine", product);
            data.put("version", jdbcTemplate.queryForObject("SELECT VERSION()", String.class));
            data.put("schema", jdbcTemplate.queryForObject("SELECT DATABASE()", String.class));

            Map<String, Object> status = new LinkedHashMap<>();
            jdbcTemplate.query("SHOW GLOBAL STATUS WHERE Variable_name IN "
                            + "('Uptime','Threads_connected','Threads_running','Questions',"
                            + "'Slow_queries','Aborted_connects')",
                    rs -> {
                        status.put(rs.getString(1), rs.getString(2));
                    });
            data.put("status", status);

            List<Map<String, Object>> schemas = jdbcTemplate.query("""
                    SELECT s.SCHEMA_NAME AS schema_name,
                           COUNT(t.TABLE_NAME) AS table_count,
                           COALESCE(SUM(t.TABLE_ROWS), 0) AS row_estimate,
                           COALESCE(SUM(t.DATA_LENGTH), 0) AS data_bytes,
                           COALESCE(SUM(t.INDEX_LENGTH), 0) AS index_bytes
                      FROM information_schema.SCHEMATA s
                      LEFT JOIN information_schema.TABLES t
                        ON t.TABLE_SCHEMA = s.SCHEMA_NAME
                     WHERE s.SCHEMA_NAME LIKE 'yard%'
                     GROUP BY s.SCHEMA_NAME
                     ORDER BY s.SCHEMA_NAME
                    """, (rs, rowNum) -> {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("schema", rs.getString("schema_name"));
                row.put("tables", rs.getLong("table_count"));
                row.put("rows", rs.getLong("row_estimate"));
                row.put("dataBytes", rs.getLong("data_bytes"));
                row.put("indexBytes", rs.getLong("index_bytes"));
                return row;
            });
            data.put("schemas", schemas);
            data.put("schemaCount", schemas.size());
            long tables = schemas.stream().mapToLong(row -> ((Number) row.get("tables")).longValue()).sum();
            data.put("tableCount", tables);
            data.put("checkedAt", java.time.Instant.now().toString());
        } catch (Exception ex) {
            log.warn("MySQL telemetry unavailable: {}", ex.getMessage());
            data.put("available", false);
            data.put("error", ex.getMessage());
            data.put("schemas", new ArrayList<>());
        }
        return data;
    }
}
