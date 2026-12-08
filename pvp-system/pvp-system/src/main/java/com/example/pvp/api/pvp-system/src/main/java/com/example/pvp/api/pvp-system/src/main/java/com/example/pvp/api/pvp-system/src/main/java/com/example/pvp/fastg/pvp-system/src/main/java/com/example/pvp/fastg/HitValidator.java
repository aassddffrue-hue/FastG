package com.example.pvp.fastg;

import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

/** تحقق هندسي من صحة الضربة بناءً على المسافة. */
public class HitValidator {

    private final double maxReach;
    private final double tolerance;

    public HitValidator(double maxReach, double tolerance) {
        this.maxReach = maxReach;
        this.tolerance = tolerance;
    }

    public boolean isValid(Player attacker, Player victim) {
        if (attacker == null || victim == null) return false;
        if (attacker.isDead() || victim.isDead()) return false;
        if (!attacker.getWorld().equals(victim.getWorld())) return false;

        Vector eye = attacker.getEyeLocation().toVector();
        Vector center = victim.getLocation().add(0, victim.getHeight() / 2.0, 0).toVector();
        return eye.distance(center) <= maxReach + tolerance;
    }
}
