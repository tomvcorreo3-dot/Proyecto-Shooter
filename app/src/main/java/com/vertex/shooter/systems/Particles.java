package com.vertex.shooter.systems;

import java.util.Random;

/** Pool fijo de partículas y trazadoras: no asigna memoria durante la partida. */
public final class Particles {
    public static final class P {
        public boolean active, tracer;
        public float x, y, z, vx, vy, vz, life, maxLife, size, length, yaw, pitch, r, g, b;
    }

    public final P[] pool = new P[256];
    private int next;
    private final Random random = new Random(7);

    public Particles() {
        for (int i = 0; i < pool.length; i++) pool[i] = new P();
    }

    /** Devuelve el siguiente hueco; si el pool está lleno recicla el más antiguo. */
    private P obtain() {
        P p = pool[next];
        next = (next + 1) % pool.length;
        p.active = true;
        p.tracer = false;
        return p;
    }

    public void burst(float x, float y, float z, int count, float r, float g, float b) {
        for (int i = 0; i < count; i++) {
            P p = obtain();
            p.x = x; p.y = y; p.z = z;
            p.vx = random.nextFloat() * 4 - 2;
            p.vy = random.nextFloat() * 3;
            p.vz = random.nextFloat() * 4 - 2;
            p.life = p.maxLife = 0.25f + random.nextFloat() * 0.3f;
            p.size = 0.04f + random.nextFloat() * 0.05f;
            p.r = r; p.g = g; p.b = b;
        }
    }

    public void tracer(float x0, float y0, float z0, float x1, float y1, float z1,
                       float r, float g, float b) {
        float dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
        float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 0.1f) return;
        P p = obtain();
        p.tracer = true;
        p.x = (x0 + x1) / 2; p.y = (y0 + y1) / 2; p.z = (z0 + z1) / 2;
        p.vx = p.vy = p.vz = 0;
        p.yaw = (float) Math.atan2(-dx, -dz);
        p.pitch = (float) Math.asin(dy / len);
        p.length = len;
        p.size = 0.02f;
        p.life = p.maxLife = 0.06f;
        p.r = r; p.g = g; p.b = b;
    }

    public void update(float dt) {
        for (P p : pool) {
            if (!p.active) continue;
            p.life -= dt;
            if (p.life <= 0) { p.active = false; continue; }
            if (p.tracer) continue;
            p.vy -= 9f * dt;
            p.x += p.vx * dt; p.y += p.vy * dt; p.z += p.vz * dt;
            if (p.y < 0.02f) { p.y = 0.02f; p.vy = 0; }
        }
    }

    public void clear() { for (P p : pool) p.active = false; }
}
