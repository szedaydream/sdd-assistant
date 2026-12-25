package com.sdd.assistant.repository;

import com.sdd.assistant.model.Project;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;

@Repository
public class ProjectRepository {
    private final JdbcTemplate jdbc;

    public ProjectRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private Project map(java.sql.ResultSet rs) throws java.sql.SQLException {
        Project p = new Project();
        p.setId(rs.getLong("id"));
        p.setOwnerId(rs.getLong("owner_id"));
        p.setName(rs.getString("name"));
        p.setBackground(rs.getString("background"));
        p.setTechStack(rs.getString("tech_stack"));
        p.setRequirementName(rs.getString("requirement_name"));
        p.setRequirementText(rs.getString("requirement_text"));
        p.setConstraintsText(rs.getString("constraints_text"));
        Timestamp c = rs.getTimestamp("created_at");
        Timestamp u = rs.getTimestamp("updated_at");
        if (c != null) p.setCreatedAt(c.toLocalDateTime());
        if (u != null) p.setUpdatedAt(u.toLocalDateTime());
        return p;
    }

    public List<Project> findByOwner(long ownerId) {
        return jdbc.query("select * from projects where owner_id = ? order by updated_at desc", (rs, rowNum) -> map(rs), ownerId);
    }

    public Optional<Project> findByIdAndOwner(long id, long ownerId) {
        List<Project> list = jdbc.query("select * from projects where id = ? and owner_id = ?", (rs, rowNum) -> map(rs), id, ownerId);
        return list.stream().findFirst();
    }

    public int countByOwner(long ownerId) {
        Integer n = jdbc.queryForObject("select count(*) from projects where owner_id = ?", Integer.class, ownerId);
        return n == null ? 0 : n;
    }

    public long insert(Project p) {
        KeyHolder holder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement("insert into projects(owner_id, name, background, tech_stack, requirement_name, requirement_text, constraints_text) values (?, ?, ?, ?, ?, ?, ?)", Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, p.getOwnerId());
            ps.setString(2, p.getName());
            ps.setString(3, p.getBackground());
            ps.setString(4, p.getTechStack());
            ps.setString(5, p.getRequirementName());
            ps.setString(6, p.getRequirementText());
            ps.setString(7, p.getConstraintsText());
            return ps;
        }, holder);
        return holder.getKey().longValue();
    }

    public boolean update(Project p) {
        int rows = jdbc.update("update projects set name = ?, background = ?, tech_stack = ?, requirement_name = ?, requirement_text = ?, constraints_text = ? where id = ? and owner_id = ?",
                p.getName(), p.getBackground(), p.getTechStack(), p.getRequirementName(), p.getRequirementText(), p.getConstraintsText(), p.getId(), p.getOwnerId());
        return rows == 1;
    }

    public boolean deleteByIdAndOwner(long id, long ownerId) {
        return jdbc.update("delete from projects where id = ? and owner_id = ?", id, ownerId) == 1;
    }
}
