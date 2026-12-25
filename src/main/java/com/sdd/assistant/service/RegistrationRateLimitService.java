package com.sdd.assistant.service;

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
public class RegistrationRateLimitService {
    private static final int MAX_ATTEMPTS = 15;
    private static final Duration WINDOW = Duration.ofMinutes(10);
    private static final int MAX_KEYS = 10000;
    private final Map<String, Deque<Instant>> attempts = new ConcurrentHashMap<>();
    private final AtomicInteger operations = new AtomicInteger();

    public void check(String ip) {
        String key = ip == null || ip.isBlank() ? "unknown" : ip.trim().toLowerCase(Locale.ROOT);
        if (key.length() > 64) {
            key = key.substring(0, 64);
        }
        Deque<Instant> queue = attempts.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (queue) {
            Instant now = Instant.now();
            while (!queue.isEmpty() && queue.peekFirst().isBefore(now.minus(WINDOW))) {
                queue.pollFirst();
            }
            if (queue.size() >= MAX_ATTEMPTS) {
                throw new IllegalArgumentException("请求过于频繁，请稍后再试");
            }
            queue.addLast(now);
        }
        if (operations.incrementAndGet() % 128 == 0 || attempts.size() > MAX_KEYS) {
            Instant now = Instant.now();
            attempts.entrySet().removeIf(e -> {
                Deque<Instant> q = e.getValue();
                synchronized (q) {
                    while (!q.isEmpty() && q.peekFirst().isBefore(now.minus(WINDOW))) {
                        q.pollFirst();
                    }
                    return q.isEmpty();
                }
            });
            if (attempts.size() > MAX_KEYS) {
                var it = attempts.keySet().iterator();
                while (attempts.size() > MAX_KEYS && it.hasNext()) {
                    it.next();
                    it.remove();
                }
            }
        }
    }
}
