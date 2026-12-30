package com.vertex.shooter.core;

/** Sonidos pedidos por la lógica en un fotograma; la capa de Android los reproduce y vacía. */
public final class SoundQueue {
    public static final int SHOT_AR = 0, SHOT_SMG = 1, SHOT_SHOTGUN = 2, SHOT_SNIPER = 3,
            SHOT_PISTOL = 4, SHOT_FAR = 5, RELOAD = 6, STEP = 7, HIT = 8, KILL = 9,
            EXPLOSION = 10, HURT = 11, CAPTURE = 12, STREAK = 13,
            SHOT_WINGS = 14, RELOAD_WINGS = 15, BOLT_HIT = 16, SWAP = 17, COUNT = 18;

    public final int[] ids = new int[32];
    public final float[] volumes = new float[32];
    public int size;

    public void push(int id, float volume) {
        if (size == ids.length || volume < 0.03f) return;
        ids[size] = id;
        volumes[size] = Math.min(1f, volume);
        size++;
    }

    public void clear() { size = 0; }
}
