package com.vertex.shooter.physics;

import java.util.List;

/** Cuerpo cinemático con gravedad. La posición (x,y,z) está en los pies. */
public class Body {
    public static final float GRAVITY = 18f;

    public float x, y, z, vy;
    public boolean grounded;
    public final float radius;
    public float height;

    public Body(float radius, float height) { this.radius = radius; this.height = height; }

    /** Desplaza el cuerpo resolviendo cada eje por separado, lo que permite deslizar por paredes. */
    public void move(float dx, float dz, float dt, List<Box> boxes) {
        // Subpasos para no atravesar muros finos con fotogramas largos.
        int steps = 1 + (int) (Math.max(Math.abs(dx), Math.abs(dz)) / (radius * 0.5f));
        for (int s = 0; s < steps; s++) {
            x += dx / steps;
            for (int i = 0; i < boxes.size(); i++) {
                Box b = boxes.get(i);
                if (overlaps(b)) x = dx > 0 ? b.minX - radius - 0.001f : b.maxX + radius + 0.001f;
            }
            z += dz / steps;
            for (int i = 0; i < boxes.size(); i++) {
                Box b = boxes.get(i);
                if (overlaps(b)) z = dz > 0 ? b.minZ - radius - 0.001f : b.maxZ + radius + 0.001f;
            }
        }

        vy -= GRAVITY * dt;
        y += vy * dt;
        grounded = false;
        if (y <= 0f) { y = 0f; vy = 0f; grounded = true; }
        for (int i = 0; i < boxes.size(); i++) {
            Box b = boxes.get(i);
            if (!overlaps(b)) continue;
            if (vy <= 0f) { y = b.maxY; grounded = true; }
            else y = b.minY - height - 0.001f;
            vy = 0f;
        }
    }

    public boolean overlaps(Box b) {
        return x + radius > b.minX && x - radius < b.maxX
                && z + radius > b.minZ && z - radius < b.maxZ
                && y + height > b.minY && y < b.maxY - 0.0001f;
    }
}
