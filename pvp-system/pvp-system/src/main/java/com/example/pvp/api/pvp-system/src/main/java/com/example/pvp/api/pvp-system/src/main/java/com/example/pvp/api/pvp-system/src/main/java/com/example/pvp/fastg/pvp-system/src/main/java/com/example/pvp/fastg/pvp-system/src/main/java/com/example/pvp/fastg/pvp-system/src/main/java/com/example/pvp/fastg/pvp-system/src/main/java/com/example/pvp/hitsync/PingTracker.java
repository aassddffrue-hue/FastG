package com.example.pvp.hitsync;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * متوسط Ping متحرك لتقدير تأخر الحزم وتحسين مزامنة الضربات.
 */
public class PingTracker {
    private final ConcurrentMap<UUID, Integer> ema = new ConcurrentHashMap<>();
    private final double alpha;

    public PingTracker(double alpha) { 
        this.alpha = alpha; 
    }

    public void update(UUID id, int rawPing) {
        ema.merge(id, rawPing, (oldV, newV) ->
                (int) Math.round(alpha * newV + (1 - alpha) * oldV));
    }

    public int get(UUID id) { 
        return ema.getOrDefault(id, -1); 
    }

    public void remove(UUID id) { 
        ema.remove(id); 
    }
}
