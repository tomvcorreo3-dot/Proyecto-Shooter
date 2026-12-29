package com.vertex.shooter.enemies;

import com.vertex.shooter.physics.Body;
import com.vertex.shooter.physics.Box;

/** Cuerpo, vida y zonas de impacto de un enemigo. La conducta está en {@code ai.EnemyBrain}. */
public final class Enemy extends Body {
    public float yaw, walkPhase, hitFlash, deathTime;
    public int health, maxHealth;

    public Enemy() { super(0.4f, 1.8f); }

    public void reset(float px, float pz, int hp) {
        x = px; y = 0; z = pz; vy = 0;
        yaw = (float) Math.PI; walkPhase = hitFlash = deathTime = 0;
        health = maxHealth = hp;
    }

    public boolean alive() { return health > 0; }

    /** Distancia del impacto del rayo, o -1. */
    public float rayHit(float ox, float oy, float oz, float dx, float dy, float dz) {
        if (!alive()) return -1;
        return Box.ray(ox, oy, oz, dx, dy, dz,
                x - radius, y, z - radius, x + radius, y + height, z + radius);
    }

    /** Los impactos en la cabeza (por encima de 1,45 m) hacen daño doble. */
    public boolean isHead(float hitY) { return hitY > y + 1.45f; }

    public void damage(int amount) {
        health = Math.max(0, health - amount);
        hitFlash = 0.12f;
    }
}
