package com.example.pvp.fastg;

import com.example.pvp.api.HitData;
import com.example.pvp.api.HitSyncAPI;
import com.example.pvp.api.NoGhostHitAPI;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

public class FastGPlugin extends JavaPlugin implements Listener, NoGhostHitAPI {

    private HitRegistry registry;
    private HitValidator validator;
    private HitRecovery recovery;
    private HitSyncAPI hitSync;

    private long processed = 0, rejected = 0, recovered = 0;
    private long lastCleanup = 0;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        double reach = getConfig().getDouble("reach.max", 3.0);
        double tol = getConfig().getDouble("reach.tolerance", 0.75);
        registry = new HitRegistry();
        validator = new HitValidator(reach, tol);

        RegisteredServiceProvider<HitSyncAPI> rsp =
                Bukkit.getServicesManager().getRegistration(HitSyncAPI.class);
        if (rsp != null) {
            hitSync = rsp.getProvider();
            getLogger().info("Linked with HitSync.");
        } else {
            getLogger().warning("HitSync not found — standalone mode.");
        }

        long window = getConfig().getLong("recovery.window-ms", 500);
        double dmg = getConfig().getDouble("recovery.damage", 1.0);
        
        // Callback لزيادة عداد الضربات المسترجعة
        Runnable onRecovered = () -> recovered++;
        
        recovery = new HitRecovery(this, validator, registry, hitSync, window, dmg, onRecovered);
        Bukkit.getScheduler().runTaskTimer(this, recovery::tick, 2L, 2L);

        Bukkit.getPluginManager().registerEvents(this, this);
        Bukkit.getServicesManager().register(NoGhostHitAPI.class, this, this, ServicePriority.Normal);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onInteract(PlayerInteractEntityEvent e) {
        if (!(e.getRightClicked() instanceof Player victim)) return;
        if (e.getPlayer().equals(victim)) return;
        recovery.onInteract(e.getPlayer(), victim);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = false)
    public void onDamage(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player attacker)) return;
        if (!(e.getEntity() instanceof Player victim)) return;

        long now = System.currentTimeMillis();

        // إلغاء الاسترجاع إذا وصل الضرر
        recovery.onDamageArrived(attacker, victim);

        // منع الاحتساب المزدوج
        if (!registry.tryClaim(attacker.getUniqueId(), victim.getUniqueId(), now)) {
            return;
        }

        int ping = hitSync != null ? hitSync.getPing(attacker.getUniqueId()) : safePing(attacker);

        if (!validator.isValid(attacker, victim)) {
            rejected++;
            if (hitSync != null) {
                hitSync.reportRecoveredHit(new HitData(
                        attacker.getUniqueId(), victim.getUniqueId(),
                        now, e.getDamage(), ping));
            }
            if (getConfig().getBoolean("cancel-invalid", false)) {
                e.setCancelled(true);
            }
            return;
        }

        processed++;
        
        // تنظيف دوري للسجل لمنع تسريب الذاكرة
        if (now - lastCleanup > 30_000) {
            lastCleanup = now;
            registry.cleanup(now - 60_000);
        }
    }

    private int safePing(Player p) {
        try { return p.getPing(); } catch (Throwable t) { return -1; }
    }

    @Override public long getProcessedCount() { return processed; }
    @Override public long getRejectedCount() { return rejected; }
    @Override public long getRecoveredCount() { return recovered; }
}
