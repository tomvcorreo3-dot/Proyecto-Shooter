package com.vertex.shooter.systems;

/** Marcas que dejan los impactos en paredes y suelo. Pool fijo: la más antigua se recicla. */
public final class Decals {
    public static final int HOLE = 0, PLASMA = 1, SCORCH = 2;

    public static final class D {
        public boolean active;
        public int kind;
        public float x, y, z, nx, ny, nz, size, life, maxLife;
    }

    public final D[] pool = new D[48];
    private int next;

    public Decals() {
        for (int i = 0; i < pool.length; i++) pool[i] = new D();
    }

    public void add(int kind, float x, float y, float z, float[] normal, float size) {
        D d = pool[next];
        next = (next + 1) % pool.length;
        d.active = true;
        d.kind = kind;
        d.nx = normal[0]; d.ny = normal[1]; d.nz = normal[2];
        d.x = x; d.y = y; d.z = z;
        d.size = size;
        d.life = d.maxLife = kind == PLASMA ? 6f : 14f;
    }

    public void update(float dt) {
        for (D d : pool) {
            if (d.active && (d.life -= dt) <= 0) d.active = false;
        }
    }

    public void clear() { for (D d : pool) d.active = false; }
}
