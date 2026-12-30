package com.vertex.shooter.weapons;

/** Proyectil de plasma en vuelo. */
public final class Bolt {
    public static final float SPEED = 42f, SPLASH = 2.4f;

    public boolean active;
    public float x, y, z, vx, vy, vz, life;
}
