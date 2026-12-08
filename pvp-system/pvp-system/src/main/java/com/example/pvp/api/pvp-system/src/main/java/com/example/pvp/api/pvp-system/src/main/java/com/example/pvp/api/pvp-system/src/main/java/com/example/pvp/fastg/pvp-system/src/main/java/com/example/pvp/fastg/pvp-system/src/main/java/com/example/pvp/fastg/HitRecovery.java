package com.example.pvp.fastg;

import com.example.pvp.api.HitData;
import com.example.pvp.api.HitSyncAPI;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * يعالج الضربات التي وصل تفاعلها لكن لم يُحتسب ضررها.
 * الشروط: تفاعل مسجّل + تحقق هندسي + منع تكرار + فحوصات أمان.
 */
public class HitRecovery {

    private final JavaPlugin plugin;
    private final HitValidator validator;
    private final HitRegistry registry;
    private final HitSyncAPI hitSync;
    private final long windowMs;
    private final double damage;
    private final Runnable recoveredCallback;

    private final Map<UUID, Map<UUID, Long>> pending = new ConcurrentHashMap<>();

    public HitRecovery(JavaPlugin plugin, HitValidator v, HitRegistry r,
                       HitSyncAPI hs, long windowMs, double damage,
                       Runnable recoveredCallback) {
        this.plugin = plugin;
        this.validator = v;
        this.registry = r;
        this.hitSync = hs;
        this.windowMs = windowMs;
        this.damage = damage;
        this.recoveredCallback = recoveredCallback;
    }

    public void onInteract(Player attacker, Player victim) {
        pending.computeIfAbsent(attacker.getUniqueId(), k -> new ConcurrentHashMap<>())
               .put(victim.getUniqueId(), System.currentTimeMillis());
    }

    public void onDamageArrived(Player attacker, Player victim) {
        Map<UUID, Long> m = pending.get(attacker.getUniqueId());
        if (m != null) m.remove(victim.getUniqueId());
    }

    public void tick() {
        long now = System.currentTimeMillis();
        pending.forEach((attackerId, victims) -> {
            victims.entrySet().removeIf(entry -> {
                if (now - entry.getValue() < windowMs) return false;

                Player attacker = Bukkit.getPlayer(attackerId);
                Player victim = Bukkit.getPlayer(entry.getKey());
                if (attacker == null || victim == null) return true;
                if (attacker.isDead() || victim.isDead()) return true;
                if (!validator.isValid(attacker, victim)) return true;
                if (victim.getNoDamageTicks() > 0) return true;
                if (victim.isInvulnerable()) return true;
                if (!attacker.getWorld().getPVP()) return true;

                if (!registry.tryClaim(attackerId, victim.getUniqueId(), now)) return true;

                double before = victim.getHealth();
                victim.damage(damage, attacker);
                double after = victim.getHealth();

                if (after < before) {
                    plugin.getLogger().info(String.format(
                        "[Recovery] %s -> %s : %.1f -> %.1f",
                        attacker.getName(), victim.getName(), before, after));
                    if (hitSync != null) {
                        hitSync.reportRecoveredHit(new HitData(
                            attackerId, victim.getUniqueId(), now, damage,
                            attacker.getPing()));
                    }
                    if (recoveredCallback != null) recoveredCallback.run();
                }
                return true;
            });
        });
    }
}
