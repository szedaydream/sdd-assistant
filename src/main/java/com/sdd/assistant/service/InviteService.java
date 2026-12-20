package com.sdd.assistant.service;

import com.sdd.assistant.repository.InviteRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;

@Service
public class InviteService {
    private final InviteRepository inviteRepository;
    private final String configuredCode;
    private final int maxUses;
    private final int expireDays;

    public InviteService(InviteRepository inviteRepository,
                         @Value("${app.invite.code}") String configuredCode,
                         @Value("${app.invite.max-uses:50}") int maxUses,
                         @Value("${app.invite.expire-days:7}") int expireDays) {
        this.inviteRepository = inviteRepository;
        this.configuredCode = configuredCode;
        this.maxUses = maxUses;
        this.expireDays = expireDays;
    }

    public String hash(String raw) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("hash failed", e);
        }
    }

    public void ensureConfiguredInvite() {
        if (configuredCode == null || configuredCode.length() < 12) {
            throw new IllegalStateException("邀请码长度必须不少于12位");
        }
        String hash = hash(configuredCode);
        if (!inviteRepository.existsByHash(hash)) {
            LocalDateTime expires = expireDays > 0 ? LocalDateTime.now().plusDays(expireDays) : null;
            inviteRepository.insert(hash, maxUses, expires);
        }
    }

    @Transactional
    public void consume(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("请输入邀请码");
        }
        String hash = hash(raw.trim());
        InviteRepository.InviteRow row = inviteRepository.findForUpdate(hash)
                .orElseThrow(() -> new IllegalArgumentException("邀请码无效"));
        if (!row.isActive()) {
            throw new IllegalArgumentException("邀请码无效");
        }
        if (row.getExpiresAt() != null && row.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("邀请码已过期");
        }
        if (row.getUsedCount() >= row.getMaxUses()) {
            throw new IllegalArgumentException("邀请码使用次数已用完");
        }
        inviteRepository.incrementUsed(row.getId());
    }
}
