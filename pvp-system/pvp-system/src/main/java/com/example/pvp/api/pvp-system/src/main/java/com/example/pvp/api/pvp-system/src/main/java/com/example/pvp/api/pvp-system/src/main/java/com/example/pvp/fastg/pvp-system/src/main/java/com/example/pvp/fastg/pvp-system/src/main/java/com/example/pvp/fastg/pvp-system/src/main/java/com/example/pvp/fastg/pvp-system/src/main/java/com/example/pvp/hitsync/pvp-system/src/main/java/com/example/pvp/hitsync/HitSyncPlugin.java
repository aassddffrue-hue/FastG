package com.example.pvp.hitsync;

import com.example.pvp.api.HitData;
import com.example.pvp.api.HitSyncAPI;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class HitSyncPlugin extends JavaPlugin implements Listener, HitSyncAPI {

    private PingTracker pingTracker;
    private final Set<String> processedKeys = ConcurrentHashMap.newKeySet();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        double alpha = getConfig().getDouble("ping.ema-alpha", 0.3);
        pingTracker = new PingTracker(alpha);

        // تسجيل الـ API ليتمكن بلوقن FastG من الاتصال به
        Bukkit.getServicesManager().register(HitSyncAPI.class, this, this, ServicePriority.High);
        Bukkit.getPluginManager().registerEvents(this, this);

        // مهمة دورية لتحديث الـ Ping (لا تضغط على الـ Main Thread)
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) {
                try {
                    pingTracker.update(p.getUniqueId(), p.getPing());
                } catch (Throwable ignored) {}
            }
        }, 40L, 40L); // كل ثانيتين
    }

    @Override 
    public int getPing(UUID player) { 
        return pingTracker.get(player); 
    }

    @Override
    public void reportRecoveredHit(HitData data) {
        // مفتاح فريد لمنع المعالجة المزدوجة (نافذة 100ms)
        String key = data.attacker() + "|" + data.victim() + "|" + (data.timestamp() / 100);
        if (!processedKeys.add(key)) return;

        // نكتفي بتسجيل الضربة المسترجعة لأغراض المزامنة/التحليل
        if (getConfig().getBoolean("log-recovered", true)) {
            getLogger().info(String.format("[HitSync] Recovered hit: %s -> %s (Ping: %dms)",
                    data.attacker(), data.victim(), data.attackerPing()));
        }
    }

    @Override
    public boolean isHitProcessed(UUID attacker, UUID victim, long timestamp) {
        return processedKeys.contains(attacker + "|" + victim + "|" + (timestamp / 100));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        pingTracker.remove(e.getPlayer().getUniqueId());
    }
}
