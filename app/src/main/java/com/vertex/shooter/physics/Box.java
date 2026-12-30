package com.vertex.shooter.physics;

/** Caja alineada a los ejes (AABB). Sirve de geometría visible y de colisión. */
public final class Box {
    /** Aspecto con el que se dibuja; no afecta a las colisiones. */
    public static final int BOUNDARY = 0, BRICK = 1, PILLAR = 2, SANDBAGS = 3, CRATE = 4,
            CONTAINER = 5, BARREL = 6;

    public final float minX, minY, minZ, maxX, maxY, maxZ;
    public final int kind;

    public Box(float cx, float cy, float cz, float sx, float sy, float sz, int kind) {
        minX = cx - sx / 2; maxX = cx + sx / 2;
        minY = cy - sy / 2; maxY = cy + sy / 2;
        minZ = cz - sz / 2; maxZ = cz + sz / 2;
        this.kind = kind;
    }

    /**
     * Distancia a lo largo del rayo (dirección normalizada) hasta la caja, o -1 si no la toca.
     * Método de las "slabs".
     */
    public static float ray(float ox, float oy, float oz, float dx, float dy, float dz,
                            float x0, float y0, float z0, float x1, float y1, float z1) {
        float near = 0f, far = Float.MAX_VALUE;
        // Eje X
        if (Math.abs(dx) < 1e-8f) { if (ox < x0 || ox > x1) return -1; }
        else {
            float a = (x0 - ox) / dx, b = (x1 - ox) / dx;
            near = Math.max(near, Math.min(a, b)); far = Math.min(far, Math.max(a, b));
        }
        // Eje Y
        if (Math.abs(dy) < 1e-8f) { if (oy < y0 || oy > y1) return -1; }
        else {
            float a = (y0 - oy) / dy, b = (y1 - oy) / dy;
            near = Math.max(near, Math.min(a, b)); far = Math.min(far, Math.max(a, b));
        }
        // Eje Z
        if (Math.abs(dz) < 1e-8f) { if (oz < z0 || oz > z1) return -1; }
        else {
            float a = (z0 - oz) / dz, b = (z1 - oz) / dz;
            near = Math.max(near, Math.min(a, b)); far = Math.min(far, Math.max(a, b));
        }
        return near <= far ? near : -1;
    }
}
