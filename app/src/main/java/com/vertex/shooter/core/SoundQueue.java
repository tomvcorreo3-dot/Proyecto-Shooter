package com.vertex.shooter.core;

/** Sonidos pedidos por la lógica en un fotograma; la capa de Android los reproduce y vacía. */
public final class SoundQueue {
    public static final int SHOT_AR = 0, SHOT_SMG = 1, SHOT_SHOTGUN = 2, SHOT_SNIPER = 3,
            SHOT_PISTOL = 4, SHOT_FAR = 5, MAG_OUT = 6, STEP = 7, HIT = 8, KILL = 9,
            EXPLOSION = 10, HURT = 11, CAPTURE = 12, STREAK = 13,
            SHOT_WINGS = 14, CELL_OUT = 15, BOLT_HIT = 16, SWAP = 17,
            MAG_IN = 18, RACK = 19, SHELL = 20, CELL_IN = 21, CHARGE = 22, CLICK = 23, JUMP = 24,
            LAND = 25, SLIDE = 26, EMPTY = 27, HEADSHOT = 28, VICTORY = 29, DEFEAT = 30, WHIZ = 31,
            HEARTBEAT = 32, JET = 33, RESPAWN = 34, THROW = 35, AMBIENT = 36, COUNT = 37;

    public final int[] ids = new int[32];
    public final float[] volumes = new float[32];
    /** De -1 (izquierda) a 1 (derecha). */
    public final float[] pans = new float[32];
    public int size;

    public void push(int id, float volume) { push(id, volume, 0); }

    public void push(int id, float volume, float pan) {
        if (size == ids.length || volume < 0.03f) return;
        ids[size] = id;
        volumes[size] = Math.min(1f, volume);
        pans[size] = Math.max(-1f, Math.min(1f, pan));
        size++;
    }

    public void clear() { size = 0; }
}
