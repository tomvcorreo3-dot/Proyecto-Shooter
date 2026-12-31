package com.vertex.shooter.graphics;

import com.vertex.shooter.levels.Arena;
import com.vertex.shooter.physics.Box;

/**
 * Sombra de contacto del escenario vista desde arriba: oscurece el suelo y la base de las paredes
 * junto a cada obstáculo. Se calcula una sola vez al cargar.
 */
public final class GroundShade {
    public static final int SIZE = 256;
    /** Metros que cubre el mapa, centrado en el origen. */
    public static final float SPAN = 42f;

    private GroundShade() {}

    public static byte[] make(Arena arena) {
        byte[] out = new byte[SIZE * SIZE];
        for (int row = 0; row < SIZE; row++) {
            float z = ((row + 0.5f) / SIZE - 0.5f) * SPAN;
            for (int col = 0; col < SIZE; col++) {
                float x = ((col + 0.5f) / SIZE - 0.5f) * SPAN;
                float light = 1f;
                for (Box b : arena.boxes) {
                    float dx = Math.max(0, Math.max(b.minX - x, x - b.maxX));
                    float dz = Math.max(0, Math.max(b.minZ - z, z - b.maxZ));
                    float d = (float) Math.sqrt(dx * dx + dz * dz);
                    if (d > 1.6f) continue;
                    float strength = 0.26f + 0.08f * Math.min(1f, (b.maxY - b.minY) / 3f);
                    light *= 1f - strength * (float) Math.exp(-d / 0.38f);
                }
                out[row * SIZE + col] = (byte) Math.round(Math.max(0.5f, light) * 255);
            }
        }
        return out;
    }
}
