package com.sdd.assistant.security;

import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@Service
public class LoginAttemptService {
    private static final int MAX_FAILURES = 5;
    private static final int MAX_IP_FAILURES = 20;
    private static final Duration WINDOW = Duration.ofMinutes(10);
    private static final Duration LOCK_TIME = Duration.ofMinutes(10);
    private static final int MAX_KEYS = 10000;

    private final Map<String, Deque<Instant>> userFailures = new ConcurrentHashMap<>();
    private final Map<String, Instant> userLocks = new ConcurrentHashMap<>();
    private final Map<String, Deque<Instant>> ipFailures = new ConcurrentHashMap<>();
    private final Map<String, Instant> ipLocks = new ConcurrentHashMap<>();
    private final AtomicInteger operations = new AtomicInteger();

    public boolean isLocked(String username) {
        String key = normalizeUsername(username);
        return isLocked(userLocks, key);
    }

    public boolean isIpLocked(String ip) {
        return isLocked(ipLocks, normalizeIp(ip));
    }

    public void recordFailure(String username) {
        recordFailure(username, null);
    }

    public void recordFailure(String username, String ip) {
        record(userFailures, userLocks, normalizeUsername(username), MAX_FAILURES);
        if (ip != null && !ip.isBlank()) {
            record(ipFailures, ipLocks, normalizeIp(ip), MAX_IP_FAILURES);
        }
        if (operations.incrementAndGet() % 128 == 0 || userFailures.size() > MAX_KEYS || ipFailures.size() > MAX_KEYS) {
            cleanup();
        }
    }

    public void recordSuccess(String username) {
        String key = normalizeUsername(username);
        userFailures.remove(key);
        userLocks.remove(key);
    }

    private void record(Map<String, Deque<Instant>> failures, Map<String, Instant> locks, String key, int maxFailures) {
        if (key == null) {
            return;
        }
        Instant now = Instant.now();
        Deque<Instant> queue = failures.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (queue) {
            while (!queue.isEmpty() && queue.peekFirst().isBefore(now.minus(WINDOW))) {
                queue.pollFirst();
            }
            queue.addLast(now);
            if (queue.size() >= maxFailures) {
                locks.put(key, now.plus(LOCK_TIME));
                queue.clear();
            }
        }
    }

    private boolean isLocked(Map<String, Instant> locks, String key) {
        Instant until = locks.get(key);
        if (until == null) {
            return false;
        }
        if (until.isAfter(Instant.now())) {
            return true;
        }
        locks.remove(key, until);
        return false;
    }

    private void cleanup() {
        Instant now = Instant.now();
        userLocks.values().removeIf(t -> !t.isAfter(now));
        ipLocks.values().removeIf(t -> !t.isAfter(now));
        cleanupFailures(userFailures, now, MAX_KEYS);
        cleanupFailures(ipFailures, now, MAX_KEYS);
    }

    private void cleanupFailures(Map<String, Deque<Instant>> map, Instant now, int maxKeys) {
        map.entrySet().removeIf(e -> {
            Deque<Instant> q = e.getValue();
            synchronized (q) {
                while (!q.isEmpty() && q.peekFirst().isBefore(now.minus(WINDOW))) {
                    q.pollFirst();
                }
                return q.isEmpty();
            }
        });
        if (map.size() > maxKeys) {
            var it = map.keySet().iterator();
            while (map.size() > maxKeys && it.hasNext()) {
                it.next();
                it.remove();
            }
        }
    }

    private String normalizeUsername(String username) {
        if (username == null) {
            return "<null>";
        }
        String n = username.trim().toLowerCase(Locale.ROOT);
        if (n.isEmpty()) {
            return "<empty>";
        }
        return n.length() > 64 ? n.substring(0, 64) : n;
    }

    private String normalizeIp(String ip) {
        if (ip == null || ip.isBlank()) {
            return "unknown";
        }
        String s = ip.trim().toLowerCase(Locale.ROOT);
        if (s.startsWith("[") && s.endsWith("]") && s.length() > 2) {
            s = s.substring(1, s.length() - 1);
        }
        return s.length() > 64 ? s.substring(0, 64) : s;
    }
}
