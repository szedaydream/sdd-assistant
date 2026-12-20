package com.sdd.assistant.repository;

import com.sdd.assistant.model.AcceptanceItem;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class AcceptanceRepository {
    private final JdbcTemplate jdbc;

    public AcceptanceRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void deleteBySpecId(long specId) {
        jdbc.update("delete from acceptance_items where spec_id = ?", specId);
    }

    public void insert(long specId, String item) {
        jdbc.update("insert into acceptance_items(spec_id, item, status) values (?, ?, 'TODO')", specId, item);
    }

    public List<AcceptanceItem> findBySpecId(long specId) {
        return jdbc.query("select id, spec_id, item, status from acceptance_items where spec_id = ? order by id",
                (rs, rowNum) -> {
                    AcceptanceItem a = new AcceptanceItem();
                    a.setId(rs.getLong("id"));
                    a.setSpecId(rs.getLong("spec_id"));
                    a.setItem(rs.getString("item"));
                    a.setStatus(rs.getString("status"));
                    return a;
                }, specId);
    }
}
