package com.atlas.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Hibernate ddl-auto=update does not widen PostgreSQL enum check constraints.
 * Expand the response status check so review workflow values can be stored.
 */
@Component
@Order(1)
public class SchemaRepair implements ApplicationRunner {
    private final JdbcTemplate jdbc;

    public SchemaRepair(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void run(ApplicationArguments args) {
        jdbc.execute("alter table if exists question_responses drop constraint if exists question_responses_status_check");
        jdbc.execute("""
            alter table if exists question_responses
            add constraint question_responses_status_check
            check (status in ('DRAFT','IN_REVIEW','CHANGES_REQUESTED','APPROVED','READY'))
            """);
        jdbc.execute("alter table if exists question_responses alter column status type varchar(30)");
    }
}
