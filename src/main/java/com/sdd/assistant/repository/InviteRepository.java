package com.sdd.assistant.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class InviteRepository {
    private final JdbcTemplate jdbc;

    public InviteRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void insert(String codeHash, int maxUses, LocalDateTime expiresAt) {
        jdbc.update("insert into invite_codes(code_hash, max_uses, used_count, expires_at, active) values (?, ?, 0, ?, 1)",
                codeHash, maxUses, expiresAt == null ? null : Timestamp.valueOf(expiresAt));
    }

    public List<InviteRow> findAllActive() {
        return jdbc.query("select id, code_hash, max_uses, used_count, expires_at, active from invite_codes where active = 1", this::mapRow);
    }

    public Optional<InviteRow> findByIdForUpdate(long id) {
        List<InviteRow> list = jdbc.query(
                "select id, code_hash, max_uses, used_count, expires_at, active from invite_codes where id = ? for update",
                this::mapRow, id);
        return list.stream().findFirst();
    }

    public void incrementUsed(long id) {
        jdbc.update("update invite_codes set used_count = used_count + 1 where id = ?", id);
    }

    private InviteRow mapRow(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        Timestamp expires = rs.getTimestamp("expires_at");
        return new InviteRow(
                rs.getLong("id"),
                rs.getString("code_hash"),
                rs.getInt("max_uses"),
                rs.getInt("used_count"),
                expires == null ? null : expires.toLocalDateTime(),
                rs.getBoolean("active"));
    }

    public static class InviteRow {
        private final long id;
        private final String codeHash;
        private final int maxUses;
        private final int usedCount;
        private final LocalDateTime expiresAt;
        private final boolean active;

        public InviteRow(long id, String codeHash, int maxUses, int usedCount, LocalDateTime expiresAt, boolean active) {
            this.id = id;
            this.codeHash = codeHash;
            this.maxUses = maxUses;
            this.usedCount = usedCount;
            this.expiresAt = expiresAt;
            this.active = active;
        }
        public long getId() { return id; }
        public String getCodeHash() { return codeHash; }
        public int getMaxUses() { return maxUses; }
        public int getUsedCount() { return usedCount; }
        public LocalDateTime getExpiresAt() { return expiresAt; }
        public boolean isActive() { return active; }
    }
}
