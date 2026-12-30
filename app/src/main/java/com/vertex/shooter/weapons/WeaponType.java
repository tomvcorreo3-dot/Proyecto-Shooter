package com.vertex.shooter.weapons;

import com.vertex.shooter.core.SoundQueue;

public enum WeaponType {
    //      nombre        cargador reserva daño cadencia recarga dispersión auto perdigones zoom nivel sonido
    RIFLE("Fusil",              30, 150,  26, 0.11f,  1.8f, 0.022f, true,  1, 40f, 1, SoundQueue.SHOT_AR),
    SMG("Subfusil",             36, 180,  20, 0.075f, 1.5f, 0.035f, true,  1, 45f, 2, SoundQueue.SHOT_SMG),
    SHOTGUN("Escopeta",          7,  42,  16, 0.75f,  2.2f, 0.070f, false, 8, 48f, 3, SoundQueue.SHOT_SHOTGUN),
    SNIPER("Francotirador",      5,  30, 105, 1.1f,   2.6f, 0.040f, false, 1, 18f, 4, SoundQueue.SHOT_SNIPER),
    PISTOL("Pistola",           12,  72,  34, 0.22f,  1.1f, 0.012f, false, 1, 45f, 1, SoundQueue.SHOT_PISTOL),
    /** Arma de energía: lanza proyectiles de plasma que estallan. Va al final para no mover los guardados. */
    WINGS("Alas de Libertad",   20, 100,  85, 0.34f,  2.4f, 0.006f, true,  1, 48f, 1, SoundQueue.SHOT_WINGS);

    public final String label;
    public final int magSize, reserve, damage, pellets, unlockLevel, sound;
    public final float interval, reloadTime, spread, aimFov;
    public final boolean automatic;

    WeaponType(String label, int mag, int reserve, int damage, float interval, float reload,
               float spread, boolean automatic, int pellets, float aimFov, int unlock, int sound) {
        this.label = label;
        this.magSize = mag;
        this.reserve = reserve;
        this.damage = damage;
        this.interval = interval;
        this.reloadTime = reload;
        this.spread = spread;
        this.automatic = automatic;
        this.pellets = pellets;
        this.aimFov = aimFov;
        this.unlockLevel = unlock;
        this.sound = sound;
    }
}
