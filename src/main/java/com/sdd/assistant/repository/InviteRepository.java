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

    public boolean existsByHash(String codeHash) {
        Integer count = jdbc.queryForObject("select count(*) from invite_codes where code_hash = ?", Integer.class, codeHash);
        return count != null && count > 0;
    }

    public void insert(String codeHash, int maxUses, LocalDateTime expiresAt) {
        jdbc.update("insert into invite_codes(code_hash, max_uses, used_count, expires_at, active) values (?, ?, 0, ?, 1)",
                codeHash, maxUses, expiresAt == null ? null : Timestamp.valueOf(expiresAt));
    }

    public Optional<InviteRow> findForUpdate(String codeHash) {
        List<InviteRow> list = jdbc.query(
                "select id, max_uses, used_count, expires_at, active from invite_codes where code_hash = ? for update",
                (rs, rowNum) -> new InviteRow(
                        rs.getLong("id"),
                        rs.getInt("max_uses"),
                        rs.getInt("used_count"),
                        rs.getTimestamp("expires_at") == null ? null : rs.getTimestamp("expires_at").toLocalDateTime(),
                        rs.getBoolean("active")), codeHash);
        return list.stream().findFirst();
    }

    public void incrementUsed(long id) {
        jdbc.update("update invite_codes set used_count = used_count + 1 where id = ?", id);
    }

    public static class InviteRow {
        private final long id;
        private final int maxUses;
        private final int usedCount;
        private final LocalDateTime expiresAt;
        private final boolean active;

        public InviteRow(long id, int maxUses, int usedCount, LocalDateTime expiresAt, boolean active) {
            this.id = id;
            this.maxUses = maxUses;
            this.usedCount = usedCount;
            this.expiresAt = expiresAt;
            this.active = active;
        }
        public long getId() { return id; }
        public int getMaxUses() { return maxUses; }
        public int getUsedCount() { return usedCount; }
        public LocalDateTime getExpiresAt() { return expiresAt; }
        public boolean isActive() { return active; }
    }
}
