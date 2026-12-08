package com.example.pvp.api;

import java.util.UUID;

public record HitData(
    UUID attacker,
    UUID victim,
    long timestamp,
    double damage,
    int attackerPing
) {}
