package com.vertex.shooter.weapons;

/** Proyectil de plasma en vuelo. */
public final class Bolt {
    public static final float SPEED = 42f, SPLASH = 2.4f;

    public boolean active;
    public float x, y, z, vx, vy, vz, life;
    /** Para la vista: punto de salida, distancia recorrida, distancia al blanco y número de disparo. */
    public float sx, sy, sz, travelled, range;
    public int serial;
}
