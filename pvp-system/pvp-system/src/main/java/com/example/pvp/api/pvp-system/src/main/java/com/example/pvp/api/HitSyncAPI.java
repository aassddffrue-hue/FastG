package com.example.pvp.api;

import java.util.UUID;

public interface HitSyncAPI {
    int getPing(UUID player);
    void reportRecoveredHit(HitData data);
    boolean isHitProcessed(UUID attacker, UUID victim, long timestamp);
}
