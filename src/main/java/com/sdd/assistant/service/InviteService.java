package com.sdd.assistant.service;

import com.sdd.assistant.repository.InviteRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

@Service
public class InviteService {
    public static final String REGISTRATION_ERROR = "注册失败，请检查用户名和邀请码";
    private static final Logger log = LoggerFactory.getLogger(InviteService.class);
    private final InviteRepository inviteRepository;
    private final PasswordEncoder passwordEncoder;
    private final String configuredCode;
    private final int maxUses;
    private final int expireDays;

    public InviteService(InviteRepository inviteRepository, PasswordEncoder passwordEncoder,
                         @Value("${app.invite.code}") String configuredCode,
                         @Value("${app.invite.max-uses:50}") int maxUses,
                         @Value("${app.invite.expire-days:7}") int expireDays) {
        this.inviteRepository = inviteRepository;
        this.passwordEncoder = passwordEncoder;
        this.configuredCode = configuredCode == null ? "" : configuredCode.trim();
        this.maxUses = Math.max(1, maxUses);
        this.expireDays = expireDays;
    }

    public void ensureConfiguredInvite() {
        if (configuredCode.length() < 12) {
            throw new IllegalStateException("邀请码长度必须不少于12位");
        }
        for (InviteRepository.InviteRow row : inviteRepository.findAllActive()) {
            if (looksLikeBcrypt(row.getCodeHash()) && passwordEncoder.matches(configuredCode, row.getCodeHash())) {
                return;
            }
        }
        LocalDateTime expires = expireDays > 0 ? LocalDateTime.now().plusDays(expireDays) : null;
        inviteRepository.insert(passwordEncoder.encode(configuredCode), maxUses, expires);
    }

    @Transactional
    public void consume(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("请输入邀请码");
        }
        String candidate = raw.trim();
        if (candidate.length() > 128) {
            throw new IllegalArgumentException(REGISTRATION_ERROR);
        }
        for (InviteRepository.InviteRow listed : inviteRepository.findAllActive()) {
            if (!looksLikeBcrypt(listed.getCodeHash()) || !passwordEncoder.matches(candidate, listed.getCodeHash())) {
                continue;
            }
            InviteRepository.InviteRow row = inviteRepository.findByIdForUpdate(listed.getId()).orElse(null);
            if (row == null || !row.isActive()) {
                break;
            }
            if (row.getExpiresAt() != null && row.getExpiresAt().isBefore(LocalDateTime.now())) {
                log.warn("邀请码已过期 id={}", row.getId());
                throw new IllegalArgumentException(REGISTRATION_ERROR);
            }
            if (row.getUsedCount() >= row.getMaxUses()) {
                log.warn("邀请码次数已用完 id={}", row.getId());
                throw new IllegalArgumentException(REGISTRATION_ERROR);
            }
            inviteRepository.incrementUsed(row.getId());
            return;
        }
        log.warn("注册使用了无效邀请码");
        throw new IllegalArgumentException(REGISTRATION_ERROR);
    }

    private boolean looksLikeBcrypt(String hash) {
        return hash != null && hash.length() == 60 && (hash.startsWith("$2a$") || hash.startsWith("$2b$") || hash.startsWith("$2y$"));
    }
}
