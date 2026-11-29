package com.fitjanta.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Hibernate's ddl-auto=update adds new columns but never widens existing ones.
 * This widens columns that were created too short in earlier versions
 * (for example avatar_path, which now stores long avatar URLs).
 */
@Component
@Order(0)
public class SchemaUpgrade implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(SchemaUpgrade.class);
    private final JdbcTemplate jdbc;

    public SchemaUpgrade(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void run(String... args) {
        widen("users", "avatar_path", 1000);
    }

    private void widen(String table, String column, int length) {
        try {
            Integer current = jdbc.queryForObject(
                    "SELECT CHARACTER_MAXIMUM_LENGTH FROM information_schema.COLUMNS "
                            + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND COLUMN_NAME = ?",
                    Integer.class, table, column);
            if (current != null && current < length) {
                jdbc.execute("ALTER TABLE " + table + " MODIFY " + column + " VARCHAR(" + length + ")");
                log.info("Widened {}.{} from {} to {}", table, column, current, length);
            }
        } catch (Exception e) {
            log.warn("Could not check {}.{}: {}", table, column, e.getMessage());
        }
    }
}
