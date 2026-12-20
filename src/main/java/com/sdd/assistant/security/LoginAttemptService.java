package com.sdd.assistant.security;

import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class LoginAttemptService {
    private static final int MAX_FAILURES = 5;
    private static final Duration WINDOW = Duration.ofMinutes(10);
    private static final Duration LOCK_TIME = Duration.ofMinutes(10);

    private final Map<String, Deque<Instant>> failures = new ConcurrentHashMap<>();
    private final Map<String, Instant> lockedUntil = new ConcurrentHashMap<>();

    public boolean isLocked(String username) {
        if (username == null) {
            return false;
        }
        Instant until = lockedUntil.get(username);
        if (until == null) {
            return false;
        }
        if (until.isAfter(Instant.now())) {
            return true;
        }
        lockedUntil.remove(username);
        return false;
    }

    public void recordFailure(String username) {
        if (username == null) {
            return;
        }
        Instant now = Instant.now();
        Deque<Instant> queue = failures.computeIfAbsent(username, k -> new ArrayDeque<>());
        synchronized (queue) {
            while (!queue.isEmpty() && queue.peekFirst().isBefore(now.minus(WINDOW))) {
                queue.pollFirst();
            }
            queue.addLast(now);
            if (queue.size() >= MAX_FAILURES) {
                lockedUntil.put(username, now.plus(LOCK_TIME));
                queue.clear();
            }
        }
    }

    public void recordSuccess(String username) {
        if (username != null) {
            failures.remove(username);
            lockedUntil.remove(username);
        }
    }
}
