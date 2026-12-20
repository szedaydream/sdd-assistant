package com.sdd.assistant.service;

import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class RegistrationRateLimitService {
    private static final int MAX_ATTEMPTS = 15;
    private static final Duration WINDOW = Duration.ofMinutes(10);
    private final Map<String, Deque<Instant>> attempts = new ConcurrentHashMap<>();

    public void check(String ip) {
        String key = ip == null ? "unknown" : ip;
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
    }
}
