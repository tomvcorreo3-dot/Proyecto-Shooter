package com.vertex.shooter.weapons;

import com.vertex.shooter.combat.Soldier;
import com.vertex.shooter.levels.Arena;

/** Granada de fragmentación que rebota en el suelo y en las cajas. */
public final class Grenade {
    public static final float FUSE = 2.2f, RADIUS = 5.5f;

    public boolean active;
    public float x, y, z, vx, vy, vz, fuse;
    public Soldier owner;

    public void launch(Soldier from, float dx, float dy, float dz, float speed) {
        active = true;
        owner = from;
        x = from.x; y = from.eyeY(); z = from.z;
        vx = dx * speed; vy = dy * speed + 3f; vz = dz * speed;
        fuse = FUSE;
    }

    /** @return true en el fotograma en que explota. */
    public boolean update(float dt, Arena arena) {
        if (!active) return false;
        fuse -= dt;
        if (fuse <= 0) { active = false; return true; }
        vy -= 14f * dt;
        int steps = 3;
        float h = dt / steps;
        for (int i = 0; i < steps; i++) {
            x += vx * h;
            if (arena.inside(x, y, z)) { x -= vx * h; vx *= -0.45f; }
            z += vz * h;
            if (arena.inside(x, y, z)) { z -= vz * h; vz *= -0.45f; }
            y += vy * h;
            if (y < 0.1f || arena.inside(x, y, z)) {
                y = y < 0.1f ? 0.1f : y - vy * h;
                vy *= -0.4f;
                vx *= 0.75f;
                vz *= 0.75f;
            }
        }
        return false;
    }
}
