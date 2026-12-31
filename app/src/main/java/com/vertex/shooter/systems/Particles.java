package com.vertex.shooter.systems;

import java.util.Random;

/** Pool fijo de efectos: no asigna memoria durante la partida. */
public final class Particles {
    public static final int DEBRIS = 0, SHOT = 1, SMOKE = 2, FIRE = 3;
    /** Velocidad y largo visibles de una bala (el daño es instantáneo). */
    public static final float BULLET_SPEED = 100f, BULLET_TRAIL = 4f;

    public static final class P {
        public boolean active;
        public int kind;
        public float x, y, z, vx, vy, vz, life, maxLife, size, length, r, g, b;
        public boolean fromGun;
    }

    public final P[] pool = new P[600];
    private int next;
    private final Random random = new Random(7);

    public Particles() {
        for (int i = 0; i < pool.length; i++) pool[i] = new P();
    }

    /** Devuelve el siguiente hueco; si el pool está lleno recicla el más antiguo. */
    private P obtain(int kind, float x, float y, float z, float r, float g, float b) {
        P p = pool[next];
        next = (next + 1) % pool.length;
        p.active = true;
        p.kind = kind;
        p.x = x; p.y = y; p.z = z;
        p.r = r; p.g = g; p.b = b;
        return p;
    }

    private float spread(float v) { return (random.nextFloat() * 2 - 1) * v; }

    /** Esquirlas que caen. */
    public void burst(float x, float y, float z, int count, float r, float g, float b) {
        for (int i = 0; i < count; i++) {
            P p = obtain(DEBRIS, x, y, z, r, g, b);
            p.vx = spread(2.2f);
            p.vy = random.nextFloat() * 3;
            p.vz = spread(2.2f);
            p.life = p.maxLife = 0.25f + random.nextFloat() * 0.35f;
            p.size = 0.03f + random.nextFloat() * 0.05f;
        }
    }

    public void smoke(float x, float y, float z, int count, float size) {
        for (int i = 0; i < count; i++) {
            float tone = 0.35f + random.nextFloat() * 0.3f;
            P p = obtain(SMOKE, x + spread(size), y + spread(size * 0.5f), z + spread(size), tone, tone, tone);
            p.vx = spread(0.8f);
            p.vy = 0.5f + random.nextFloat() * 0.9f;
            p.vz = spread(0.8f);
            p.life = p.maxLife = 0.7f + random.nextFloat() * 0.8f;
            p.size = size * (0.8f + random.nextFloat() * 0.7f);
        }
    }

    /** Llamaradas y destellos luminosos. */
    public void fire(float x, float y, float z, int count, float size, float r, float g, float b) {
        for (int i = 0; i < count; i++) {
            P p = obtain(FIRE, x + spread(size * 0.5f), y + spread(size * 0.5f), z + spread(size * 0.5f), r, g, b);
            p.vx = spread(3f);
            p.vy = spread(3f);
            p.vz = spread(3f);
            p.life = p.maxLife = 0.15f + random.nextFloat() * 0.25f;
            p.size = size * (0.6f + random.nextFloat() * 0.8f);
        }
    }

    /**
     * Bala en vuelo (solo visual) de (x0,y0,z0) a (x1,y1,z1). En x,y,z queda el destino y en
     * vx,vy,vz el origen. Con {@code fromGun} la vista la hace nacer en el cañón del jugador.
     */
    public void shot(float x0, float y0, float z0, float x1, float y1, float z1,
                     float r, float g, float b, boolean fromGun) {
        float dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
        float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 0.1f) return;
        P p = obtain(SHOT, x1, y1, z1, r, g, b);
        p.vx = x0; p.vy = y0; p.vz = z0;
        p.fromGun = fromGun;
        p.length = len;
        p.size = 0.02f;
        p.life = p.maxLife = (len + BULLET_TRAIL) / BULLET_SPEED;
    }

    public void update(float dt) {
        for (P p : pool) {
            if (!p.active) continue;
            p.life -= dt;
            if (p.life <= 0) { p.active = false; continue; }
            if (p.kind == SHOT) continue;
            if (p.kind == DEBRIS) p.vy -= 9f * dt;
            else { float drag = 1f - Math.min(1f, dt * 2f); p.vx *= drag; p.vz *= drag; }
            p.x += p.vx * dt; p.y += p.vy * dt; p.z += p.vz * dt;
            if (p.y < 0.02f) { p.y = 0.02f; p.vy = 0; }
        }
    }

    public void clear() { for (P p : pool) p.active = false; }
}
