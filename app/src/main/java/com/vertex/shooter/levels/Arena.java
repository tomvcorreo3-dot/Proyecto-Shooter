package com.vertex.shooter.levels;

import com.vertex.shooter.physics.Box;
import java.util.ArrayList;
import java.util.List;

/** Escenario de prueba: recinto de 24 x 24 m con muros y coberturas generados por código. */
public final class Arena {
    public static final float HALF = 12f;

    public final List<Box> boxes = new ArrayList<>();
    public final float playerX = 0f, playerZ = 9f;
    public final float enemyX = 0f, enemyZ = -8f;

    public Arena() {
        float h = 3.5f, t = 1f, span = HALF * 2 + t * 2;
        add(0, h / 2, -HALF - t / 2, span, h, t, 0.32f, 0.36f, 0.44f);
        add(0, h / 2, HALF + t / 2, span, h, t, 0.32f, 0.36f, 0.44f);
        add(-HALF - t / 2, h / 2, 0, t, h, HALF * 2, 0.28f, 0.33f, 0.40f);
        add(HALF + t / 2, h / 2, 0, t, h, HALF * 2, 0.28f, 0.33f, 0.40f);

        // Muro central y pilares
        add(0, 1.3f, 0, 5f, 2.6f, 1f, 0.55f, 0.30f, 0.22f);
        add(-7, 1.5f, -4, 2f, 3f, 2f, 0.42f, 0.44f, 0.50f);
        add(7, 1.5f, -4, 2f, 3f, 2f, 0.42f, 0.44f, 0.50f);
        add(-6, 1.3f, 5, 1f, 2.6f, 4f, 0.55f, 0.30f, 0.22f);
        add(6, 1.3f, 5, 1f, 2.6f, 4f, 0.55f, 0.30f, 0.22f);

        // Cajas bajas: se pueden saltar
        add(-3, 0.45f, -6, 1.4f, 0.9f, 1.4f, 0.62f, 0.48f, 0.22f);
        add(3, 0.45f, 4, 1.4f, 0.9f, 1.4f, 0.62f, 0.48f, 0.22f);
        add(9, 0.45f, 2, 1.4f, 0.9f, 1.4f, 0.62f, 0.48f, 0.22f);
    }

    private void add(float cx, float cy, float cz, float sx, float sy, float sz, float r, float g, float b) {
        boxes.add(new Box(cx, cy, cz, sx, sy, sz, r, g, b));
    }

    /** Distancia hasta el primer obstáculo (o el suelo) en la dirección dada, limitada a {@code max}. */
    public float raycast(float ox, float oy, float oz, float dx, float dy, float dz, float max) {
        float best = max;
        for (int i = 0; i < boxes.size(); i++) {
            Box b = boxes.get(i);
            float d = Box.ray(ox, oy, oz, dx, dy, dz, b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ);
            if (d >= 0 && d < best) best = d;
        }
        if (dy < -1e-6f) best = Math.min(best, -oy / dy);
        return best;
    }

    public boolean lineOfSight(float ax, float ay, float az, float bx, float by, float bz) {
        float dx = bx - ax, dy = by - ay, dz = bz - az;
        float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1e-4f) return true;
        return raycast(ax, ay, az, dx / len, dy / len, dz / len, len) >= len - 1e-3f;
    }
}
