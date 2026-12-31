package com.vertex.shooter.weapons;

import com.vertex.shooter.core.SoundQueue;

/**
 * En qué punto de la recarga (0 a 1) suena cada cosa. Los tiempos coinciden con los de la
 * animación de las manos, así que el sonido sigue en su sitio aunque la ventaja acelere la recarga.
 */
public final class ReloadCues {
    private static final float[] MAGAZINE_AT = {0.18f, 0.70f, 0.83f};
    private static final int[] MAGAZINE_ID = {SoundQueue.MAG_OUT, SoundQueue.MAG_IN, SoundQueue.RACK};
    private static final float[] SHELLS_AT = {0.23f, 0.38f, 0.53f, 0.68f, 0.86f};
    private static final int[] SHELLS_ID = {SoundQueue.SHELL, SoundQueue.SHELL, SoundQueue.SHELL,
            SoundQueue.SHELL, SoundQueue.RACK};
    private static final float[] CELL_AT = {0.18f, 0.70f, 0.74f};
    private static final int[] CELL_ID = {SoundQueue.CELL_OUT, SoundQueue.CELL_IN, SoundQueue.CHARGE};

    private ReloadCues() {}

    public static float[] times(WeaponType t) {
        return t == WeaponType.SHOTGUN ? SHELLS_AT : t == WeaponType.WINGS ? CELL_AT : MAGAZINE_AT;
    }

    public static int[] sounds(WeaponType t) {
        return t == WeaponType.SHOTGUN ? SHELLS_ID : t == WeaponType.WINGS ? CELL_ID : MAGAZINE_ID;
    }
}
