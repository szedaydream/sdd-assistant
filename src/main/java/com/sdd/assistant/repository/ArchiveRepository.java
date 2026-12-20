package com.sdd.assistant.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

@Repository
public class ArchiveRepository {
    private final JdbcTemplate jdbc;

    public ArchiveRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void insert(long specId, long archivedBy) {
        jdbc.update("insert into archive_logs(spec_id, archived_by) values (?, ?)", specId, archivedBy);
    }

    public List<Map<String, Object>> findByProject(long projectId) {
        return jdbc.queryForList("select a.archived_at, a.archived_by, s.version_no, s.confirmed_at from archive_logs a join specifications s on a.spec_id = s.id where s.project_id = ? order by a.archived_at desc", projectId);
    }
}
