package com.sdd.assistant.repository;

import com.sdd.assistant.model.Review;
import com.sdd.assistant.service.Finding;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class ReviewRepository {
    private final JdbcTemplate jdbc;

    public ReviewRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void deleteBySpecId(long specId) {
        jdbc.update("delete from reviews where spec_id = ?", specId);
    }

    public void insert(long specId, Finding f) {
        jdbc.update("insert into reviews(spec_id, role, priority, finding, verdict) values (?, ?, ?, ?, ?)",
                specId, f.getRole(), f.getPriority(), f.getFinding(), f.getVerdict());
    }

    public List<Review> findBySpecId(long specId) {
        return jdbc.query("select id, spec_id, role, priority, finding, verdict from reviews where spec_id = ? order by id",
                (rs, rowNum) -> {
                    Review r = new Review();
                    r.setId(rs.getLong("id"));
                    r.setSpecId(rs.getLong("spec_id"));
                    r.setRole(rs.getString("role"));
                    r.setPriority(rs.getString("priority"));
                    r.setFinding(rs.getString("finding"));
                    r.setVerdict(rs.getString("verdict"));
                    return r;
                }, specId);
    }
}
