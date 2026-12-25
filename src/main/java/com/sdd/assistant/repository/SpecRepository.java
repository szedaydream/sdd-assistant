package com.sdd.assistant.repository;

import com.sdd.assistant.model.Specification;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class SpecRepository {
    private final JdbcTemplate jdbc;

    public SpecRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private Specification map(java.sql.ResultSet rs) throws java.sql.SQLException {
        Specification s = new Specification();
        s.setId(rs.getLong("id"));
        s.setProjectId(rs.getLong("project_id"));
        s.setVersionNo(rs.getInt("version_no"));
        s.setContentJson(rs.getString("content_json"));
        s.setStatus(rs.getString("status"));
        Timestamp c = rs.getTimestamp("created_at");
        Timestamp u = rs.getTimestamp("updated_at");
        Timestamp f = rs.getTimestamp("confirmed_at");
        if (c != null) s.setCreatedAt(c.toLocalDateTime());
        if (u != null) s.setUpdatedAt(u.toLocalDateTime());
        if (f != null) s.setConfirmedAt(f.toLocalDateTime());
        return s;
    }

    public Optional<Specification> findLatestByProject(long projectId) {
        List<Specification> list = jdbc.query("select * from specifications where project_id = ? order by version_no desc limit 1", (rs, rowNum) -> map(rs), projectId);
        return list.stream().findFirst();
    }

    public Optional<Specification> findById(long id) {
        List<Specification> list = jdbc.query("select * from specifications where id = ?", (rs, rowNum) -> map(rs), id);
        return list.stream().findFirst();
    }

    public List<Specification> findByProject(long projectId) {
        return jdbc.query("select * from specifications where project_id = ? order by version_no desc", (rs, rowNum) -> map(rs), projectId);
    }

    public int nextVersion(long projectId) {
        Integer v = jdbc.queryForObject("select coalesce(max(version_no), 0) + 1 from specifications where project_id = ?", Integer.class, projectId);
        return v == null ? 1 : v;
    }

    public int countByProject(long projectId) {
        Integer n = jdbc.queryForObject("select count(*) from specifications where project_id = ?", Integer.class, projectId);
        return n == null ? 0 : n;
    }

    public long insert(long projectId, int version, String contentJson) {
        KeyHolder holder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement("insert into specifications(project_id, version_no, content_json, status) values (?, ?, ?, 'DRAFT')", Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, projectId);
            ps.setInt(2, version);
            ps.setString(3, contentJson);
            return ps;
        }, holder);
        return holder.getKey().longValue();
    }

    public void updateContent(long id, String contentJson) {
        jdbc.update("update specifications set content_json = ?, status = 'DRAFT', confirmed_at = null where id = ?", contentJson, id);
    }

    public void updateStatus(long id, String status) {
        jdbc.update("update specifications set status = ? where id = ?", status, id);
    }

    public void confirm(long id, LocalDateTime confirmedAt) {
        jdbc.update("update specifications set status = 'CONFIRMED', confirmed_at = ? where id = ?", Timestamp.valueOf(confirmedAt), id);
    }
}
