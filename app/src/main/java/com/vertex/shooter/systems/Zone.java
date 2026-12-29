package com.vertex.shooter.systems;

import com.vertex.shooter.combat.Soldier;

/** Zona de captura. progress va de -1 (enemiga) a +1 (aliada). */
public final class Zone {
    public static final float RADIUS = 3.5f;

    public final float x, z;
    public float progress;
    /** -1 neutral, o el equipo dueño. */
    public int owner = -1;

    public Zone(float x, float z) { this.x = x; this.z = z; }

    public void reset() { progress = 0; owner = -1; }

    public boolean contains(Soldier s) {
        float dx = s.x - x, dz = s.z - z;
        return s.alive() && dx * dx + dz * dz <= RADIUS * RADIUS;
    }

    /** @return true si cambió de dueño a un equipo. */
    public boolean update(int allies, int enemies, float dt) {
        if (allies > 0 && enemies > 0) return false; // disputada
        int n = Math.min(2, allies + enemies);
        if (n == 0) return false;
        float dir = allies > 0 ? 1 : -1;
        progress = Math.max(-1, Math.min(1, progress + dir * n * dt / 5f));
        if (owner >= 0 && (owner == Soldier.ALLY ? progress <= 0 : progress >= 0)) owner = -1;
        int team = progress >= 1 ? Soldier.ALLY : progress <= -1 ? Soldier.ENEMY : -1;
        if (team >= 0 && owner != team) { owner = team; return true; }
        return false;
    }
}
