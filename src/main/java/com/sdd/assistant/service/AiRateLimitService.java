package com.sdd.assistant.service;

import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Small in-memory limiter for model calls. It protects platform credit and
 * upstream model capacity. For multi-instance deployment use Redis instead.
 */
@Service
public class AiRateLimitService {
    private static final int MAX_PER_MINUTE = 12;
    private static final int MAX_PER_DAY = 200;
    private static final int MAX_KEYS = 10000;
    private final Map<Long, Deque<Instant>> minuteBuckets = new ConcurrentHashMap<>();
    private final Map<Long, DailyCounter> dailyCounters = new ConcurrentHashMap<>();

    public void check(long userId) {
        Instant now = Instant.now();
        Deque<Instant> bucket = minuteBuckets.computeIfAbsent(userId, k -> new ArrayDeque<>());
        synchronized (bucket) {
            while (!bucket.isEmpty() && bucket.peekFirst().isBefore(now.minus(Duration.ofMinutes(1)))) {
                bucket.pollFirst();
            }
            if (bucket.size() >= MAX_PER_MINUTE) {
                throw new IllegalArgumentException("AI调用过于频繁，请稍后再试");
            }
            LocalDate today = LocalDate.now();
            DailyCounter counter = dailyCounters.computeIfAbsent(userId, k -> new DailyCounter(today));
            synchronized (counter) {
                if (!today.equals(counter.day)) {
                    counter.day = today;
                    counter.count = 0;
                }
                if (counter.count >= MAX_PER_DAY) {
                    throw new IllegalArgumentException("今日AI调用次数已达上限，请明天再试");
                }
                bucket.addLast(now);
                counter.count++;
            }
        }
        if (minuteBuckets.size() > MAX_KEYS) {
            minuteBuckets.entrySet().removeIf(e -> {
                Deque<Instant> q = e.getValue();
                synchronized (q) {
                    return q.isEmpty() || q.peekLast().isBefore(now.minus(Duration.ofMinutes(1)));
                }
            });
        }
        if (dailyCounters.size() > MAX_KEYS) {
            LocalDate today = LocalDate.now();
            dailyCounters.entrySet().removeIf(e -> !today.equals(e.getValue().day));
        }
    }

    private static class DailyCounter {
        private LocalDate day;
        private int count;

        private DailyCounter(LocalDate day) {
            this.day = day;
        }
    }
}
