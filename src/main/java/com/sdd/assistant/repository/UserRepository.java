package com.sdd.assistant.repository;

import com.sdd.assistant.model.AppUser;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class UserRepository {
    private final JdbcTemplate jdbc;

    public UserRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<AppUser> findByUsername(String username) {
        List<AppUser> list = jdbc.query(
                "select id, username, password_hash from users where username = ?",
                (rs, rowNum) -> {
                    AppUser user = new AppUser();
                    user.setId(rs.getLong("id"));
                    user.setUsername(rs.getString("username"));
                    user.setPasswordHash(rs.getString("password_hash"));
                    return user;
                }, username);
        return list.stream().findFirst();
    }

    public void insert(String username, String passwordHash) {
        jdbc.update("insert into users(username, password_hash) values (?, ?)", username, passwordHash);
    }
}
