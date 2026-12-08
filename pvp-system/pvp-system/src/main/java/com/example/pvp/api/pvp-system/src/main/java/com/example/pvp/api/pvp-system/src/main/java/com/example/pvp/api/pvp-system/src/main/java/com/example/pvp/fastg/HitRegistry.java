package com.example.pvp.fastg;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/** يمنع احتساب الضربة مرتين خلال نافذة قصيرة. */
public class HitRegistry {

    private static final long BUCKET_MS = 250L;
    private final ConcurrentMap<String, Long> seen = new ConcurrentHashMap<>();

    public boolean tryClaim(UUID attacker, UUID victim, long timestamp) {
        long bucket = timestamp / BUCKET_MS;
        String key = attacker + "|" + victim + "|" + bucket;
        return seen.putIfAbsent(key, timestamp) == null;
    }

    public void cleanup(long beforeTimestamp) {
        seen.values().removeIf(ts -> ts < beforeTimestamp);
    }

    public int size() { return seen.size(); }
}
