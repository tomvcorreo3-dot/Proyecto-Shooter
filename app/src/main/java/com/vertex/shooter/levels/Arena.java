package com.vertex.shooter.levels;

import com.vertex.shooter.physics.Box;
import java.util.ArrayList;
import java.util.List;

/** Mapa de 40 x 40 m, simétrico para los dos equipos, generado por código. */
public final class Arena {
    public static final float HALF = 20f;

    public final List<Box> boxes = new ArrayList<>();
    /** Zonas de captura A, B y C: {x, z}. */
    public final float[][] zones = {{-15, 0}, {0, 0}, {15, 0}};
    /** Apariciones: {x, z}. El equipo aliado usa z positiva y el enemigo su espejo. */
    public final float[][] spawns = {{0, 17}, {-6, 17}, {6, 17}, {-15, 17}, {15, 17}, {-17, 12}, {17, 12}};

    public Arena() {
        float h = 4f, t = 1f, span = HALF * 2 + t * 2;
        add(0, h / 2, -HALF - t / 2, span, h, t, Box.BOUNDARY);
        add(0, h / 2, HALF + t / 2, span, h, t, Box.BOUNDARY);
        add(-HALF - t / 2, h / 2, 0, t, h, HALF * 2, Box.BOUNDARY);
        add(HALF + t / 2, h / 2, 0, t, h, HALF * 2, Box.BOUNDARY);

        // Centro
        add(0, 1.3f, 0, 6f, 2.6f, 1f, Box.BRICK);
        add(-10, 1.3f, 0, 1f, 2.6f, 6f, Box.CONTAINER);
        add(10, 1.3f, 0, 1f, 2.6f, 6f, Box.CONTAINER);

        for (int s = -1; s <= 1; s += 2) {
            add(-5, 1.5f, s * 7, 2f, 3f, 2f, Box.PILLAR);
            add(5, 1.5f, s * 7, 2f, 3f, 2f, Box.PILLAR);
            add(0, 1.0f, s * 12, 6f, 2f, 1f, Box.SANDBAGS);
            add(-13, 1.3f, s * 9, 5f, 2.6f, 1f, Box.BRICK);
            add(13, 1.3f, s * 9, 5f, 2.6f, 1f, Box.BRICK);
            float[][] crates = {{-3, 3.5f}, {8, 3}, {-16, 4}, {10, 14}, {-10, 14}};
            for (float[] c : crates) add(c[0], 0.45f, s * c[1], 1.4f, 0.9f, 1.4f, Box.CRATE);
            add(-19.3f, 0.55f, s * 19.3f, 0.8f, 1.1f, 0.8f, Box.BARREL);
            add(19.3f, 0.55f, s * 19.3f, 0.8f, 1.1f, 0.8f, Box.BARREL);
            add(s * 19.3f, 0.55f, 0, 0.8f, 1.1f, 0.8f, Box.BARREL);
        }
    }

    private void add(float cx, float cy, float cz, float sx, float sy, float sz, int kind) {
        boxes.add(new Box(cx, cy, cz, sx, sy, sz, kind));
    }

    public boolean inside(float x, float y, float z) {
        for (int i = 0; i < boxes.size(); i++) {
            Box b = boxes.get(i);
            if (x > b.minX && x < b.maxX && y > b.minY && y < b.maxY && z > b.minZ && z < b.maxZ) return true;
        }
        return false;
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

    /** Normal de la superficie en la que cae un punto de impacto (el suelo si no toca ninguna caja). */
    public void normalAt(float x, float y, float z, float[] out) {
        out[0] = 0; out[1] = 1; out[2] = 0;
        float best = Math.abs(y);
        for (int i = 0; i < boxes.size(); i++) {
            Box b = boxes.get(i);
            float e = 0.02f;
            if (x < b.minX - e || x > b.maxX + e || y < b.minY - e || y > b.maxY + e
                    || z < b.minZ - e || z > b.maxZ + e) continue;
            float[] d = {Math.abs(x - b.minX), Math.abs(x - b.maxX), Math.abs(y - b.maxY),
                    Math.abs(z - b.minZ), Math.abs(z - b.maxZ)};
            for (int f = 0; f < d.length; f++) {
                if (d[f] >= best) continue;
                best = d[f];
                out[0] = f == 0 ? -1 : f == 1 ? 1 : 0;
                out[1] = f == 2 ? 1 : 0;
                out[2] = f == 3 ? -1 : f == 4 ? 1 : 0;
            }
        }
    }

    public boolean lineOfSight(float ax, float ay, float az, float bx, float by, float bz) {
        float dx = bx - ax, dy = by - ay, dz = bz - az;
        float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1e-4f) return true;
        return raycast(ax, ay, az, dx / len, dy / len, dz / len, len) >= len - 1e-3f;
    }
}
